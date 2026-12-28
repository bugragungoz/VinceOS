package vince.hub;

import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;

/** ROM features that are hard to find. Keys and screens are from the LineageOS lineage-23.2 source. */
enum HiddenFeature {
    ONE_HANDED(Group.SCREEN, R.string.hf_one_handed, R.string.hf_one_handed_info,
            "secure one_handed_mode_enabled", "1", R.string.details, "com.android.settings", "android.settings.action.ONE_HANDED_SETTINGS"),
    EXTRA_DIM(Group.SCREEN, R.string.hf_extra_dim, R.string.hf_extra_dim_info,
            "secure reduce_bright_colors_activated", "1", R.string.details, "com.android.settings", "android.settings.REDUCE_BRIGHT_COLORS_SETTINGS"),
    NETWORK_SPEED(Group.SCREEN, R.string.hf_network_speed, R.string.hf_network_speed_info,
            "--lineage secure network_traffic_mode", "3", R.string.status_bar_settings, "org.lineageos.lineageparts", "org.lineageos.lineageparts.STATUS_BAR_SETTINGS"),
    LIVE_DISPLAY(Group.SCREEN, R.string.hf_live_display, R.string.hf_live_display_info,
            null, null, R.string.open, "org.lineageos.lineageparts", "org.lineageos.lineageparts.LIVEDISPLAY_SETTINGS"),
    BUTTONS(Group.SCREEN, R.string.hf_buttons, R.string.hf_buttons_info,
            null, null, R.string.open, "org.lineageos.lineageparts", "org.lineageos.lineageparts.BUTTON_SETTINGS"),

    FLASH(Group.NOTIFICATIONS, R.string.hf_flash, R.string.hf_flash_info,
            "system camera_flash_notification", "1", R.string.details, "com.android.settings", "android.settings.FLASH_NOTIFICATIONS_SETTINGS"),
    HISTORY(Group.NOTIFICATIONS, R.string.hf_history, R.string.hf_history_info,
            "secure notification_history_enabled", "1", R.string.open_history, "com.android.settings", "android.settings.NOTIFICATION_HISTORY"),
    PROFILES(Group.NOTIFICATIONS, R.string.hf_profiles, R.string.hf_profiles_info,
            null, null, R.string.open, "org.lineageos.lineageparts", "org.lineageos.lineageparts.PROFILES_SETTINGS"),

    CHARGING(Group.BATTERY, R.string.hf_charging, R.string.hf_charging_info,
            null, null, R.string.open, "org.lineageos.lineageparts", "org.lineageos.lineageparts.CHARGING_CONTROL_SETTINGS"),

    PRIVATE_SPACE(Group.PRIVACY, R.string.hf_private_space, R.string.hf_private_space_info,
            null, null, R.string.open, "com.android.settings", "android.settings.SECURITY_SETTINGS"),
    HIDDEN_APPS(Group.PRIVACY, R.string.hf_hidden_apps, R.string.hf_hidden_apps_info,
            null, null, R.string.open, "com.android.launcher3", Intent.ACTION_APPLICATION_PREFERENCES),
    BLOCK_INTERNET(Group.PRIVACY, R.string.hf_block_internet, R.string.hf_block_internet_info,
            null, null, R.string.choose, "com.android.settings", "android.settings.IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS"),
    BACKUP(Group.PRIVACY, R.string.hf_backup, R.string.hf_backup_info,
            null, null, R.string.open, "com.android.settings", "com.android.settings.BACKUP_SETTINGS"),

    EQUALIZER(Group.SOUND, R.string.hf_equalizer, R.string.hf_equalizer_info,
            null, null, R.string.open, "org.lineageos.audiofx", Intent.ACTION_MAIN),
    RADIO(Group.SOUND, R.string.hf_radio, R.string.hf_radio_info,
            null, null, R.string.open, "com.android.fmradio", Intent.ACTION_MAIN),
    SCREEN_RECORD(Group.SOUND, R.string.hf_record, R.string.hf_record_info,
            null, null, R.string.show, null, null),
    LONG_SCREENSHOT(Group.SOUND, R.string.hf_long_screenshot, R.string.hf_long_screenshot_info,
            null, null, 0, null, null);

    enum Group {
        SCREEN(R.string.hf_group_screen), NOTIFICATIONS(R.string.hf_group_notifications), BATTERY(R.string.battery),
        PRIVACY(R.string.hf_group_privacy), SOUND(R.string.hf_group_sound);
        final int label;
        Group(int label) { this.label = label; }
    }

