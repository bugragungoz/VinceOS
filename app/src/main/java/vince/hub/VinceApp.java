package vince.hub;

import android.app.Application;
import android.content.Context;

import rikka.shizuku.Shizuku;

public class VinceApp extends Application {
    @Override public void onCreate() {
        super.onCreate();
        // Processes started by Shizuku may load this class too; they need no listener.
        if (!getPackageName().equals(getProcessName())) return;
        Shizuku.addBinderReceivedListenerSticky(() -> {
            if (Shell.shizukuGranted()) restoreAll(this);
        });
    }

    /** When Shizuku starts and when the user grants access to it. */
    static void restoreAll(Context c) {
        PowerMode.restore(c);
        Vibration.restore(c);
        BatteryGuard.restore(c);
        WatcherClient.update(c);
        SystemPart.applyDefaults(c);
        if (Night.pending(c)) Night.update(c, () -> { });
    }
}
