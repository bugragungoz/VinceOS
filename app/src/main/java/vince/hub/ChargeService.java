package vince.hub;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;

/** Runs only while plugged in: a silent notification with current, power, temperature and time left, plus one alert per limit. */
public class ChargeService extends Service {
    private static final String INFO = "charge_info", ALERTS = "charge_alerts";
    private static final int INFO_ID = 1, LEVEL_ID = 2, HEAT_ID = 3;
    private static final long INTERVAL_MS = 10_000;
    static volatile boolean running;

    private final Handler clock = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::update, stop = this::finish;
    private SharedPreferences prefs;
    private CurrentMeter meter;
    private CurrentMeter.Alert alert;
    private Intent battery;
    private long lastUpdate;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            String a = String.valueOf(i.getAction());
            if (a.equals(Intent.ACTION_POWER_DISCONNECTED)) unplugged();
            else if (a.equals(Intent.ACTION_BATTERY_CHANGED)) batteryChanged(i);
            else if (a.equals(Intent.ACTION_SCREEN_ON)) update();
            else clock.removeCallbacks(tick);
        }
    };

    static boolean pluggedIn(Context c) {
        Intent i = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        return i != null && i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        prefs = getSharedPreferences("charge", MODE_PRIVATE);
        meter = new CurrentMeter(prefs.getString("meter", ""));
        alert = new CurrentMeter.Alert(prefs.getString("alerted", ""));
        NotificationManager n = getSystemService(NotificationManager.class);
        NotificationChannel info = new NotificationChannel(INFO, getString(R.string.charge_info), NotificationManager.IMPORTANCE_LOW);
        info.setShowBadge(false);
        n.createNotificationChannel(info);
        n.createNotificationChannel(new NotificationChannel(ALERTS, getString(R.string.charge_alerts), NotificationManager.IMPORTANCE_HIGH));
    }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        Notification n = info(getString(R.string.charging), getString(R.string.measuring));
        try {
            if (Build.VERSION.SDK_INT >= 34) startForeground(INFO_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            else startForeground(INFO_ID, n);
        } catch (RuntimeException e) { stopSelf(); return START_NOT_STICKY; }
        if (!running) {
            running = true;
            IntentFilter f = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            f.addAction(Intent.ACTION_POWER_DISCONNECTED);
            f.addAction(Intent.ACTION_SCREEN_ON);
            f.addAction(Intent.ACTION_SCREEN_OFF);
            registerReceiver(receiver, f);
        }
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        clock.removeCallbacksAndMessages(null);
        if (running) unregisterReceiver(receiver);
        running = false;
        super.onDestroy();
    }

    /** Ignores a brief loss of contact. Android's own "not charging" state settles meanwhile, or the new job would run at once. */
    private void unplugged() {
        clock.removeCallbacks(stop);
        clock.postDelayed(stop, 3000);
    }

    private void finish() {
        if (pluggedIn(this)) return;
        prefs.edit().remove("alerted").putString("meter", meter.encode()).apply();
        getSystemService(NotificationManager.class).cancel(LEVEL_ID);
        getSystemService(NotificationManager.class).cancel(HEAT_ID);
        stopSelf();
        ChargeJob.schedule(this); // A fresh job is ready at once if the charger returns within 15 minutes.
    }

    private void batteryChanged(Intent i) {
        if (i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) == 0) { unplugged(); return; }
        battery = i;
        int level = percent(i), heat = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
        int target = prefs.getInt("target", 80), limit = prefs.getInt("heat", 45);
        String before = alert.encode();
        if (alert.levelReached(level, target)) alert(LEVEL_ID, getString(R.string.battery_level, level), getString(R.string.charge_target_reached, target));
        if (alert.heatReached(heat, limit * 10)) alert(HEAT_ID, getString(R.string.battery_hot, heat / 10f), getString(R.string.battery_hot_info));
        if (!before.equals(alert.encode())) prefs.edit().putString("alerted", alert.encode()).apply();
        long elapsed = SystemClock.elapsedRealtime() - lastUpdate;
        if (lastUpdate == 0 || elapsed >= INTERVAL_MS) update();
    }

    /** Every 10 seconds while the screen is on, never while it is off. */
    private void update() {
        clock.removeCallbacks(tick);
        if (battery == null || !running || !getSystemService(PowerManager.class).isInteractive() && lastUpdate != 0) return;
        long now = SystemClock.elapsedRealtime(), wait = lastUpdate == 0 ? 0 : lastUpdate + INTERVAL_MS - now;
        if (wait > 0) { clock.postDelayed(tick, wait); return; }
        lastUpdate = now;
        clock.postDelayed(tick, INTERVAL_MS);

        BatteryManager b = getSystemService(BatteryManager.class);
        int level = percent(battery), status = battery.getIntExtra(BatteryManager.EXTRA_STATUS, 0);
        boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING;
        long raw = b.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
        String before = meter.encode();
        meter.add(raw, charging, level);
        if (!before.equals(meter.encode())) prefs.edit().putString("meter", meter.encode()).apply();
        Integer current = meter.current(raw);
        int mv = CurrentMeter.millivolts(battery.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0));

        boolean full = status == BatteryManager.BATTERY_STATUS_FULL || level >= 100;
        String text = current == null ? getString(full ? R.string.no_current : R.string.measuring_current)
                : mv > 0 ? getString(R.string.current_power, current, current * (long) mv / 1e6) : getString(R.string.current_only, current);
        text += ", " + getString(R.string.degrees, battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f);
        String title;
        if (full) title = getString(R.string.battery_full, level);
        else if (!charging) title = getString(R.string.battery_paused, level);
        else if (current != null && meter.directionKnown() && current < 0) title = getString(R.string.battery_weak_charger, level);
        else {
            int m = CurrentMeter.minutesLeft(b.computeChargeTimeRemaining(), b.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER), level, current);
            title = m <= 0 ? getString(R.string.battery_level, level)
                    : m >= 60 ? getString(R.string.battery_hours_left, level, m / 60, m % 60) : getString(R.string.battery_minutes_left, level, m);
        }
        getSystemService(NotificationManager.class).notify(INFO_ID, info(title, text));
    }

    private static int percent(Intent i) {
        return i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / Math.max(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
    }

    private Notification info(String title, String text) {
        return builder(INFO, title, text).setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false)
                .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE).build();
    }

    private void alert(int id, String title, String text) {
        getSystemService(NotificationManager.class).notify(id, builder(ALERTS, title, text).setAutoCancel(true).build());
    }

    private Notification.Builder builder(String channel, String title, String text) {
        return new Notification.Builder(this, channel).setSmallIcon(R.drawable.ic_bolt).setContentTitle(title).setContentText(text)
                .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));
    }
}
