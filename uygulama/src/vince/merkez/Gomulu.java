package vince.merkez;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** APK içinde değiştirilmeden taşınan özgün uygulamalar. */
enum Gomulu {
    SHIZUKU("Shizuku", "moe.shizuku.privileged.api", "shizuku.apk", "Root'suz yetki verir; güç modları ve hızlı ayarlar bunu kullanır"),
    SDMAID("SD Maid SE", "eu.darken.sdmse", "sdmaid.apk", "Gereksiz dosya temizliği"),
    DOSYALAR("Material Files", "me.zhanghai.android.files", "materialfiles.apk", "Dosya yöneticisi"),
    KAMERA("Kamera", "app.grapheneos.camera", "kamera.apk", "GrapheneOS Kamera: hızlı açılır, sade arayüz"),
    HYPATIA("Hypatia", "org.maintainteam.hypatia", "hypatia.apk", "Açık kaynak antivirüs: dosya ve uygulama tarar"),
    KUMANDA("IR Blaster", "org.nslabs.ir_blaster", "kumanda.apk", "Kızılötesi kumanda: TV, klima ve başka cihazlar");

    final String ad, paket, dosya, aciklama;

    Gomulu(String ad, String paket, String dosya, String aciklama) {
        this.ad = ad; this.paket = paket; this.dosya = dosya; this.aciklama = aciklama;
    }

    PackageInfo kurulu(Context c) {
        try { return c.getPackageManager().getPackageInfo(paket, 0); }
        catch (PackageManager.NameNotFoundException e) { return null; }
    }

    /** Özgün imza korunur; kurulumu Android onaylatır. */
    void kur(Context c) throws IOException {
        PackageInstaller y = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams p =
                new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setAppPackageName(paket);
        int no = y.createSession(p);
        try (PackageInstaller.Session o = y.openSession(no)) {
            try (InputStream g = c.getAssets().open(dosya); OutputStream k = o.openWrite(dosya, 0, -1)) {
                byte[] t = new byte[65536];
                for (int n; (n = g.read(t)) > 0; ) k.write(t, 0, n);
                o.fsync(k);
            }
            Intent i = new Intent(c, KurulumSonucu.class).putExtra("ad", ad);
            o.commit(PendingIntent.getBroadcast(c, no, i,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE).getIntentSender());
        } catch (IOException | RuntimeException e) {
            y.abandonSession(no);
            throw e;
        }
    }
}
