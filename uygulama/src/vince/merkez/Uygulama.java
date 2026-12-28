package vince.merkez;

import android.app.Application;

import rikka.shizuku.Shizuku;

public class Uygulama extends Application {
    @Override public void onCreate() {
        super.onCreate();
        // Shizuku'nun başlattığı komut süreci de bu sınıfı yükleyebilir; orada dinleyici gerekmez.
        if (!getPackageName().equals(getProcessName())) return;
        Shizuku.addBinderReceivedListenerSticky(() -> {
            if (!Yetki.shizukuIzinli()) return;
            Guc.geriKoy(this);
            Pil.geriKoy(this);
            BekciBag.guncelle(this);
        });
    }
}
