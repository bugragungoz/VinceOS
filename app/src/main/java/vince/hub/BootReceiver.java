package vince.hub;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Restores the power mode at boot on rooted phones. For Shizuku see VinceApp. */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        // After an update Shizuku ends the old watcher; this process is running, so start the new one here.
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) PowerMode.restore(c);
        SecurityJob.schedule(c);
        WatcherClient.update(c);
    }
}
