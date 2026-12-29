package vince.hub;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** A removed app loses its place on the lists of the fraud guard, so another app cannot come back under its name. */
public class RemovedReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (Intent.ACTION_PACKAGE_FULLY_REMOVED.equals(i.getAction()) && i.getData() != null)
            for (Guard g : Guard.values()) WatcherClient.allow(c, g, i.getData().getSchemeSpecificPart(), false);
    }
}
