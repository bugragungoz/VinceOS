package vince.hub;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.Toast;

/** Motor voltage, set through vendor/init.vince.power.rc. Android has no strength setting for this motor. */
enum Vibration {
    WEAK("weak", R.string.vibration_weak), NORMAL("normal", R.string.vibration_normal), STRONG("strong", R.string.vibration_strong);

    private static final String PROPERTY = "debug.vince.vibration", KEY = "vibration";
    final String code;
    final int label;

    Vibration(String code, int label) { this.code = code; this.label = label; }

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("settings", Context.MODE_PRIVATE); }

    static Vibration saved(Context c) {
        String s = prefs(c).getString(KEY, NORMAL.code);
        for (Vibration v : values()) if (v.code.equals(s)) return v;
        return NORMAL;
    }

    static void show(Activity a) {
        String[] labels = new String[values().length];
        for (Vibration v : values()) labels[v.ordinal()] = a.getString(v.label);
        new AlertDialog.Builder(a).setTitle(R.string.vibration)
                .setSingleChoiceItems(labels, saved(a).ordinal(), (d, i) -> {
                    Vibration v = values()[i];
                    // Vibrate so the choice can be felt.
                    Shell.run("setprop " + PROPERTY + " " + v.code + "; getprop " + PROPERTY
                            + "; sleep 0.3; cmd vibrator_manager synced -f oneshot 250 >/dev/null 2>&1", output -> {
                        if (output != null && output.trim().equals(v.code)) prefs(a).edit().putString(KEY, v.code).apply();
                        else Toast.makeText(a, R.string.change_failed, Toast.LENGTH_LONG).show();
                    });
                }).setPositiveButton(R.string.ok, null).show();
    }

    /** After a backup was put back. */
    static void apply(Context c) { Shell.run("setprop " + PROPERTY + " " + saved(c).code, output -> { }); }

    /** A reboot returns to the kernel's value. */
    static void restore(Context c) {
        Vibration v = saved(c);
        if (v != NORMAL) Shell.run("setprop " + PROPERTY + " " + v.code, output -> { });
    }
}
