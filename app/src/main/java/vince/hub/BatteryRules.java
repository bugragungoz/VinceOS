package vince.hub;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Battery protection logic without Android: commands, output parsing, decisions. */
final class BatteryRules {
    static final int NORMAL = 0, SAVE = 1, STRICT = 2;
    static final int NONE = 0, PARTIAL = 1, FULL = 2;
    /** UsageStatsManager buckets. */
    static final int EXEMPT = 5, ACTIVE = 10, RARE = 40, RESTRICTED = 45;

    private static final String OP = "RUN_ANY_IN_BACKGROUND";
    /** What Android accepts, empty parts as in "com.a." included: an app left out here would slip past the fraud guard. */
    private static final Pattern PACKAGE = Pattern.compile("([a-zA-Z][a-zA-Z0-9_]*)?(\\.([a-zA-Z][a-zA-Z0-9_]*)?)+");

    private BatteryRules() {}

    static boolean valid(String pkg) { return pkg != null && pkg.length() < 256 && PACKAGE.matcher(pkg).matches(); }

    static final class State {
        final int bucket;
        /** restricted: background permission off. exempt: battery exemption granted by the user. */
        final boolean restricted, exempt;
        State(int bucket, boolean restricted, boolean exempt) { this.bucket = bucket; this.restricted = restricted; this.exempt = exempt; }
    }

    /** The chosen level and the state before the first change. */
    static final class Saved {
        final int level, uid;
        final State original;
        final boolean wasStopped;
        Saved(int level, int uid, State original, boolean wasStopped) {
            this.level = level; this.uid = uid; this.original = original; this.wasStopped = wasStopped;
        }
        Saved withLevel(int newLevel) { return new Saved(newLevel, uid, original, wasStopped); }
        String encode() {
            return level + "|" + uid + "|" + original.bucket + "|" + (original.restricted ? 1 : 0) + "|" + (original.exempt ? 1 : 0) + "|" + (wasStopped ? 1 : 0);
        }
        static Saved decode(String s) {
            try {
                String[] p = s.split("\\|");
                int level = Integer.parseInt(p[0]);
                if (p.length != 6 || level < NORMAL || level > STRICT) return null;
                return new Saved(level, Integer.parseInt(p[1]),
                        new State(Integer.parseInt(p[2]), p[3].equals("1"), p[4].equals("1")), p[5].equals("1"));
            } catch (RuntimeException e) { return null; }
        }
    }

    /** State of all apps from one read. */
    static final class Table {
        final Map<String, Integer> bucket = new HashMap<>();
        final Set<String> restricted = new HashSet<>(), exempt = new HashSet<>(), systemExempt = new HashSet<>(),
                roleHolders = new HashSet<>(), listeners = new HashSet<>();
        /** An app without a bucket is new; Android treats it as active. */
        State state(String p) { return new State(bucket.getOrDefault(p, ACTIVE), restricted.contains(p), exempt.contains(p)); }
    }

    static String readCommand() {
        return "echo @bucket; am get-standby-bucket; echo @restricted; cmd appops query-op " + OP + " ignore; "
                + "echo @exempt; cmd deviceidle whitelist; echo @roles; cmd appops query-op ACTIVATE_VPN allow; "
                + "for a in default_input_method enabled_accessibility_services autofill_service credential_service "
                + "always_on_vpn_app assistant; do settings get secure $a; done; "
                + "echo @listeners; settings get secure enabled_notification_listeners; echo @end";
    }

    /** Null if the output is incomplete; nothing is decided on a partial read. */
    static Table parse(String output) {
        if (output == null) return null;
        Table t = new Table();
        String section = "";
        for (String s : output.split("\n")) {
            s = s.trim();
            if (s.startsWith("@")) { section = s; continue; }
            switch (section) {
                case "@bucket": {
                    int i = s.indexOf(": ");
                    if (i < 0 || !valid(s.substring(0, i))) break;
                    try { t.bucket.put(s.substring(0, i), Integer.parseInt(s.substring(i + 2).trim())); } catch (NumberFormatException ignored) { }
                    break;
                }
                case "@restricted": if (valid(s)) t.restricted.add(s); break;
                case "@exempt": {
                    String[] p = s.split(",");
                    if (p.length == 3 && valid(p[1])) (p[0].equals("user") ? t.exempt : t.systemExempt).add(p[1]);
                    break;
                }
                case "@roles": components(s, t.roleHolders); break;
                case "@listeners": components(s, t.listeners); break;
                default:
            }
        }
        return section.equals("@end") && !t.bucket.isEmpty() ? t : null;
    }

    private static void components(String s, Set<String> k) {
        if (s.equals("No operations.")) return; // the last word would pass as a name
        for (String b : s.split("[:;,\\s]+")) {
            String p = b.split("/")[0];
            if (valid(p)) k.add(p);
        }
    }

