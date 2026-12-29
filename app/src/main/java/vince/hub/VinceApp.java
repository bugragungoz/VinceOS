package vince.hub;

import android.app.Application;

import rikka.shizuku.Shizuku;

public class VinceApp extends Application {
    @Override public void onCreate() {
        super.onCreate();
        // Processes started by Shizuku may load this class too; they need no listener.
        if (!getPackageName().equals(getProcessName())) return;
        Shizuku.addBinderReceivedListenerSticky(() -> {
            if (!Shell.shizukuGranted()) return;
            PowerMode.restore(this);
            Vibration.restore(this);
            BatteryGuard.restore(this);
            WatcherClient.update(this);
        });
    }
}
