package vince.hub;

import android.app.Application;

import java.io.IOException;

import rikka.shizuku.Shizuku;

public class VinceApp extends Application {
    @Override public void onCreate() {
        super.onCreate();
        // Processes started by Shizuku may load this class too; they need no listener.
        if (!getPackageName().equals(getProcessName())) return;
        // Load the number list now so the dialer gets a quick answer later.
        new Thread(() -> {
            try { Reputation.get(this); } catch (IOException e) { /* NumberCheck retries */ }
        }, "reputation").start();
        Shizuku.addBinderReceivedListenerSticky(() -> {
            if (!Shell.shizukuGranted()) return;
            PowerMode.restore(this);
            Vibration.restore(this);
            BatteryGuard.restore(this);
            WatcherClient.update(this);
        });
    }
}