    final Group group;
    /** button: 0 if the row has none. */
    final int label, info, button;
    /** Table and key as used after "settings get/put"; null for rows without a switch. */
    final String setting;
    private final String onValue, pkg, action;

    HiddenFeature(Group group, int label, int info, String setting, String onValue, int button, String pkg, String action) {
        this.group = group; this.label = label; this.info = info; this.setting = setting; this.onValue = onValue;
        this.button = button; this.pkg = pkg; this.action = action;
    }

    /** Prints one line per switch, plus whether the ROM supports one-handed mode. */
    static String readAll() {
        StringBuilder s = new StringBuilder();
        for (HiddenFeature f : values()) if (f.setting != null) s.append("echo \"").append(f.name()).append(" $(settings ")
                .append(f.command("get")).append(" 2>&1 | head -n 1)\"; ");
        return s.append("echo \"SUPPORTED $(getprop ro.support_one_handed_mode)\"").toString();
    }

    String writeCommand(boolean on) { return "settings " + command("put") + " " + (on ? onValue : "0") + "; "; }

    private String command(String verb) {
        return setting.startsWith("--lineage ") ? "--lineage " + verb + setting.substring(9) : verb + " " + setting;
    }

    /** On or off; null if unreadable or not supported by the ROM. */
    Boolean parse(String output) {
        if (output == null || this == ONE_HANDED && !output.contains("SUPPORTED true") && !output.contains("SUPPORTED 1")) return null;
        for (String s : output.split("\n")) if (s.startsWith(name() + " ")) {
            String v = s.substring(name().length() + 1).trim();
            return v.equals("null") ? Boolean.FALSE : v.matches("-?\\d+") ? (Boolean) !v.equals("0") : null;
        }
        return null;
    }

    Intent intent(Context c) {
        if (pkg == null) return null;
        if (Intent.ACTION_MAIN.equals(action)) return c.getPackageManager().getLaunchIntentForPackage(pkg);
        Intent i = new Intent(action).setPackage(pkg);
        if (this == HIDDEN_APPS) i.putExtra(":settings:fragment_args_key", "pref_trust_apps");
        if (this == BLOCK_INTERNET) i.setData(android.net.Uri.fromParts("package", c.getPackageName(), null));
        return i;
    }

    /** Rows whose target is missing on this phone or closed to us are hidden. */
    boolean available(Context c) {
        PackageManager m = c.getPackageManager();
        switch (this) {
            case SCREEN_RECORD: case LONG_SCREENSHOT: return true;
            case FLASH: if (!m.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)) return false; break;
            case EXTRA_DIM: if (!systemFlag("config_reduceBrightColorsAvailable")) return false; break;
            case BACKUP: if (!hasPackage(m, "com.stevesoltys.seedvault")) return false; break;
            // The private space screen is not exported: check that it exists, but open the security page.
            case PRIVATE_SPACE: if (!hasActivity(m, "com.android.settings", "com.android.settings.privatespace.PrivateSpaceAuthenticationActivity")) return false; break;
            case HIDDEN_APPS: if (!hasActivity(m, "com.android.launcher3", "com.android.launcher3.lineage.trust.TrustAppsActivity")) return false; break;
            default:
        }
        Intent i = intent(c);
        ResolveInfo r = i == null ? null : m.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY);
        if (r == null && i != null && i.getComponent() != null) r = m.resolveActivity(i, 0);
        ActivityInfo a = r == null ? null : r.activityInfo;
        return a != null && a.exported && (a.permission == null || c.checkSelfPermission(a.permission) == PackageManager.PERMISSION_GRANTED);
    }

    static boolean open(Context c, Intent i) {
        try { c.startActivity(i); return true; } catch (ActivityNotFoundException | SecurityException | NullPointerException e) { return false; }
    }

    private static boolean hasPackage(PackageManager m, String p) {
        try { return m.getApplicationInfo(p, 0).enabled; } catch (PackageManager.NameNotFoundException e) { return false; }
    }

    private static boolean hasActivity(PackageManager m, String p, String name) {
        try { return hasPackage(m, p) && m.getActivityInfo(new ComponentName(p, name), 0) != null; }
        catch (PackageManager.NameNotFoundException e) { return false; }
    }

    private static boolean systemFlag(String name) {
        int id = Resources.getSystem().getIdentifier(name, "bool", "android");
        return id == 0 || Resources.getSystem().getBoolean(id);
    }
}
