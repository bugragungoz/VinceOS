package vince.hub;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.provider.MediaStore;
import android.provider.Telephony;

import java.util.List;

/** Parts of the ROM few people need. Off unless the user turns them on; the state is always read from the phone. */
enum SystemPart {
    ESIM(R.string.part_esim, R.string.part_esim_info, null, "com.google.android.euicc", "com.qualcomm.qti.lpa", "jp.project2by2.c330ae.EuiccOverlay"),
    REMOTE_SIM(R.string.part_remote_sim, R.string.part_remote_sim_info, null, "com.qualcomm.uimremoteclient", "com.qualcomm.uimremoteserver"),
    EMBMS(R.string.part_embms, R.string.part_embms_info, null, "com.qualcomm.embms"),
    /** Cannot register its service in this ROM, but starts at every boot. */
    AT_COMMANDS(R.string.part_at, R.string.part_at_info, null, "com.qualcomm.atfwd"),
    OLD_NETWORK(R.string.part_old_network, R.string.part_old_network_info, null, "com.qualcomm.qti.networksetting"),
    HOTWORD(R.string.part_hotword, R.string.part_hotword_info, null, "com.android.hotwordenrollment.okgoogle", "com.android.hotwordenrollment.xgoogle"),
    BROWSER(R.string.part_browser, R.string.part_browser_info, null, "org.lineageos.jelly"),
    MESSAGING(R.string.part_messaging, R.string.part_messaging_info, null, "com.android.messaging"),
    /** GrapheneOS Camera comes with the ROM, so there would be two after a data wipe. */
    CAMERA(R.string.part_camera, R.string.part_camera_info, null, "org.lineageos.aperture"),
    EQUALIZER(R.string.part_equalizer, R.string.part_equalizer_info, null, "org.lineageos.audiofx"),
    PROFILES(R.string.part_profiles, R.string.part_profiles_info, null, "org.lineageos.profiles"),
    EXTRAS(R.string.part_extras, R.string.part_extras_info, null, "com.android.egg", "org.lineageos.backgrounds", "com.android.dreams.basic",
            "com.android.dreams.phototable", "com.android.wallpaper.livepicker", "com.android.printservice.recommendation", "com.android.bookmarkprovider"),
    PLAY_SENSORS(R.string.part_play_sensors, R.string.part_play_sensors_info, "com.google.android.gms", "CAMERA", "RECORD_AUDIO"),
    PLAY_CALLS(R.string.part_play_calls, R.string.part_play_calls_info, "com.google.android.gms", "READ_CALL_LOG", "WRITE_CALL_LOG", "PROCESS_OUTGOING_CALLS");

    final int label, info;
    /** The app whose permissions this is about; null if the names are packages. */
    private final String app;
    private final String[] names;

    SystemPart(int label, int info, String app, String... names) {
        this.label = label; this.info = info; this.app = app; this.names = names;
    }

    boolean installed(PackageManager m) {
        if (app != null) return enabled(m, app) != null;
        for (String n : names) if (enabled(m, n) != null) return true;
        return false;
    }

    boolean isOn(PackageManager m) {
        for (String n : names) if (app == null ? Boolean.TRUE.equals(enabled(m, n))
                : m.checkPermission("android.permission." + n, app) == PackageManager.PERMISSION_GRANTED) return true;
        return false;
    }

    /** True if the phone would be left without a browser, a camera or an SMS app. */
    boolean needed(Context c) {
        if (this == MESSAGING) return names[0].equals(Telephony.Sms.getDefaultSmsPackage(c));
        PackageManager m = c.getPackageManager();
        if (this == CAMERA) return m.queryIntentActivities(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), PackageManager.MATCH_ALL)
                .stream().allMatch(x -> x.activityInfo.packageName.equals(names[0]));
        if (this != BROWSER) return false;
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.org")).addCategory(Intent.CATEGORY_BROWSABLE);
        ResolveInfo r = m.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY);
        if (r != null && r.activityInfo.packageName.equals(names[0])) return true;
        List<ResolveInfo> all = m.queryIntentActivities(i, PackageManager.MATCH_ALL);
        return all.stream().allMatch(x -> x.activityInfo.packageName.equals(names[0]));
    }

    String command(PackageManager m, boolean on) {
        StringBuilder s = new StringBuilder();
        for (String n : names) {
            if (app != null) s.append(on ? "pm grant " : "pm revoke ").append(app).append(" android.permission.").append(n);
            else if (enabled(m, n) != null) s.append(on ? "pm enable --user 0 " : "pm disable-user --user 0 ").append(n);
            else continue;
            s.append(" >/dev/null 2>&1; ");
        }
        return s.toString();
    }

    /** Remembers that this part was decided, so a restart does not undo what the user chose. */
    void decided(Context c) { prefs(c).edit().putBoolean(name(), true).apply(); }

    /** Turns off every part not decided yet: once after a data wipe, later for parts that were still needed. */
    static void applyDefaults(Context c) {
        Shell.background(() -> {
            StringBuilder s = new StringBuilder();
            for (SystemPart p : values()) if (pending(c, p) && !p.needed(c)) s.append(p.command(c.getPackageManager(), false));
            return s.toString();
        }, s -> {
            if (s != null && !s.isEmpty()) Shell.run(s, x -> finish(c)); else finish(c);
        });
    }

    private static boolean pending(Context c, SystemPart p) { return !prefs(c).getBoolean(p.name(), false) && p.installed(c.getPackageManager()); }

    private static void finish(Context c) { for (SystemPart p : values()) if (pending(c, p) && !p.isOn(c.getPackageManager())) p.decided(c); }

    private static Boolean enabled(PackageManager m, String p) {
        try { return m.getApplicationInfo(p, 0).enabled; } catch (PackageManager.NameNotFoundException e) { return null; }
    }

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("parts", Context.MODE_PRIVATE); }
}
