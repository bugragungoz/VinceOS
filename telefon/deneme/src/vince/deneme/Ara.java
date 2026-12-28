package vince.deneme;

import android.app.Activity;
import android.content.ComponentName;
import android.net.Uri;
import android.os.Bundle;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;

/** Şebekeye çıkmayan sahte gelen arama başlatır. */
public class Ara extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Bundle e = new Bundle();
        String n = getIntent().getStringExtra("no");
        if (n != null) e.putParcelable(TelecomManager.EXTRA_INCOMING_CALL_ADDRESS, Uri.fromParts("tel", n, null));
        getSystemService(TelecomManager.class).addNewIncomingCall(
                new PhoneAccountHandle(new ComponentName(this, Hat.class), "deneme"), e);
        finish();
    }
}
