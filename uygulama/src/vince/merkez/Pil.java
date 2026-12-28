package vince.merkez;

import android.Manifest;
import android.app.admin.DevicePolicyManager;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.provider.Settings;
import android.provider.Telephony;
import android.telecom.TelecomManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.FutureTask;
import java.util.function.Consumer;

/** Uygulama başına pil koruması: kayıt, uygulama, kullanım ya da yeniden başlatma sonrası onarma. */
final class Pil {
    static final class Uyg {
        String paket, ad;
        int uid;
        boolean alarm, dinleyen, durdurulmus;
        PilKural.Durum durum;
        PilKural.Kayit kayit;
        double arkaplan;
    }

    private static final int IS = 71;

    private Pil() {}

    private static SharedPreferences ayar(Context c) { return c.getSharedPreferences("pil", Context.MODE_PRIVATE); }

    /** Kaldırılmış ya da yeniden kurulmuş (uid değişmiş) uygulamanın kaydı geçersizdir. */
    static Map<String, PilKural.Kayit> kayitlar(Context c) {
        Map<String, PilKural.Kayit> m = new TreeMap<>();
        for (Map.Entry<String, ?> e : ayar(c).getAll().entrySet()) {
            if (!PilKural.gecerli(e.getKey())) continue;
            PilKural.Kayit k = PilKural.Kayit.coz(String.valueOf(e.getValue()));
            int uid = -1;
            try { uid = c.getPackageManager().getApplicationInfo(e.getKey(), 0).uid; } catch (PackageManager.NameNotFoundException ignored) { }
            if (k == null || k.uid != uid) ayar(c).edit().remove(e.getKey()).apply();
            else m.put(e.getKey(), k);
        }
        return m;
    }

    /** Seçilebilir uygulamalar; telefon okunamazsa null. */
    static void listele(Context c, Consumer<List<Uyg>> sonuc) {
        Context u = c.getApplicationContext();
        // Adlar APK'lardan okunur ve yavaştır; komut sürerken öbür iş parçacığında hazırlanır.
        FutureTask<List<Uyg>> adlar = new FutureTask<>(() -> uygulamalar(u));
        new Thread(adlar).start();
        Yetki.arkada(() -> {
            PilKural.Tablo t = PilKural.coz(Yetki.hemen(PilKural.oku()));
            if (t == null) return null;
            try {
                List<Uyg> l = adlar.get();
                Set<String> kritik = kritik(u, t);
                Map<String, PilKural.Kayit> k = kayitlar(u);
                // Koruma altındayken klavye vb. yapılan uygulama listede kalır; yoksa Normal'e döndürülemezdi.
                l.removeIf(x -> kritik.contains(x.paket) && !k.containsKey(x.paket));
                for (Uyg x : l) {
                    x.durum = t.durum(x.paket);
                    x.kayit = k.get(x.paket);
                    x.dinleyen = t.dinleyen.contains(x.paket);
                }
                return l;
            } catch (Exception e) { return null; }
        }, sonuc);
    }

    private static List<Uyg> uygulamalar(Context c) {
        PackageManager y = c.getPackageManager();
        List<Uyg> l = new ArrayList<>();
        for (PackageInfo p : y.getInstalledPackages(PackageManager.GET_PERMISSIONS)) {
            ApplicationInfo a = p.applicationInfo;
            if (a == null || !a.enabled || (a.flags & ApplicationInfo.FLAG_SYSTEM) != 0 || !PilKural.gecerli(p.packageName)) continue;
            Uyg x = new Uyg();
            x.paket = p.packageName;
            x.ad = a.loadLabel(y).toString();
            x.uid = a.uid;
            x.durdurulmus = (a.flags & ApplicationInfo.FLAG_STOPPED) != 0;
            List<String> izin = p.requestedPermissions == null ? List.of() : Arrays.asList(p.requestedPermissions);
            x.alarm = izin.contains(Manifest.permission.USE_EXACT_ALARM) || izin.contains(Manifest.permission.SCHEDULE_EXACT_ALARM);
            l.add(x);
        }
        l.sort((a, b) -> a.ad.compareToIgnoreCase(b.ad));
        return l;
    }

