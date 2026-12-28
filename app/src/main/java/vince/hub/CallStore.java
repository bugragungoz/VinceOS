package vince.hub;

import android.content.Context;
import android.content.SharedPreferences;
import android.telephony.TelephonyManager;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Call filter settings and recent calls, kept only in the app's own storage. */
final class CallStore {
    record Entry(long time, String number, CallRules.Action action, CallRules.Reason reason) { }

    private static final int LIMIT = 100;
    private static final Map<String, String> COUNTRIES = Map.ofEntries(Map.entry("tr", "90"), Map.entry("de", "49"),
            Map.entry("at", "43"), Map.entry("ch", "41"), Map.entry("nl", "31"), Map.entry("be", "32"),
            Map.entry("fr", "33"), Map.entry("gb", "44"), Map.entry("se", "46"), Map.entry("dk", "45"),
            Map.entry("no", "47"), Map.entry("az", "994"), Map.entry("bg", "359"), Map.entry("gr", "30"),
            Map.entry("us", "1"), Map.entry("ca", "1"));

    private CallStore() { }

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("calls", Context.MODE_PRIVATE); }

    static String country(Context c) {
        try {
            String iso = c.getSystemService(TelephonyManager.class).getSimCountryIso();
            return iso == null || iso.isEmpty() ? "90" : COUNTRIES.get(iso.toLowerCase(java.util.Locale.ROOT));
        } catch (RuntimeException e) { return "90"; }
    }

    static Map<CallRules.Rule, CallRules.Action> rules(Context c) {
        Map<CallRules.Rule, CallRules.Action> m = new EnumMap<>(CallRules.Rule.class);
        for (CallRules.Rule k : CallRules.Rule.values())
            m.put(k, isOn(c, k) ? action(c, k) : CallRules.Action.ALLOW);
        return m;
    }

    static boolean isOn(Context c, CallRules.Rule k) { return prefs(c).getBoolean("on_" + k, k.defaultOn); }
    static void setOn(Context c, CallRules.Rule k, boolean a) { prefs(c).edit().putBoolean("on_" + k, a).apply(); }

    static CallRules.Action action(Context c, CallRules.Rule k) {
        return prefs(c).getBoolean("reject_" + k, false) ? CallRules.Action.REJECT : CallRules.Action.SILENCE;
    }
    static void action(Context c, CallRules.Rule k, CallRules.Action e) {
        prefs(c).edit().putBoolean("reject_" + k, e == CallRules.Action.REJECT).apply();
    }

    static Set<String> blocked(Context c) { return new TreeSet<>(prefs(c).getStringSet("blocked", Set.of())); }
    static Set<String> allowed(Context c) { return new TreeSet<>(prefs(c).getStringSet("allowed", Set.of())); }

    /** A number is never on both lists; the last choice wins. */
    static synchronized void add(Context c, String pattern, boolean toAllowed) {
        Set<String> e = new HashSet<>(blocked(c)), i = new HashSet<>(allowed(c));
        (toAllowed ? e : i).remove(pattern);
        (toAllowed ? i : e).add(pattern);
        prefs(c).edit().putStringSet("blocked", e).putStringSet("allowed", i).apply();
    }

    static synchronized void remove(Context c, String pattern, boolean toAllowed) {
        Set<String> s = new HashSet<>(toAllowed ? allowed(c) : blocked(c));
        s.remove(pattern);
        prefs(c).edit().putStringSet(toAllowed ? "allowed" : "blocked", s).apply();
    }

    static void emergencyCalled(Context c, long time) { prefs(c).edit().putLong("emergency", time).apply(); }

    static boolean inEmergencyWindow(Context c, long now) {
        long a = prefs(c).getLong("emergency", 0);
        // Also true if the clock was set back.
        return a > 0 && now - a <= CallRules.EMERGENCY_WINDOW;
    }

    static synchronized List<Entry> recent(Context c) {
        List<Entry> l = new ArrayList<>();
        for (String s : prefs(c).getString("recent", "").split("\n")) {
            String[] a = s.split("\\|", 4);
            try {
                if (a.length == 4) l.add(new Entry(Long.parseLong(a[0]), a[1], CallRules.Action.valueOf(a[2]),
                        CallRules.Reason.valueOf(a[3])));
            } catch (IllegalArgumentException e) { /* skip damaged line */ }
        }
        return l;
    }

    static long lastCall(Context c, String number) {
        for (Entry s : recent(c)) if (s.number.equals(number)) return s.time;
        return 0;
    }

    static synchronized void log(Context c, Entry entry) {
        List<Entry> l = recent(c);
        l.add(0, entry);
        StringBuilder b = new StringBuilder();
        for (Entry s : l.subList(0, Math.min(LIMIT, l.size())))
            b.append(s.time).append('|').append(s.number).append('|').append(s.action).append('|').append(s.reason).append('\n');
        prefs(c).edit().putString("recent", b.toString()).apply();
    }

    static synchronized void clearLog(Context c) { prefs(c).edit().remove("recent").apply(); }
}
