package vince.hub;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** The night begins or ends. */
public class NightAlarm extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        PendingResult r = goAsync();
        Night.update(c, r::finish);
    }
}
