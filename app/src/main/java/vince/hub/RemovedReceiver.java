package vince.hub;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** A removed app loses its place on the SMS list, so another app cannot come back under its name. */
public class RemovedReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (Intent.ACTION_PACKAGE_FULLY_REMOVED.equals(i.getAction()) && i.getData() != null)
            SmsActivity.allow(c, i.getData().getSchemeSpecificPart(), false);
    }
}
