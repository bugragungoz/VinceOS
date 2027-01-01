package vince.hub;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;

import java.time.ZoneId;
import java.util.Set;
import java.util.TreeSet;

/** Turns radios off for the night and on again in the morning, but only those that were on. */
final class Night {
    /** Each one: how it is read (prints 1 if on), and the command that turns it on and off. */
    enum Radio {
        WIFI(R.string.nt_wifi, true, "settings get global wifi_on", "cmd wifi set-wifi-enabled enabled", "cmd wifi set-wifi-enabled disabled"),
        BLUETOOTH(R.string.nt_bluetooth, true, "settings get global bluetooth_on", "cmd bluetooth_manager enable", "cmd bluetooth_manager disable"),
        LOCATION(R.string.nt_location, true, "cmd location is-location-enabled", "cmd location set-location-enabled true", "cmd location set-location-enabled false"),
        DATA(R.string.nt_data, false, "settings get global mobile_data", "svc data enable", "svc data disable");

        final int label;
        private final boolean byDefault;
        private final String read, on, off;

        Radio(int label, boolean byDefault, String read, String on, String off) {
            this.label = label; this.byDefault = byDefault; this.read = read; this.on = on; this.off = off;
        }
    }

    private static final String ON = "on", FROM = "from", TO = "to", OFF = "turned_off", BEGAN = "began";
    private static final long RETRY = 5 * 60_000;

    private Night() {}

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("night", Context.MODE_PRIVATE); }
    static boolean isOn(Context c) { return prefs(c).getBoolean(ON, false); }
    static int from(Context c) { return prefs(c).getInt(FROM, NightPlan.DEFAULT_FROM); }
    static int to(Context c) { return prefs(c).getInt(TO, NightPlan.DEFAULT_TO); }
    static boolean chosen(Context c, Radio r) { return prefs(c).getBoolean(r.name(), r.byDefault); }

    static void setOn(Context c, boolean on) { prefs(c).edit().putBoolean(ON, on).apply(); update(c, () -> { }); }
    static void setHours(Context c, int from, int to) { prefs(c).edit().putInt(FROM, from).putInt(TO, to).apply(); update(c, () -> { }); }
    /** Counts from the next night on: what is off now comes back in the morning in any case. */
    static void choose(Context c, Radio r, boolean on) { prefs(c).edit().putBoolean(r.name(), on).apply(); }

    static boolean now(Context c) { return isOn(c) && NightPlan.inside(System.currentTimeMillis(), from(c), to(c), ZoneId.systemDefault()); }
    static long next(Context c) { return NightPlan.next(System.currentTimeMillis(), from(c), to(c), ZoneId.systemDefault()); }

    /** False if there is nothing to do, now or later. */
    static boolean pending(Context c) { return isOn(c) || prefs(c).contains(OFF); }

    /** Also after a restart, when Shizuku starts and when the clock changes. done runs on the main thread. */
    static void update(Context c, Runnable done) {
        Context app = c.getApplicationContext();
        Shell.background(() -> apply(app), ok -> { schedule(app, ok); done.run(); });
    }

    /** False if it has to be tried again. */
    private static boolean apply(Context c) {
        SharedPreferences p = prefs(c);
        Set<String> off = new TreeSet<>(p.getStringSet(OFF, Set.of()));
        if (!now(c)) {
            if (off.isEmpty()) return true;
            // Right after a start a service may not answer yet. Such a radio stays on the list for the next try.
            off.removeAll(done(Shell.runNow(command(off, true))));
            if (off.isEmpty()) return p.edit().remove(OFF).remove(BEGAN).commit();
            p.edit().putStringSet(OFF, off).apply();
            return false;
        }
        long began = NightPlan.began(System.currentTimeMillis(), from(c), ZoneId.systemDefault());
        // Once per night: what the user turns on again stays on.
        if (p.getLong(BEGAN, 0) == began) return true;
        // Not in the middle of a call, which may run over Wi-Fi or a headset.
        if (c.getSystemService(AudioManager.class).getMode() != AudioManager.MODE_NORMAL) return false;
        String output = Shell.runNow(readAll());
        Set<String> on = on(output);
        if (on == null) return false;
        for (Radio r : Radio.values()) if (!chosen(c, r)) on.remove(r.name());
        off.addAll(on);
        // Written down first. Otherwise a radio could stay off for good if Vince ended in between.
        if (!p.edit().putStringSet(OFF, off).commit() || !done(Shell.runNow(command(on, false))).containsAll(on)) return false;
        return p.edit().putLong(BEGAN, began).commit();
    }

    /** Names of the radios whose command of command() went well. */
    static Set<String> done(String output) {
        Set<String> done = new TreeSet<>();
        if (output != null) for (String line : output.split("\n")) if (line.startsWith("@done ")) done.add(line.substring(6).trim());
        return done;
    }

    static String readAll() {
        StringBuilder s = new StringBuilder();
        for (Radio r : Radio.values()) s.append("echo \"").append(r).append(" $(").append(r.read).append(")\"; ");
        return s.append("echo @end").toString();
    }

    /** Names of the radios that are on; null if the output is not complete. */
    static Set<String> on(String output) {
        if (output == null || !output.trim().endsWith("@end")) return null;
        Set<String> on = new TreeSet<>();
        for (String line : output.split("\n")) {
            String[] w = line.trim().split(" ");
            // wifi_on is 2 if Wi-Fi was turned on in flight mode.
            if (w.length == 2 && (w[1].equals("1") || w[1].equals("2") || w[1].equals("true"))) on.add(w[0]);
        }
        return on;
    }

    static String command(Set<String> radios, boolean on) {
        StringBuilder s = new StringBuilder();
        for (Radio r : Radio.values()) if (radios.contains(r.name())) s.append(on ? r.on : r.off).append(" && echo \"@done ").append(r).append("\"; ");
        return s.toString();
    }

    private static void schedule(Context c, boolean done) {
        AlarmManager m = c.getSystemService(AlarmManager.class);
        PendingIntent i = PendingIntent.getBroadcast(c, 0, new Intent(c, NightAlarm.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        if (!isOn(c) && done) { m.cancel(i); return; }
        long at = done ? next(c) : System.currentTimeMillis() + RETRY;
        if (m.canScheduleExactAlarms()) m.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, i);
        else m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, i);
    }
}