    /** Command that sets the level. NORMAL restores the original state. */
    static String applyCommand(String p, Saved k) {
        if (!valid(p)) throw new IllegalArgumentException("package name");
        boolean strict = k.level == STRICT;
        String op = "cmd appops set " + p + " " + OP + " ";
        if (k.level == NORMAL) {
            int bucket = Math.max(ACTIVE, k.original.bucket);
            // Set the bucket explicitly: Android could otherwise restrict the app again from its old record.
            return (k.original.exempt ? "cmd deviceidle whitelist +" : "cmd deviceidle whitelist -") + p + "; "
                    + op + (k.original.restricted ? "ignore; " : "allow; ") + "am set-standby-bucket " + p + " " + bucket + "; "
                    + (k.wasStopped ? "" : "cmd package unstop " + p + "; ");
        }
        return removeExemption(p) + op + (strict ? "ignore; " : "allow; ")
                + "am set-standby-bucket " + p + " " + (strict ? RESTRICTED : RARE) + "; " + (strict ? stopCommand(p, k.uid) : "");
    }

    /** set-standby-bucket cannot leave the exempt bucket (5). set-inactive can, once the exemption list is refreshed. */
    private static String removeExemption(String p) {
        return "cmd deviceidle whitelist -" + p + "; for i in 1 2 3 4 5 6; do [ \"$(am get-standby-bucket " + p + ")\" = " + EXEMPT
                + " ] || break; am set-inactive " + p + " true; sleep 0.3; done; ";
    }

    /** Stops the app only in the background: not while visible, playing audio, running a foreground service or waiting under the keyguard. */
    static String stopCommand(String p, int uid) {
        return "s=$(am get-uid-state " + uid + "); case ${s%% *} in 10|11|13|14|15|16|17|18|19) am force-stop " + p + ";; esac; ";
    }

    /** Does the phone match the chosen level? PARTIAL: Android keeps the bucket higher than asked. */
    static int match(Saved k, State d) {
        if (k.level == NORMAL) {
            if (d.restricted != k.original.restricted || d.exempt != k.original.exempt) return NONE;
            return k.original.exempt || d.bucket <= Math.max(ACTIVE, k.original.bucket) ? FULL : PARTIAL;
        }
        if (d.exempt || d.restricted != (k.level == STRICT)) return NONE;
        return d.bucket >= (k.level == STRICT ? RESTRICTED : RARE) ? FULL : PARTIAL;
    }

    /** Warning to show before strict protection, or 0. */
    static int warning(String pkg, String label, boolean canAlarm, boolean listeners) {
        String s = (pkg + " " + label).toLowerCase(Locale.ROOT);
        if (containsAny(s, "authenticator", "otp", "2fa", "aegis", "authy", "e-devlet", "turkiye.gov"))
            return R.string.warn_auth;
        if (containsAny(s, "bank", "banka", "garanti", "ziraat", "yapikredi", "ykb", "vakif", "halkb", "enpara", "akbank",
                "finansb", "denizb", "teb.", "com.teb", "iscep", "kuveyt", "qnb", "papara", "param", "paycell", "paypal", "wise", "midas", "binance", "btcturk"))
            return R.string.warn_bank;
        if (containsAny(s, "whatsapp", "telegram", "signal", "securesms", "orca", "messenger", "discord", "viber", "skype", "teams",
                "slack", "bip", "threema", "wechat", "tencent.mm", "line.android", "element", "snapchat", "instagram", "mail",
                "outlook", "messag", "mesaj", "chat"))
            return R.string.warn_chat;
        if (canAlarm || containsAny(s, "alarm", "clock", "saat", "takvim", "calendar", "reminder", "hatirlat", "hatırlat"))
            return R.string.warn_alarm;
        return listeners ? R.string.warn_listener : 0;
    }

    private static boolean containsAny(String s, String... k) {
        for (String x : k) if (s.contains(x)) return true;
        return false;
    }

    static final String USAGE = "timeout 15 dumpsys batterystats --usage | grep '^ *UID u0a'";

    /**
     * Background mAh per uid from "UID u0a123: 4.10 fg: 1.2 (3m) bg: 0.9 (1h) fgs: … cached: …".
     * Empty if the phone does not measure background use; the total includes screen time, so it is not used instead.
     */
    static Map<Integer, Double> usage(String output) {
        Map<Integer, Double> m = new HashMap<>();
        if (output == null) return m;
        for (String s : output.split("\n")) {
            String[] p = s.trim().split("\\s+");
            if (p.length < 3 || !p[0].equals("UID") || !p[1].matches("u0a\\d+:")) continue;
            double t = 0;
            for (int i = 3; i + 1 < p.length; i++)
                if (p[i].equals("bg:") || p[i].equals("fgs:") || p[i].equals("cached:"))
                    try { t += Double.parseDouble(p[i + 1].replace(',', '.')); } catch (NumberFormatException ignored) { }
            if (t > 0) m.put(10000 + Integer.parseInt(p[1].substring(3, p[1].length() - 1)), t);
        }
        return m;
    }
}