    /** Kısıtlanırsa telefonu ya da Vince'i bozacak paketler. Sistem uygulamaları zaten listede yoktur. */
    private static Set<String> kritik(Context c, PilKural.Tablo t) {
        Set<String> k = new HashSet<>(t.gorevli);
        k.addAll(t.sistemMuaf);
        k.add(c.getPackageName());
        k.add("moe.shizuku.privileged.api");
        PackageManager y = c.getPackageManager();
        for (ResolveInfo r : y.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0))
            k.add(r.activityInfo.packageName);
        k.add(c.getSystemService(TelecomManager.class).getDefaultDialerPackage());
        k.add(Telephony.Sms.getDefaultSmsPackage(c));
        List<ComponentName> yonetici = c.getSystemService(DevicePolicyManager.class).getActiveAdmins();
        if (yonetici != null) for (ComponentName a : yonetici) k.add(a.getPackageName());
        return k;
    }

    /** Uygular, telefondan yeniden okur. Sonuç PilKural.YOK / KISMEN / TAM. */
    static void uygula(Context c, Uyg x, int seviye, Consumer<Integer> sonuc) {
        Context u = c.getApplicationContext();
        PilKural.Kayit eski = x.kayit;
        PilKural.Kayit yeni = eski != null ? eski.seviyeyle(seviye) : new PilKural.Kayit(seviye, x.uid, x.durum, x.durdurulmus);
        // İlk durum, telefona dokunmadan önce diske yazılır; yarıda kesilse de geri dönülebilir.
        if (!ayar(u).edit().putString(x.paket, yeni.yaz()).commit()) { sonuc.accept(PilKural.YOK); return; }
        Yetki.calistir(PilKural.yaz(x.paket, yeni) + PilKural.oku(), cikti -> {
            if (cikti == null) { // Yetki yok, telefona hiç dokunulmadı: kayıt da eski haline döner.
                if (eski == null) ayar(u).edit().remove(x.paket).apply();
                else ayar(u).edit().putString(x.paket, eski.yaz()).apply();
                sonuc.accept(PilKural.YOK);
                return;
            }
            PilKural.Tablo t = PilKural.coz(cikti);
            if (t != null) x.durum = t.durum(x.paket);
            int s = t == null ? PilKural.YOK : PilKural.uygun(yeni, x.durum);
            x.kayit = yeni;
            // Normal tam dönmediyse kayıt kalır; ilk durum kaybolmaz ve onarma yeniden dener.
            if (seviye == PilKural.NORMAL && s != PilKural.YOK) {
                ayar(u).edit().remove(x.paket).apply();
                x.kayit = null;
            }
            zamanla(u);
            sonuc.accept(s);
        });
    }

    /** Kullanım kovayı yükseltir; yalnız sapan uygulamalar yeniden ayarlanır. durdur: arkada kalan aşırı korumalılar da kapatılır. */
    static void onar(Context c, boolean durdur, Runnable bitti) {
        Context u = c.getApplicationContext();
        Map<String, PilKural.Kayit> k = kayitlar(u);
        if (k.isEmpty()) { zamanla(u); bitti.run(); return; }
        Yetki.calistir(PilKural.oku(), cikti -> {
            PilKural.Tablo t = PilKural.coz(cikti);
            StringBuilder s = new StringBuilder();
            if (t != null) for (Map.Entry<String, PilKural.Kayit> e : k.entrySet()) {
                PilKural.Kayit x = e.getValue();
                int uygun = PilKural.uygun(x, t.durum(e.getKey()));
                if (x.seviye == PilKural.NORMAL && uygun != PilKural.YOK) ayar(u).edit().remove(e.getKey()).apply();
                else if (uygun != PilKural.TAM) s.append(PilKural.yaz(e.getKey(), x));
                else if (durdur && x.seviye == PilKural.ASIRI) s.append(PilKural.durdur(e.getKey(), x.uid));
            }
            if (s.length() == 0) bitti.run(); else Yetki.calistir(s.toString(), b -> bitti.run());
        });
    }

    /** Her açılışta bir kez, Shizuku hazır olunca. */
    static void geriKoy(Context c) {
        int acilis = Settings.Global.getInt(c.getContentResolver(), Settings.Global.BOOT_COUNT, 0);
        SharedPreferences a = c.getSharedPreferences("ayar", Context.MODE_PRIVATE);
        if (a.getInt("pil_acilis", -1) == acilis) return;
        onar(c, false, () -> a.edit().putInt("pil_acilis", acilis).apply());
    }

    /** Korunan uygulama varken telefon boşta kaldıkça onarma işi; yoksa iş kaldırılır. */
    static void zamanla(Context c) {
        JobScheduler z = c.getSystemService(JobScheduler.class);
        if (ayar(c).getAll().isEmpty()) { z.cancel(IS); return; }
        if (z.getPendingJob(IS) != null) return;
        z.schedule(new JobInfo.Builder(IS, new ComponentName(c, PilIsi.class)).setPeriodic(2 * 60 * 60 * 1000L)
                .setRequiresDeviceIdle(true).setPersisted(true).build());
    }
}
