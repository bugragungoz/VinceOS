package vince.merkez;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import java.util.HashSet;
import java.util.Set;

import rikka.shizuku.Shizuku;

/** Bekçinin ayarlarını saklar; en az biri açıksa bekçiyi başlatır, hiçbiri açık değilse durdurur. */
final class BekciBag {
    static final long[] SURELER = {0, 60_000, 300_000};
    static final String[] SURE_ADLARI = {"Ekran kapanınca", "Çıktıktan 1 dakika sonra", "Çıktıktan 5 dakika sonra"};

    private static final Handler ANA = new Handler(Looper.getMainLooper());
    private static volatile IBekci bekci;
    private static Context c;
    private static int deneme;

    private static final ServiceConnection BAG = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName ad, IBinder b) {
            bekci = IBekci.Stub.asInterface(b);
            guncelle(c);
        }
        @Override public void onServiceDisconnected(ComponentName ad) {
            bekci = null;
            // Shizuku kapandıysa geri geldiğinde Uygulama yeniden başlatır; yalnız bekçi öldüyse burada denenir.
            if (deneme++ < 3) ANA.postDelayed(() -> guncelle(c), 5000);
        }
    };

    private BekciBag() {}

    private static SharedPreferences ayar(Context c) { return c.getSharedPreferences("bekci", Context.MODE_PRIVATE); }
    static boolean ucParmak(Context c) { return ayar(c).getBoolean("uc_parmak", false); }
    static boolean kilit(Context c) { return ayar(c).getBoolean("kilit", false); }
    static Set<String> paketler(Context c) { return new HashSet<>(ayar(c).getStringSet("paketler", new HashSet<>())); }
    static long sure(Context c) { return ayar(c).getLong("sure", 0); }

    static void ucParmak(Context c, boolean ac) { yaz(c, ayar(c).edit().putBoolean("uc_parmak", ac)); }
    static void kilit(Context c, boolean ac) { yaz(c, ayar(c).edit().putBoolean("kilit", ac)); }
    static void paketler(Context c, Set<String> p) { yaz(c, ayar(c).edit().putStringSet("paketler", new HashSet<>(p))); }
    static void sure(Context c, long s) { yaz(c, ayar(c).edit().putLong("sure", s)); }

    private static void yaz(Context c, SharedPreferences.Editor e) { e.apply(); deneme = 0; guncelle(c); }

    /** Ana iş parçacığında çağrılır; Shizuku yoksa bir şey yapmaz. */
    static void guncelle(Context baglam) {
        c = baglam.getApplicationContext();
        if (!Yetki.shizukuIzinli()) return;
        boolean u = ucParmak(c), k = kilit(c);
        try {
            if (!u && !k) {
                bekci = null;
                Shizuku.unbindUserService(tanim(), BAG, true);
                return;
            }
            IBekci b = bekci;
            if (b != null && b.asBinder().pingBinder()) b.ayarla(u, k, paketler(c).toArray(new String[0]), sure(c));
            else Shizuku.bindUserService(tanim(), BAG);
        } catch (Exception e) {
            android.util.Log.w("Vince", "bekçi", e);
        }
    }

    /** Arka planda çağrılır. Çalışan özelliklerin hatası; sorun yoksa null. */
    static String sorun(Context c) {
        if (!ucParmak(c) && !kilit(c)) return null;
        if (!Yetki.shizukuIzinli()) return "Çalışmıyor: Shizuku başlatılmamış ya da izin verilmemiş";
        IBekci b = bekci;
        if (b == null) return "Bekçi başlatılıyor";
        try {
            String[] h = b.durum();
            return h[0] == null ? h[1] : h[1] == null ? h[0] : h[0] + "\n" + h[1];
        } catch (Exception e) { return "Bekçi yanıt vermiyor"; }
    }

    /** Bekci ya da IBekci değişince sürüm artırılır; Shizuku eski süreci kapatıp yenisini başlatır. */
    private static Shizuku.UserServiceArgs tanim() {
        return new Shizuku.UserServiceArgs(new ComponentName("vince.merkez", Bekci.class.getName()))
                .daemon(true).processNameSuffix("bekci").version(1);
    }
}
