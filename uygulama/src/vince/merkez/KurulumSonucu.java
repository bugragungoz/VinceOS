package vince.merkez;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

public class KurulumSonucu extends BroadcastReceiver {
    /** Açık olan ana ekranın yenileyicisi; ekran kapalıyken null. */
    static Runnable dinleyen;

    @Override public void onReceive(Context c, Intent i) {
        int d = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (d == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent onay = i.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class);
            if (onay != null) c.startActivity(onay.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return;
        }
        if (dinleyen != null) dinleyen.run();
        if (d == PackageInstaller.STATUS_FAILURE_ABORTED) return;
        String ad = i.getStringExtra("ad");
        Toast.makeText(c, d == PackageInstaller.STATUS_SUCCESS ? ad + " kuruldu"
                : ad + " kurulamadı: " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE), Toast.LENGTH_LONG).show();
    }
}
