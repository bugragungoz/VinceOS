package vince.hub;

import java.util.Map;
import java.util.Set;

/** What an app with voice and video calls needs to work. Logic without Android. */
enum CallNeed {
    MICROPHONE("RECORD_AUDIO", "RECORD_AUDIO", true, R.string.cn_microphone),
    CAMERA("CAMERA", "CAMERA", true, R.string.cn_camera),
    /** An incoming call is a notification. */
    NOTIFICATIONS("POST_NOTIFICATIONS", "POST_NOTIFICATION", true, R.string.cn_notifications),
    HEADSET("BLUETOOTH_CONNECT", "BLUETOOTH_CONNECT", true, R.string.cn_headset),
    /** The page of an incoming call over the lock screen. Has no dialog, only an app op. */
    FULL_SCREEN("USE_FULL_SCREEN_INTENT", "USE_FULL_SCREEN_INTENT", true, R.string.cn_full_screen),
    /** A small window during the call. The fraud guard takes it back unless it knows. */
    OVERLAY("SYSTEM_ALERT_WINDOW", "SYSTEM_ALERT_WINDOW", false, R.string.cn_overlay),
    CONTACTS("READ_CONTACTS", "READ_CONTACTS", false, R.string.cn_contacts);

    final String permission, op;
    /** Calls suffer without it; the others are a matter of taste. */
    final boolean required;
    final int label;

    CallNeed(String permission, String op, boolean required, int label) {
        this.permission = "android.permission." + permission; this.op = op; this.required = required; this.label = label;
    }

    /** granted: permissions of the package; ops: from AppAccess.parse. */
    boolean met(Set<String> granted, Map<String, AppAccess.Op> ops) {
        AppAccess.Op o = ops.get(op);
        // Android lists a refused permission as an ignored op as well.
        if (this == OVERLAY) return o != null && o.mode.equals("allow");
        return granted.contains(permission) && (o == null || !o.ignored());
    }

    String command(String pkg, boolean on) {
        if (this == FULL_SCREEN || this == OVERLAY) return AppAccess.specialCommand(pkg, op, on);
        return AppAccess.permissionCommand(pkg, permission, op, on ? AppAccess.ALLOW : AppAccess.DENY, false);
    }
}
