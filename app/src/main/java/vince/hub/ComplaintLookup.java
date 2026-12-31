package vince.hub;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * One request to the page of a number on the complaint site the user entered.
 * Anything unexpected ends in OPEN_IN_BROWSER.
 */
final class ComplaintLookup {
    /** COMPLAINTS: page found. BRAND: the site files this number under a company. NO_PAGE: nothing under this number. */
    enum Status { COMPLAINTS, BRAND, NO_PAGE, OPEN_IN_BROWSER }

    /** url is always safe to open in a Custom Tab. brand is a slug such as "some-bank", else empty;
     * on COMPLAINTS it means the complaints are about that company and only mention the number. newest may be null. */
    record Result(Status status, int count, List<String> titles, LocalDate newest, String brand, String url) { }

    static final String USER_AGENT = "VinceHub (Android)";
    static final long TIMEOUT_MS = 3000;
    private static final int MAX_BYTES = 2 << 20, MAX_TITLES = 3, MAX_BRAND = 80;
    private static final Pattern TITLE = Pattern.compile("title=\"([^\"]+)\"");
    private static final Pattern OWNER = Pattern.compile("href=\"/([^/\"]+)/");
    private static final Pattern HEADLINE = Pattern.compile("\"headline\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*+)\"");
    // Dates also appear with escaped quotes inside the page's embedded data.
    private static final Pattern WRITTEN = Pattern.compile("deliveryTime\\\\?\"\\s*:\\s*\\\\?\"(\\d{4}-\\d{2}-\\d{2})");
    private static final Pattern PUBLISHED = Pattern.compile("datePublished\\\\?\"\\s*:\\s*\\\\?\"(\\d{4}-\\d{2}-\\d{2})");
    private static final Pattern COUNT = Pattern.compile(">\\s*(\\d[\\d.]{0,8})\\s*şikayet\\s*<");
    private static final Pattern BRAND = Pattern.compile("/([a-z0-9-]+)");

    private ComplaintLookup() { }

    /**
     * What the user typed as a page address, or null if it cannot be used. "%s" stands for the number;
     * without it the number goes to the end.
     */
    static String site(String typed) {
        String s = typed.strip();
        if (!s.contains("://")) s = "https://" + s;
        if (s.length() > 300 || s.indexOf("%s") != s.lastIndexOf("%s")) return null;
        try {
            URI u = new URI(s.replace("%s", "0"));
            if (!"https".equals(u.getScheme()) || u.getHost() == null || !u.getHost().contains(".") || u.getUserInfo() != null) return null;
            if (!s.replace("%s", "1").startsWith("https://" + u.getRawAuthority())) return null;
            if (s.contains("%s")) return s;
            boolean open = s.endsWith("/") || s.endsWith("=");
            return s + (open ? "%s" : "/%s");
        } catch (URISyntaxException e) { return null; }
    }

    static String host(String site) { return URI.create(site.replace("%s", "0")).getHost(); }

    private static String page(String site, String slug) { return site.replace("%s", slug); }

    /** Blocks for at most TIMEOUT_MS; call off the main thread. site comes from site(), number is in +CC form. */
    static Result lookup(String site, String number) {
        String slug = slug(number);
        HttpURLConnection[] open = new HttpURLConnection[1];
        FutureTask<Result> task = new FutureTask<>(() -> fetch(site, slug, open));
        Thread t = new Thread(task, "complaint-lookup");
        t.setDaemon(true);
        t.start();
        try {
            return task.get(TIMEOUT_MS, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            // Offline, slow or refused: fall through to the browser.
        }
        synchronized (open) { if (open[0] != null) open[0].disconnect(); }
        return browser(page(site, slug));
    }

    static Result failed(String site, String number) { return browser(page(site, slug(number))); }

    private static Result fetch(String site, String slug, HttpURLConnection[] open) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(page(site, slug)).openConnection();
        synchronized (open) { open[0] = c; }
        try {
            c.setConnectTimeout((int) TIMEOUT_MS);
            c.setReadTimeout((int) TIMEOUT_MS);
            c.setInstanceFollowRedirects(false);
            c.setRequestProperty("User-Agent", USER_AGENT);
            int code = c.getResponseCode();
            byte[] body = code == 200 ? c.getInputStream().readNBytes(MAX_BYTES) : new byte[0];
            return interpret(site, slug, code, c.getHeaderField("Location"), new String(body, StandardCharsets.UTF_8));
        } finally {
            c.disconnect();
        }
    }

