package vince.hub;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.function.Consumer;

/** Limits match vendor/init.vince.power.rc (kHz). */
enum PowerMode {
    SAVER("saver", R.string.power_saver, 652800, 1401600),
    BALANCED("balanced", R.string.power_balanced, 652800, 2016000),
    PERFORMANCE("performance", R.string.power_performance, 1401600, 2016000);

    private static final String FREQ = "/sys/devices/system/cpu/cpufreq/policy0/scaling_";
    static final String READ = "cat " + FREQ + "min_freq " + FREQ + "max_freq " + FREQ + "cur_freq";

    final String code;
    final int label, min, max;

    PowerMode(String code, int label, int min, int max) {
        this.code = code; this.label = label; this.min = min; this.max = max;
    }

    static PowerMode parse(String output) {
        int[] f = frequencies(output);
        if (f != null) for (PowerMode m : values()) if (m.min == f[0] && m.max == f[1]) return m;
        return null;
    }

    /** {minimum, maximum, current} or null. */
    static int[] frequencies(String output) {
        if (output == null) return null;
        String[] p = output.trim().split("\\s+");
        if (p.length != 3) return null;
        try {
            return new int[]{Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2])};
        } catch (NumberFormatException e) { return null; }
    }

    String applyCommand() { return "setprop debug.vince.power " + code + "; sleep 1; " + READ; }

    /** Applies the mode and reads it back; false if it did not take effect. */
    void apply(Context c, Consumer<Boolean> result) {
        Context app = c.getApplicationContext();
        Shell.run(applyCommand(), output -> {
            boolean done = parse(output) == this;
            if (done) prefs(app).edit().putString("power", code).apply();
            PowerTile.refresh(app);
            StatusWidget.refresh(app);
            result.accept(done);
        });
    }

    static PowerMode saved(Context c) {
        String s = prefs(c).getString("power", BALANCED.code);
        for (PowerMode m : values()) if (m.code.equals(s)) return m;
        return BALANCED;
    }

    /** A reboot resets the phone to balanced; restores the user's choice once access is available. */
    static void restore(Context c) {
        PowerMode m = saved(c);
        if (m == BALANCED) return;
        // Leave a mode that was set from a computer alone.
        Shell.run(READ, output -> { if (parse(output) == BALANCED) m.apply(c, x -> { }); });
    }

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("settings", Context.MODE_PRIVATE); }
}
