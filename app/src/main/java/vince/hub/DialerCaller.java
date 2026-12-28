package vince.hub;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;

/** Recognizes the ROM's own dialer. */
final class DialerCaller {
    private static final String DIALER = "com.android.dialer";

    private DialerCaller() {}

    /** True if pkg is the preinstalled dialer and really runs as uid. */
    static boolean matches(Context c, String pkg, int uid) {
        if (!DIALER.equals(pkg)) return false;
        try {
            ApplicationInfo a = c.getPackageManager().getApplicationInfo(DIALER, 0);
            return a.uid == uid && (a.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
        } catch (PackageManager.NameNotFoundException e) { return false; }
    }
}
