package vince.hub;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** The time of the automatic scan has come. */
public class ScanAlarm extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) { AntivirusJob.scan(c); }
}
