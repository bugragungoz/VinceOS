package vince.merkez;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.PersistableBundle;
import android.os.SystemClock;
import android.provider.Telephony;
import android.telephony.SmsMessage;

import java.security.SecureRandom;

/**
 * SMS ile gelen tek kullanımlık kodu kopyalar. Manifest'te kapalı gelir ve BROADCAST_SMS ister: yalnız telefon
 * süreci çağırabilir. Kod günlüğe, dosyaya ve bildirime yazılmaz; yalnız bellekte ve panoda durur.
 */
public class SmsKodu extends BroadcastReceiver {
    static final int PANO_SURESI = 60;
    static final int BILDIRIM = 41;
    private static final int BEKLEME = 180_000;
    private static final String KANAL = "sms-kodu";

    /** Dokunulmayı bekleyen son kod. */
    private static String bekleyenKod, bekleyenKimden;
    private static long bekleyenAn;

    @Override public void onReceive(Context c, Intent i) {
        if (!Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(i.getAction())) return;
        SmsMessage[] parca = Telephony.Sms.Intents.getMessagesFromIntent(i);
        if (parca == null || parca.length == 0 || parca[0] == null) return;
        StringBuilder metin = new StringBuilder();
        for (SmsMessage p : parca) if (p != null && p.getDisplayMessageBody() != null) metin.append(p.getDisplayMessageBody());
        isle(c, parca[0].getDisplayOriginatingAddress(), metin.toString(), goAsync());
    }

    /** bitis: yayın alıcısından gelindiyse süreç, pano izleyicisi kurulana dek ayakta kalsın diye tutulur. */
    static void isle(Context c, String gonderen, String metin, PendingResult bitis) {
        KodBul k = KodBul.bul(metin);
        if (k == null) { if (bitis != null) bitis.finish(); return; }
        String kimden = temiz(gonderen);
        // Kurumlar SMS'i ad başlığıyla yollar; kişisel cep numarasından gelen "kod" panoya kendiliğinden girmesin.
        boolean kisi = kimden.replaceAll("[ ()-]", "").matches("(?:\\+?90|0)?5\\d{9}");
        if (k.amac.riskli || kisi) {
            synchronized (SmsKodu.class) {
                bekleyenKod = k.kod; bekleyenKimden = kimden; bekleyenAn = SystemClock.elapsedRealtime();
            }
            String ne = k.amac.ad + (k.tutar == null ? "" : " · mesajdaki tutar " + temiz(k.tutar));
            bildir(c, "Kod geldi: " + kimden, ne, ne + (kisi ? "\nBu mesaj bir cep numarasından geldi, kurumdan değil." : "")
                    + "\nBu işlemi sen başlatmadıysan kodu kullanma. Kodu senden isteyen kişi dolandırıcıdır.",
                    "Kodu kopyala", KodDugmesi.KOPYALA, BEKLEME);
            if (bitis != null) bitis.finish();
        } else kopyala(c, k.kod, kimden, k.amac.ad, bitis);
    }

    /** Bildirimdeki düğmeden gelir; süreç yeniden başladıysa ya da süre dolduysa false. */
    static boolean bekleyeniKopyala(Context c, PendingResult bitis) {
        String kod, kimden;
        synchronized (SmsKodu.class) {
            kod = bekleyenKod; kimden = bekleyenKimden;
            bekleyenKod = null;
            if (kod == null || SystemClock.elapsedRealtime() - bekleyenAn > BEKLEME) return false;
        }
        kopyala(c, kod, kimden, null, bitis);
        return true;
    }

    private static void kopyala(Context c, String kod, String kimden, String amac, PendingResult bitis) {
        String etiket = "kod-" + Long.toHexString(new SecureRandom().nextLong());
        ClipDescription d = new ClipDescription(etiket, new String[]{ClipDescription.MIMETYPE_TEXT_PLAIN});
        PersistableBundle gizli = new PersistableBundle();
        gizli.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true);
        d.setExtras(gizli);
        c.getSystemService(ClipboardManager.class).setPrimaryClip(new ClipData(d, new ClipData.Item(kod)));
        String bas = "Kod kopyalandı: " + kimden, ne = amac == null ? "" : amac + " · ";
        String uyari = "\nKodu senden isteyen kişi dolandırıcıdır.";
        bildir(c, bas, ne + "1 dakika sonra panodan silinir", ne + "1 dakika sonra panodan silinir." + uyari,
                null, null, PANO_SURESI * 1000);
        Context u = c.getApplicationContext();
        Thread izle = new Thread(() -> {
            // Shell yoksa panonun hâlâ bizim olup olmadığı bilinemez; başkasının kopyasını silmek yerine düğme koyulur.
            if (!Yetki.panoyuIzle(etiket, PANO_SURESI)) bildir(u, bas, ne + "kullanınca panodan sil",
                    ne + "Shizuku çalışmadığı için kod kendiliğinden silinmeyecek." + uyari, "Panodan sil", KodDugmesi.SIL, 0);
        });
        izle.start();
        if (bitis != null) new Thread(() -> {
            // Sıradaki SMS uygulamaları bekletilmesin.
            try { izle.join(6000); } catch (InterruptedException ignored) { }
            bitis.finish();
        }).start();
    }

    private static void bildir(Context c, String bas, String kisa, String uzun, String dugme, String eylem, long sure) {
        NotificationManager y = c.getSystemService(NotificationManager.class);
        NotificationChannel k = new NotificationChannel(KANAL, "SMS kodu", NotificationManager.IMPORTANCE_HIGH);
        k.setSound(null, null);
        k.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
        y.createNotificationChannel(k);
        Notification.Builder b = new Notification.Builder(c, KANAL).setSmallIcon(R.drawable.kod).setContentTitle(bas)
                .setContentText(kisa).setStyle(new Notification.BigTextStyle().bigText(uzun)).setAutoCancel(true)
                .setLocalOnly(true).setCategory(Notification.CATEGORY_STATUS).setVisibility(Notification.VISIBILITY_PRIVATE)
                .setPublicVersion(new Notification.Builder(c, KANAL).setSmallIcon(R.drawable.kod).setContentTitle("SMS kodu geldi").build());
        if (sure > 0) b.setTimeoutAfter(sure);
        if (dugme != null) b.addAction(new Notification.Action.Builder(null, dugme, PendingIntent.getBroadcast(c, 0,
                new Intent(c, KodDugmesi.class).setAction(eylem), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT))
                .setAuthenticationRequired(true).build());
        y.notify(BILDIRIM, b.build());
    }

    /** Gönderen adı mesajı atanın elindedir: yön değiştiren ve görünmeyen karakterler atılır, boyu sınırlanır. */
    private static String temiz(String s) {
        String t = s == null ? "" : s.replaceAll("[^\\p{L}\\p{N}\\p{Sc} .,+()&_-]", "").trim();
        return t.isEmpty() ? "bilinmeyen" : t.length() > 24 ? t.substring(0, 24) : t;
    }

    static boolean izinli(Context c) {
        return c.checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED;
    }

    static boolean acik(Context c) {
        return izinli(c) && c.getPackageManager().getComponentEnabledSetting(new ComponentName(c, SmsKodu.class))
                == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
    }

    static void ac(Context c, boolean ac) {
        c.getPackageManager().setComponentEnabledSetting(new ComponentName(c, SmsKodu.class),
                ac ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DEFAULT,
                PackageManager.DONT_KILL_APP);
        if (ac) return;
        synchronized (SmsKodu.class) { bekleyenKod = null; }
        c.getSystemService(NotificationManager.class).cancel(BILDIRIM);
    }
}
