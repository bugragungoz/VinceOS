package vince.hub;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** App permission logic without Android: commands and output parsing. */
final class AppAccess {
    static final int ALLOW = 0, EMPTY = 1, DENY = 2;

    /** Permissions with a separate background permission: "allow" would also give background access. */
    private static final Set<String> FOREGROUND = Set.of("FINE_LOCATION", "COARSE_LOCATION", "CAMERA", "RECORD_AUDIO", "BODY_SENSORS");
    private static final Set<String> BY_APP_ID = Set.of("MANAGE_EXTERNAL_STORAGE", "USE_FULL_SCREEN_INTENT");
    private static final Pattern LINE = Pattern.compile("(?:Uid mode: )?([A-Z_0-9]+): ([a-z_]+)(.*)");
    private static final Pattern TIME = Pattern.compile("; time=\\+(\\S+) ago"), REJECT = Pattern.compile("; rejectTime=\\+(\\S+) ago");
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_.]+");

    private AppAccess() {}

    /** The command changed nothing, as far as its output tells. Null: it could not run. */
    static boolean failed(String output) { return output == null || output.contains("Exception") || output.contains("Error") || output.startsWith("ERROR: "); }

    static final class Op {
        /** First mode listed: the app id's mode if set, else the package's. */
        String mode;
        /** Age of the last use and of the last blocked use, such as "3h"; null if never. */
        String used, blocked;
        boolean ignored() { return "ignore".equals(mode) || "deny".equals(mode); }
    }

    /** Parses "cmd appops get PACKAGE". */
    static Map<String, Op> parse(String output) {
        Map<String, Op> m = new HashMap<>();
        for (String s : output.split("\n")) {
            Matcher l = LINE.matcher(s.trim());
            if (!l.matches()) continue;
            Op o = m.computeIfAbsent(l.group(1), k -> new Op());
            if (o.mode == null) o.mode = l.group(2);
            Matcher t = TIME.matcher(l.group(3));
            if (t.find()) o.used = largestUnit(t.group(1));
            t = REJECT.matcher(l.group(3));
            if (t.find()) o.blocked = largestUnit(t.group(1));
        }
        return m;
    }

    /** "1d2h3m4s567ms" -> "1d". */
    static String largestUnit(String duration) {
        Matcher m = Pattern.compile("^(\\d+)(ms|[dhms])").matcher(duration);
        return !m.find() ? duration : m.group(2).equals("ms") ? "1s" : m.group();
    }

    /** "android:read_contacts" -> READ_CONTACTS, the form used in the output. */
    static String opName(String publicName) {
        return publicName.substring(publicName.indexOf(':') + 1).toUpperCase(java.util.Locale.ROOT);
    }

    /**
     * Android 16 ignores a package mode for permissions; the app id's mode works. With it the app still sees
     * the permission as granted, but gets no data. "pm grant" first, so that a refused permission works too.
     */
    static String permissionCommand(String pkg, String permission, String op, int state, boolean background) {
        check(pkg, permission, op);
        String set = "cmd appops set --uid " + pkg + " " + op + " ";
        return switch (state) {
            case ALLOW -> "pm grant " + pkg + " " + permission + "; " + set + (FOREGROUND.contains(op) && !background ? "foreground; " : "allow; ");
            case EMPTY -> "pm grant " + pkg + " " + permission + "; " + set + "ignore; ";
            default -> "pm revoke " + pkg + " " + permission + "; ";
        };
    }

    /** For access that has no permission dialog, such as the clipboard. */
    static String specialCommand(String pkg, String op, boolean allow) {
        check(pkg, op);
        String mode = " " + op + (allow ? " allow; " : " ignore; "), set = "cmd appops set " + pkg + mode;
        // Android's settings store these for the app id, which wins over the package's mode.
        return BY_APP_ID.contains(op) ? "cmd appops set --uid " + pkg + mode + set : set;
    }

    private static void check(String... names) {
        for (String n : names) if (!NAME.matcher(n).matches()) throw new IllegalArgumentException("name");
    }
}
