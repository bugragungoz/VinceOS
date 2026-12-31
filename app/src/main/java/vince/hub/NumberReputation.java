package vince.hub;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Offline caller reputation. Numbers are in +CC form. check() never touches the network, so it is safe while ringing.
 * Sources: PhoneBlock's community list (needs the user's own free API key) and complaint lookups the user made earlier.
 */
final class NumberReputation {
    enum Level { NONE, SUSPECT, SPAM }

    record Result(Level level, int reports, String source, String category) {
        static final Result UNKNOWN = new Result(Level.NONE, 0, "", "");
    }

    private record Entry(int reports, String category, long seen) { }

    static final int SUSPECT_VOTES = 4, SPAM_VOTES = 10, SUSPECT_COMPLAINTS = 2;
    private static final long DAY = 86_400_000L, COMPLAINT_MAX_AGE = 730 * DAY;
    private static final String LIST_URL = "https://phoneblock.net/phoneblock/api/blocklist";
    private static final int MAX_BYTES = 32 << 20;
    private static final Pattern OBJECT = Pattern.compile("\\{[^{}]*\\}");
    private static final Pattern PHONE = Pattern.compile("\"phone\"\\s*:\\s*\"(\\+\\d{5,15})\"");
    private static final Pattern VOTES = Pattern.compile("\"votes\"\\s*:\\s*(\\d{1,9})");
    private static final Pattern RATING = Pattern.compile("\"rating\"\\s*:\\s*\"(\\w+)\"");
    private static final Pattern VERSION = Pattern.compile("\"version\"\\s*:\\s*(\\d{1,18})");

    private final Path listFile, complaintFile;
    /** Held while the list is parsed and written, so check() only waits for the swap. */
    private final Object updateLock = new Object();
    private Map<String, Entry> list, complaints;
    private long version, lastSync;

    NumberReputation(Path dir) throws IOException {
        listFile = dir.resolve("phoneblock.tsv");
        complaintFile = dir.resolve("complaints.tsv");
        list = read(listFile);
        complaints = read(complaintFile);
    }

    synchronized Result check(String number, long now) {
        Result community = Result.UNKNOWN;
        Entry e = list.get(number);
        if (e != null && !e.category.equals("A_LEGITIMATE") && e.reports >= SUSPECT_VOTES)
            community = new Result(e.reports >= SPAM_VOTES ? Level.SPAM : Level.SUSPECT, e.reports, "PhoneBlock", category(e.category));
        if (community.level == Level.SPAM) return community;
        // Complaints are unverified text, so on their own they never go above SUSPECT.
        Entry c = complaints.get(number);
        if (c != null && c.reports >= SUSPECT_COMPLAINTS && now - c.seen <= COMPLAINT_MAX_AGE)
            return new Result(Level.SUSPECT, c.reports, "complaints", "complaints");
        return community;
    }

    /** Keeps the outcome of a lookup the user made. Complaints about a known company do not count against its number. */
    synchronized void remember(String number, ComplaintLookup.Result r) throws IOException {
        if (r.status() == ComplaintLookup.Status.OPEN_IN_BROWSER) return;
        if (countsAgainst(r))
            complaints.put(number, new Entry(r.count(), "complaints", r.newest().toEpochDay() * DAY));
        else if (complaints.remove(number) == null) return;
        write(complaintFile, complaints, 0, 0);
    }

    private static boolean countsAgainst(ComplaintLookup.Result r) {
        return r.status() == ComplaintLookup.Status.COMPLAINTS && r.brand().isEmpty() && r.newest() != null;
    }

    /** Would this lookup alone make check() return SUSPECT? */
    static boolean suspicious(ComplaintLookup.Result r, long now) {
        return countsAgainst(r) && r.count() >= SUSPECT_COMPLAINTS && now - r.newest().toEpochDay() * DAY <= COMPLAINT_MAX_AGE;
    }

    /** Forgets the PhoneBlock list; lookups stay. */
    void clear() throws IOException {
        synchronized (updateLock) {
            swap(new HashMap<>(), 0, 0);
            Files.deleteIfExists(listFile);
        }
    }

    private synchronized void swap(Map<String, Entry> next, long newVersion, long sync) {
        list = next;
        version = newVersion;
        lastSync = sync;
    }

