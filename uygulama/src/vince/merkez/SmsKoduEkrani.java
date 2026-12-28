package vince.merkez;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

public class SmsKoduEkrani extends Sayfa {
    private Switch anahtar;
    private TextView durum;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout ic = sayfa("SMS kodunu kopyala");
        LinearLayout k = kart(ic, "Kopyalama");
        anahtar = anahtar(satir(k, "Gelen kodu kopyala", "Tek kullanımlık kod geldiğinde panoya alınır, 1 dakika sonra silinir"),
                "Gelen kodu kopyala", this::degistir);
        durum = ekle(k, yazi("", 15, R.color.soluk, false));
        ekle(k, dugme("Örnek mesajla dene", () -> SmsKodu.isle(this, "ÖRNEK", "Doğrulama kodunuz: 123456", null)));
        ekle(k, dugme("Örnek ödeme mesajıyla dene", () -> SmsKodu.isle(this, "ÖRNEK", "1.250,00 TL ödeme için onay kodunuz: 123456", null)));
        k = kart(ic, "Nasıl davranır");
        ekle(k, yazi("Giriş ve doğrulama kodları kendiliğinden kopyalanır.\n\nPara işlemi, şifre değişikliği, yeni cihaz ya da kart "
                + "tanıtma kodlarında önce gönderen, işlem ve tutar gösterilir; kopyalamak için dokunman gerekir. Dolandırıcılar en çok "
                + "bu kodları ister.\n\nGönderen adı taklit edilebilir, tek başına güvence değildir.\n\nKod bildirimde ve kilit ekranında "
                + "yazmaz, kaydedilmez, hiçbir yere gönderilmez.", 15, R.color.soluk, false));
    }

    @Override protected void onResume() { super.onResume(); yenile(); }

    private void yenile() {
        boolean acik = SmsKodu.acik(this);
        anahtar.setChecked(acik);
        anahtar.setEnabled(true);
        boolean bildirim = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        durum.setText(!acik ? "Kapalı. SMS'ler okunmuyor." : !bildirim ? "Açık, ama bildirim izni yok: para işlemi kodlarını göremezsin." : "Açık");
        if (acik) Yetki.calistir("cmd appops get vince.merkez READ_OTP_SMS", c -> {
            if (isDestroyed() || !SmsKodu.acik(this)) return;
            if (c == null) durum.append("\nShizuku çalışmıyor: kod panodan kendiliğinden silinmez.");
            else if (!otpIzni(c)) durum.append("\nAndroid, bazı uygulamaların kodlarını bu uygulamadan saklayabilir. Kapatıp yeniden aç.");
        });
    }

    private static boolean otpIzni(String c) { return c != null && c.contains("READ_OTP_SMS: allow"); }

    private void degistir(boolean ac) {
        if (!ac) {
            SmsKodu.ac(this, false);
            Yetki.calistir("cmd appops set --uid vince.merkez READ_OTP_SMS default", c -> { });
            yenile();
        } else if (SmsKodu.izinli(this)) baslat();
        else requestPermissions(new String[]{Manifest.permission.RECEIVE_SMS, Manifest.permission.POST_NOTIFICATIONS}, 1);
    }

    @Override public void onRequestPermissionsResult(int kod, String[] izin, int[] sonuc) {
        if (SmsKodu.izinli(this)) { baslat(); return; }
        yenile();
        // Boş sonuç, pencerenin yanıtlanmadan kapandığını gösterir.
        if (sonuc.length == 0 || shouldShowRequestPermissionRationale(Manifest.permission.RECEIVE_SMS)) return;
        bildir("SMS iznini uygulama bilgisinden açman gerekiyor");
        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null)));
    }

    /** Android 16 QPR2, SMS Retriever biçimli kodları güvenilmeyen uygulamalardan saklar; READ_OTP_SMS bunun kullanıcı iznidir. */
    private void baslat() {
        anahtar.setEnabled(false);
        Yetki.calistir("cmd appops set --uid vince.merkez READ_OTP_SMS allow; cmd appops get vince.merkez READ_OTP_SMS", c -> {
            if (c == null) bildir("Önce Shizuku'yu başlat: kodun panodan silinmesi için gerekli");
            else SmsKodu.ac(this, true);
            if (!isDestroyed()) yenile();
        });
    }
}
