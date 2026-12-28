package vince.merkez;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Root varsa güç modunu açılışta geri koyar. Shizuku yolu için bkz. Uygulama. */
public class Acilis extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        // Güncellemede Shizuku eski bekçiyi kapatır; süreç başladığı için yenisini de burada başlatmak yeter.
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) Guc.geriKoy(c);
        BekciBag.guncelle(c);
    }
}
