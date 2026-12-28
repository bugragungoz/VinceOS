package vince.dialertest;

import android.app.Activity;
import android.content.ComponentName;
import android.net.Uri;
import android.os.Bundle;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;

/** Starts a fake incoming call that never reaches the network. Without "number" the caller is hidden. */
public class CallActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Bundle extras = new Bundle();
        String number = getIntent().getStringExtra("number");
        if (number != null) {
            extras.putParcelable(TelecomManager.EXTRA_INCOMING_CALL_ADDRESS, Uri.fromParts("tel", number, null));
        }
        getSystemService(TelecomManager.class).addNewIncomingCall(
                new PhoneAccountHandle(new ComponentName(this, FakeLine.class), "test"), extras);
        finish();
    }
}
