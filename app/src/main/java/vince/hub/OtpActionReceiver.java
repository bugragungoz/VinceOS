package vince.hub;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;

/** Buttons of the SMS code notification. Not exported; the intent never carries the code. */
public class OtpActionReceiver extends BroadcastReceiver {
    static final String COPY = "vince.hub.COPY_CODE", CLEAR = "vince.hub.CLEAR_CLIPBOARD";

    @Override public void onReceive(Context c, Intent i) {
        if (CLEAR.equals(i.getAction())) {
            c.getSystemService(ClipboardManager.class).clearPrimaryClip();
            c.getSystemService(NotificationManager.class).cancel(OtpReceiver.NOTIFICATION);
        } else if (COPY.equals(i.getAction())) {
            PendingResult r = goAsync();
            if (OtpReceiver.copyPending(c, r)) return;
            r.finish();
            c.getSystemService(NotificationManager.class).cancel(OtpReceiver.NOTIFICATION);
            Toast.makeText(c, R.string.otp_expired, Toast.LENGTH_LONG).show();
        }
    }
}
