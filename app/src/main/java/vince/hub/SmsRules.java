package vince.hub;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** SMS access logic without Android: which permissions count and the commands that change them. */
final class SmsRules {
    /** Permissions that show the content of a message. */
    static final Set<String> READING = Set.of("android.permission.READ_SMS", "android.permission.RECEIVE_SMS",
            "android.permission.RECEIVE_MMS", "android.permission.RECEIVE_WAP_PUSH");
    /** Same dialog in Android: an app that has this one gets the others without asking. */
    static final String SEND = "android.permission.SEND_SMS";

    private SmsRules() {}

    /** The app's SMS permissions; sending only if it can also read. */
    static List<String> requested(String[] permissions) {
        List<String> l = new ArrayList<>();
        if (permissions == null) return l;
        for (String p : permissions) if (READING.contains(p)) l.add(p);
        if (!l.isEmpty()) for (String p : permissions) if (p.equals(SEND)) l.add(p);
        return l;
    }

    /** granted: the app's granted permissions. An app that gets empty data does not count as reading. */
    static boolean reads(List<String> granted, Map<String, AppAccess.Op> ops) {
        for (String p : granted) {
            if (!READING.contains(p)) continue;
            AppAccess.Op o = ops.get(p.substring(p.lastIndexOf('.') + 1));
            if (o == null || !o.ignored()) return true;
        }
        return false;
    }

    /** user-fixed: Android refuses at once instead of showing the dialog again. */
    static String block(String pkg, List<String> permissions) {
        StringBuilder s = new StringBuilder();
        for (String p : permissions) {
            check(pkg, p);
            s.append("pm revoke ").append(pkg).append(' ').append(p).append("; pm set-permission-flags ")
                    .append(pkg).append(' ').append(p).append(" user-set user-fixed; ");
        }
        return s.toString();
    }

    static String allow(String pkg, List<String> permissions) {
        StringBuilder s = new StringBuilder();
        for (String p : permissions) {
            check(pkg, p);
            s.append("pm clear-permission-flags ").append(pkg).append(' ').append(p).append(" user-fixed; pm grant ")
                    .append(pkg).append(' ').append(p).append("; cmd appops set --uid ").append(pkg).append(' ')
                    .append(p.substring(p.lastIndexOf('.') + 1)).append(" allow; ");
        }
        return s.toString();
    }

    private static void check(String pkg, String permission) {
        if (!pkg.matches("[A-Za-z0-9_.]+") || !READING.contains(permission) && !permission.equals(SEND)) throw new IllegalArgumentException("name");
    }
}
