package vince.merkez;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;

/** SMS kodu bildirimindeki düğmeler. Dışa kapalıdır; kodu taşımaz. */
public class KodDugmesi extends BroadcastReceiver {
    static final String KOPYALA = "vince.merkez.KOD_KOPYALA", SIL = "vince.merkez.PANO_SIL";

    @Override public void onReceive(Context c, Intent i) {
        if (SIL.equals(i.getAction())) {
            c.getSystemService(ClipboardManager.class).clearPrimaryClip();
            c.getSystemService(NotificationManager.class).cancel(SmsKodu.BILDIRIM);
        } else if (KOPYALA.equals(i.getAction())) {
            PendingResult b = goAsync();
            if (SmsKodu.bekleyeniKopyala(c, b)) return;
            b.finish();
            c.getSystemService(NotificationManager.class).cancel(SmsKodu.BILDIRIM);
            Toast.makeText(c, "Kod artık bellekte değil. Mesajı açıp kopyala.", Toast.LENGTH_LONG).show();
        }
    }
}