    synchronized boolean updateDue(long now) { return now < lastSync || now - lastSync >= DAY; }

    /** Daily delta, full list only the first time, as PhoneBlock's API rules ask. Returns false if not due. Call off the main thread. */
    boolean update(String apiKey, long now) throws IOException {
        long since;
        synchronized (this) {
            if (apiKey == null || apiKey.isBlank() || !updateDue(now)) return false;
            since = version;
        }
        HttpURLConnection c = (HttpURLConnection) new URL(LIST_URL + "?format=json" + (since > 0 ? "&since=" + since : "")).openConnection();
        try {
            c.setConnectTimeout(10_000);
            c.setReadTimeout(30_000);
            c.setInstanceFollowRedirects(false);
            c.setRequestProperty("User-Agent", ComplaintLookup.USER_AGENT);
            c.setRequestProperty("Accept", "application/json");
            c.setRequestProperty("Authorization", "Bearer " + apiKey.trim());
            if (c.getResponseCode() != 200) throw new IOException("PhoneBlock HTTP " + c.getResponseCode());
            byte[] body = c.getInputStream().readNBytes(MAX_BYTES + 1);
            if (body.length > MAX_BYTES) throw new IOException("PhoneBlock list too large");
            synchronized (updateLock) {
                // The list was cleared meanwhile; a delta would leave it incomplete.
                if (version != since) return false;
                apply(new String(body, StandardCharsets.UTF_8), now);
            }
            return true;
        } finally {
            c.disconnect();
        }
    }

    /** Merges a full or incremental reply; zero votes means removed. */
    void apply(String json, long now) throws IOException {
        Matcher v = VERSION.matcher(json);
        if (!v.find()) throw new IOException("PhoneBlock reply has no version");
        synchronized (updateLock) { merge(json, Long.parseLong(v.group(1)), now); }
    }

    private void merge(String json, long newVersion, long now) throws IOException {
        Map<String, Entry> next = new HashMap<>(list);
        Matcher o = OBJECT.matcher(json);
        while (o.find()) {
            String phone = first(PHONE, o.group()), votes = first(VOTES, o.group()), rating = first(RATING, o.group());
            if (phone == null || votes == null) continue;
            int n = Integer.parseInt(votes);
            if (n == 0) next.remove(phone); else next.put(phone, new Entry(n, rating == null ? "" : rating, now));
        }
        write(listFile, next, newVersion, now);
        swap(next, newVersion, now);
    }

    synchronized int size() { return list.size(); }

    private static String category(String rating) {
        return switch (rating) {
            case "C_PING" -> "ping call";
            case "D_POLL" -> "survey";
            case "E_ADVERTISING" -> "advertising";
            case "F_GAMBLE" -> "gambling";
            case "G_FRAUD" -> "suspected scam";
            default -> "unwanted call";
        };
    }

    private static String first(Pattern p, String s) {
        Matcher m = p.matcher(s);
        return m.find() ? m.group(1) : null;
    }

    private Map<String, Entry> read(Path file) throws IOException {
        Map<String, Entry> out = new HashMap<>();
        if (!Files.exists(file)) return out;
        try (var lines = Files.newBufferedReader(file)) {
            for (String line; (line = lines.readLine()) != null; ) {
                String[] f = line.split("\t", -1);
                try {
                    if (f[0].equals("#")) {
                        if (file.equals(listFile)) { version = Long.parseLong(f[1]); lastSync = Long.parseLong(f[2]); }
                    } else out.put(f[0], new Entry(Integer.parseInt(f[1]), f[2], Long.parseLong(f[3])));
                } catch (NumberFormatException | ArrayIndexOutOfBoundsException damaged) {
                    // Skip a damaged line and keep the rest.
                }
            }
        }
        return out;
    }

    private static void write(Path file, Map<String, Entry> map, long version, long sync) throws IOException {
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        try (var w = Files.newBufferedWriter(tmp)) {
            w.write("#\t" + version + "\t" + sync + "\n");
            for (var e : map.entrySet())
                w.write(e.getKey() + "\t" + e.getValue().reports + "\t" + e.getValue().category + "\t" + e.getValue().seen + "\n");
        }
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
    }
}
