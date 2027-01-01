package vince.hub;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Restores the power mode at boot on rooted phones. For Shizuku see VinceApp. */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        AntivirusJob.schedule(c);
        if (Night.pending(c)) {
            PendingResult r = goAsync();
            Night.update(c, r::finish);
        }
        if (Intent.ACTION_TIME_CHANGED.equals(i.getAction()) || Intent.ACTION_TIMEZONE_CHANGED.equals(i.getAction())) { ClockWidget.refresh(c); return; }
        // After an update this replaces the old watcher; see WatcherClient.serviceArgs.
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) PowerMode.restore(c);
        SecurityJob.schedule(c);
        // Without the watcher, apps installed meanwhile were not looked at.
        AntivirusJob.newApps(c);
        WatcherClient.update(c);
    }
}
