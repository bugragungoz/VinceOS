package vince.merkez;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

import java.util.Locale;

/** Yalnız fiş takılıyken yaşar: sessiz bildirimde akım, güç, ısı ve kalan süre; seçilen sınırlarda birer uyarı. */
public class SarjServisi extends Service {
    private static final String BILGI = "sarj_bilgi", UYARI = "sarj_uyari";
    private static final long ARA = 10_000;
    static volatile boolean calisiyor;

    private final Handler saat = new Handler(Looper.getMainLooper());
    private final Runnable tik = this::goster, kapat = this::bitir;
    private SharedPreferences ayar;
    private SarjOlcu olcu;
    private SarjOlcu.Uyari uyari;
    private Intent pil;
    private long son;

    private final BroadcastReceiver alici = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            String a = String.valueOf(i.getAction());
            if (a.equals(Intent.ACTION_POWER_DISCONNECTED)) cekildi();
            else if (a.equals(Intent.ACTION_BATTERY_CHANGED)) pilDegisti(i);
            else if (a.equals(Intent.ACTION_SCREEN_ON)) goster();
            else saat.removeCallbacks(tik);
        }
    };

    static boolean fisTakili(Context c) {
        Intent i = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        return i != null && i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        ayar = getSharedPreferences("sarj", MODE_PRIVATE);
        olcu = new SarjOlcu(ayar.getString("olcu", ""));
        uyari = new SarjOlcu.Uyari(ayar.getString("uyarildi", ""));
        NotificationManager n = getSystemService(NotificationManager.class);
        NotificationChannel k = new NotificationChannel(BILGI, "Şarj bilgisi", NotificationManager.IMPORTANCE_LOW);
        k.setShowBadge(false);
        n.createNotificationChannel(k);
        n.createNotificationChannel(new NotificationChannel(UYARI, "Şarj uyarıları", NotificationManager.IMPORTANCE_HIGH));
    }

    @Override public int onStartCommand(Intent i, int bayrak, int no) {
        Notification b = bildirim("Şarj oluyor", "Ölçülüyor…");
        try {
            if (Build.VERSION.SDK_INT >= 34) startForeground(1, b, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            else startForeground(1, b);
        } catch (RuntimeException e) { stopSelf(); return START_NOT_STICKY; }
        if (!calisiyor) {
            calisiyor = true;
            IntentFilter f = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            f.addAction(Intent.ACTION_POWER_DISCONNECTED);
            f.addAction(Intent.ACTION_SCREEN_ON);
            f.addAction(Intent.ACTION_SCREEN_OFF);
            registerReceiver(alici, f);
        }
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        saat.removeCallbacksAndMessages(null);
        if (calisiyor) unregisterReceiver(alici);
        calisiyor = false;
        super.onDestroy();
    }

    /** Kısa temassızlıkta kapanmaz. Android'in "şarj bitti" kararı da bu arada yerleşir; yoksa yeni iş boşuna hemen çalışırdı. */
    private void cekildi() {
        saat.removeCallbacks(kapat);
        saat.postDelayed(kapat, 3000);
    }

    private void bitir() {
        if (fisTakili(this)) return;
        ayar.edit().remove("uyarildi").putString("olcu", olcu.kayit()).apply();
        getSystemService(NotificationManager.class).cancel(2);
        getSystemService(NotificationManager.class).cancel(3);
        stopSelf();
        SarjIsi.kur(this); // Yeni iş hemen hazır olur; fiş 15 dakika dolmadan yeniden takılırsa beklenmez.
    }

    private void pilDegisti(Intent i) {
        if (i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) == 0) { cekildi(); return; }
        pil = i;
        int seviye = yuzde(i), isi = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
        int hedef = ayar.getInt("hedef", 80), sinir = ayar.getInt("isi", 45);
        String once = uyari.kayit();
        if (uyari.seviye(seviye, hedef)) uyar(2, "Pil %" + seviye, "Seçtiğin %" + hedef + " seviyesine ulaştı. Fişi çekebilirsin.");
        if (uyari.isi(isi, sinir * 10)) uyar(3, "Pil ısındı: " + derece(isi), "Fişi çek ya da telefonu serin bir yere koy.");
        if (!once.equals(uyari.kayit())) ayar.edit().putString("uyarildi", uyari.kayit()).apply();
        long gecen = android.os.SystemClock.elapsedRealtime() - son;
        if (son == 0 || gecen >= ARA) goster();
    }

    /** Ekran açıkken 10 saniyede bir; kapalıyken hiç. */
    private void goster() {
        saat.removeCallbacks(tik);
        if (pil == null || !calisiyor || !getSystemService(PowerManager.class).isInteractive() && son != 0) return;
        long simdi = android.os.SystemClock.elapsedRealtime(), kalan = son == 0 ? 0 : son + ARA - simdi;
        if (kalan > 0) { saat.postDelayed(tik, kalan); return; }
        son = simdi;
        saat.postDelayed(tik, ARA);

        BatteryManager b = getSystemService(BatteryManager.class);
        int seviye = yuzde(pil), hal = pil.getIntExtra(BatteryManager.EXTRA_STATUS, 0);
        boolean sarjda = hal == BatteryManager.BATTERY_STATUS_CHARGING;
        long ham = b.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
        String once = olcu.kayit();
        olcu.ekle(ham, sarjda, seviye);
        if (!once.equals(olcu.kayit())) ayar.edit().putString("olcu", olcu.kayit()).apply();
        Integer akim = olcu.akim(ham);
        int mv = SarjOlcu.milivolt(pil.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0));

        Locale tr = new Locale("tr");
        StringBuilder s = new StringBuilder();
        boolean dolu = hal == BatteryManager.BATTERY_STATUS_FULL || seviye >= 100;
        if (akim == null) s.append(dolu ? "Akım çekmiyor" : "Akım ölçülüyor");
        else {
            s.append(akim).append(" mA");
            if (mv > 0) s.append(String.format(tr, ", %.1f W", akim * (long) mv / 1e6));
        }
        s.append(", ").append(derece(pil.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)));
        String baslik = "Pil %" + seviye;
        if (dolu) baslik += ", doldu";
        else if (!sarjda) baslik += ", şarj durdu";
        else if (akim != null && olcu.yonBelli() && akim < 0) baslik += ", adaptör yetmiyor";
        else {
            int dk = SarjOlcu.kalanDakika(b.computeChargeTimeRemaining(), b.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER), seviye, akim);
            if (dk > 0) baslik += dk >= 60 ? String.format(tr, ", dolmasına yaklaşık %d sa %d dk", dk / 60, dk % 60) : ", dolmasına yaklaşık " + dk + " dk";
        }
        getSystemService(NotificationManager.class).notify(1, bildirim(baslik, s.toString()));
    }

    private static int yuzde(Intent i) {
        return i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / Math.max(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
    }

    private static String derece(int onda) { return String.format(new Locale("tr"), "%.1f °C", onda / 10f); }

    private Notification bildirim(String baslik, String metin) {
        return kur(BILGI, baslik, metin).setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false)
                .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE).build();
    }

    private void uyar(int no, String baslik, String metin) {
        getSystemService(NotificationManager.class).notify(no, kur(UYARI, baslik, metin).setAutoCancel(true).build());
    }

    private Notification.Builder kur(String kanal, String baslik, String metin) {
        return new Notification.Builder(this, kanal).setSmallIcon(R.drawable.hiz).setContentTitle(baslik).setContentText(metin)
                .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, AnaEkran.class), PendingIntent.FLAG_IMMUTABLE));
    }
}
