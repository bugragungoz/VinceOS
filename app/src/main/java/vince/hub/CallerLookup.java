package vince.hub;

import android.content.Context;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;

/** Lookups on the user's complaint site, shared by the lookup page and the call screen, and their text. */
final class CallerLookup {
    private static final long KEEP_MS = 10 * 60_000;
    private static final int KEEP = 20;

    private record Running(long started, FutureTask<ComplaintLookup.Result> task) { }

    private static final Map<String, Running> recent = new LinkedHashMap<>();

    private CallerLookup() { }

    /** Look unknown callers up while the phone rings. Off until the user turns it on. */
    static boolean isAutomatic(Context c) { return Reputation.prefs(c).getBoolean("automatic", false); }

    static void setAutomatic(Context c, boolean on) { Reputation.prefs(c).edit().putBoolean("automatic", on).apply(); }

    /** Starts a lookup, or joins the one that runs or ended a moment ago. Does not wait. */
    static FutureTask<ComplaintLookup.Result> start(Context c, String site, String number) {
        Context app = c.getApplicationContext();
        String key = site + " " + number;
        long now = System.currentTimeMillis();
        FutureTask<ComplaintLookup.Result> task;
        synchronized (recent) {
            recent.values().removeIf(r -> now < r.started || now - r.started > KEEP_MS);
            Running r = recent.get(key);
            if (r != null) return r.task;
            if (recent.size() >= KEEP) recent.remove(recent.keySet().iterator().next());
            task = new FutureTask<>(() -> {
                ComplaintLookup.Result result = ComplaintLookup.lookup(site, number);
                // Offline or refused: the next try asks again.
                if (result.status() == ComplaintLookup.Status.OPEN_IN_BROWSER) synchronized (recent) { recent.remove(key); }
                try { Reputation.get(app).remember(number, result); } catch (IOException e) { /* only the memory of it is lost */ }
                return result;
            });
            recent.put(key, new Running(now, task));
        }
        new Thread(task, "caller-lookup").start();
        return task;
    }

    /** Waits for at most ComplaintLookup.TIMEOUT_MS and a little. */
    static ComplaintLookup.Result get(Context c, String site, String number) {
        try { return start(c, site, number).get(); }
        catch (InterruptedException | ExecutionException e) { return ComplaintLookup.failed(site, number); }
    }

    /** titles: how many headlines to quote, length: where to cut them. */
    static String describe(Context c, ComplaintLookup.Result r, String separator, int titles, int length) {
        switch (r.status()) {
            case BRAND: return c.getString(R.string.lookup_brand, brandName(r.brand()));
            case NO_PAGE: return c.getString(R.string.lookup_none);
            case OPEN_IN_BROWSER: return c.getString(R.string.lookup_failed);
            default:
        }
        StringJoiner s = new StringJoiner(separator);
        if (!r.brand().isEmpty()) s.add(c.getResources().getQuantityString(R.plurals.lookup_mentions, r.count(), r.count(), brandName(r.brand())));
        else {
            String count = c.getResources().getQuantityString(R.plurals.lookup_count, r.count(), r.count());
            s.add(NumberReputation.suspicious(r, System.currentTimeMillis()) ? c.getString(R.string.lookup_suspect) + " " + count : count);
        }
        for (String t : r.titles().subList(0, Math.min(titles, r.titles().size())))
            s.add(c.getString(R.string.quoted, t.length() > length ? t.substring(0, length) + "…" : t));
        LocalDate d = r.newest();
        if (d != null) s.add(c.getString(R.string.lookup_newest, d.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))));
        return s.toString();
    }

    /** "some-bank" -> "Some Bank" */
    private static String brandName(String slug) {
        StringJoiner s = new StringJoiner(" ");
        for (String w : slug.split("-")) if (!w.isEmpty()) s.add(Character.toUpperCase(w.charAt(0)) + w.substring(1));
        return s.toString();
    }
}