    /** Pure part. Redirects are read, never followed: search pages are usually off limits in robots.txt. */
    static Result interpret(String site, String slug, int code, String location, String html) {
        String url = page(site, slug);
        if (code == 200) return parse(site, slug, html);
        if ((code == 301 || code == 302 || code == 307 || code == 308) && location != null) {
            String origin = "https://" + host(site);
            if (location.startsWith(origin + "/")) location = location.substring(origin.length());
            // Sent on to the site's search page: the number has no page of its own.
            if (location.startsWith("/") && location.contains("?") && location.contains(slug)) return new Result(Status.NO_PAGE, 0, List.of(), null, "", url);
            Matcher m = BRAND.matcher(location);
            if (m.matches() && !m.group(1).equals(slug)) return new Result(Status.BRAND, 0, List.of(), null, m.group(1), url);
        }
        return browser(url);
    }

    static Result parse(String site, String slug, String html) {
        String url = page(site, slug);
        if (!html.contains("rel=\"canonical\" href=\"" + url + "\"")) return browser(url);
        Set<String> titles = new LinkedHashSet<>();
        String brand = "";
        boolean own = false;
        int cards = 0;
        // Not one pattern: on a page full of "<a " without an end it would run for hours.
        for (int start = html.indexOf("<a "), end; start >= 0 && (end = html.indexOf('>', start)) >= 0; start = html.indexOf("<a ", end)) {
            String card = html.substring(start, end + 1);
            if (!card.contains("Complaint_Card_Title")) continue;
            cards++;
            String title = first(TITLE, card), owner = first(OWNER, card);
            if (title != null) titles.add(entities(title));
            if (slug.equals(owner)) own = true; else if (owner != null && brand.isEmpty()) brand = owner.substring(0, Math.min(MAX_BRAND, owner.length()));
        }
        for (Matcher h = HEADLINE.matcher(html); titles.isEmpty() && h.find(); own = true) titles.add(unescape(h.group(1)).strip());
        String n = first(COUNT, html);
        int count = Math.max(cards, n == null ? 0 : Integer.parseInt(n.replace(".", "")));
        if (count == 0 && n != null) return new Result(Status.NO_PAGE, 0, List.of(), null, "", url);
        if (titles.isEmpty()) return browser(url);
        LocalDate newest = newest(WRITTEN, html);
        if (newest == null) newest = newest(PUBLISHED, html);
        return new Result(Status.COMPLAINTS, count, titles.stream().limit(MAX_TITLES).collect(Collectors.toList()), newest, own ? "" : brand, url);
    }

    private static LocalDate newest(Pattern p, String html) {
        LocalDate best = null;
        for (Matcher m = p.matcher(html); m.find(); ) {
            LocalDate d = date(m.group(1));
            if (d != null && (best == null || d.isAfter(best))) best = d;
        }
        return best;
    }

    private static String first(Pattern p, String s) {
        Matcher m = p.matcher(s);
        return m.find() ? m.group(1) : null;
    }

    private static String entities(String s) {
        return s.replace("&quot;", "\"").replace("&#x27;", "'").replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&").strip();
    }

    /** Turkish numbers as people write them: +90850... becomes 0850..., +90444xxxx becomes 444xxxx. Others keep the country code. */
    static String slug(String number) {
        if (number.matches("\\+90444\\d{4}")) return number.substring(3);
        return number.matches("\\+90[2-58]\\d{9}") ? "0" + number.substring(3) : number.replaceAll("\\D", "");
    }

    /** For a "search the web" button, opened in the browser and never fetched by the app. */
    static String webSearch(String number) {
        String s = slug(number);
        return "https://duckduckgo.com/?q=%22" + (number.startsWith("+" + s) ? "%2B" : "") + s + "%22";
    }

    private static Result browser(String url) { return new Result(Status.OPEN_IN_BROWSER, 0, List.of(), null, "", url); }

    private static LocalDate date(String s) {
        try { return LocalDate.parse(s); } catch (DateTimeParseException e) { return null; }
    }

    private static String unescape(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != '\\' || i + 1 == s.length()) { b.append(c); continue; }
            c = s.charAt(++i);
            if (c == 'u' && s.substring(i + 1).matches("(?s)[0-9a-fA-F]{4}.*")) {
                b.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                i += 4;
            } else b.append(c == 'n' || c == 't' || c == 'r' ? ' ' : c);
        }
        return b.toString();
    }
}
