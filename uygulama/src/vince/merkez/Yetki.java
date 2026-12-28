package vince.merkez;

import android.content.ComponentName;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import rikka.shizuku.Shizuku;

/** Komutları varsa root, yoksa Shizuku yetkisiyle çalıştırır. */
final class Yetki {
    static final int YOK = 0, SHIZUKU = 1, ROOT = 2;

    private static final ExecutorService IS = Executors.newSingleThreadExecutor();
    private static final Handler ANA = new Handler(Looper.getMainLooper());
    private static volatile Boolean root;
    private static volatile IKomut servis;
    private static volatile CountDownLatch bekleyen;

    private static final ServiceConnection BAG = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName ad, IBinder b) {
            servis = IKomut.Stub.asInterface(b);
            CountDownLatch k = bekleyen;
            if (k != null) k.countDown();
        }
        @Override public void onServiceDisconnected(ComponentName ad) { servis = null; }
    };

    private Yetki() {}

    static boolean shizukuCalisiyor() {
        try { return Shizuku.pingBinder() && !Shizuku.isPreV11(); } catch (RuntimeException e) { return false; }
    }

    static boolean shizukuIzinli() {
        try {
            return shizukuCalisiyor() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (RuntimeException e) { return false; }
    }

    /** Root'u yalnız su dosyası varsa sorar; root'suz telefonda boşuna süreç başlatmaz. */
    private static boolean rootVar() {
        Boolean r = root;
        if (r == null) {
            boolean dosya = false;
            String yol = System.getenv("PATH");
            for (String d : ((yol == null ? "" : yol) + ":/system/bin:/system/xbin:/product/bin").split(":"))
                dosya |= !d.isEmpty() && new java.io.File(d, "su").exists();
            r = dosya && surec("su", "-c", "id -u").trim().equals("0");
            root = r;
        }
        return r;
    }

    /** Arka planda çağrılır. */
    static int durum() { return rootVar() ? ROOT : shizukuIzinli() ? SHIZUKU : YOK; }

    static void rootuYenidenSor() { root = null; }

    /** Komut çıktısını ana iş parçacığında verir; yetki yoksa null verir. */
    static void calistir(String komut, Consumer<String> sonuc) {
        arkada(() -> hemen(komut), sonuc);
    }

    static <T> void arkada(java.util.function.Supplier<T> is, Consumer<T> sonuc) {
        IS.execute(() -> {
            T c = is.get();
            ANA.post(() -> sonuc.accept(c));
        });
    }

    static String hemen(String komut) {
        int d = durum();
        if (d == ROOT) return surec("su", "-c", komut);
        if (d == YOK) return null;
        try {
            IKomut s = baglan();
            return s == null ? null : s.calistir(komut);
        } catch (Exception e) {
            servis = null;
            return null;
        }
    }

    /** Shizuku'nun başlattığı komut sürecine bağlanır; olmazsa null. */
    private static synchronized IKomut baglan() throws InterruptedException {
        IKomut s = servis;
        if (s != null && s.asBinder().pingBinder()) return s;
        bekleyen = new CountDownLatch(1);
        ANA.post(() -> {
            try { Shizuku.bindUserService(servisTanimi(), BAG); } catch (RuntimeException ignored) { }
        });
        return bekleyen.await(15, TimeUnit.SECONDS) ? servis : null;
    }

    /** Bkz. KomutServisi.panoyuIzle. Arka planda çağrılır; shell yoksa false. */
    static boolean panoyuIzle(String etiket, int saniye) {
        try {
            // SMS uygulamayı yeni uyandırdıysa Shizuku bağlantısı bir an sonra gelir.
            for (int i = 0; i < 20 && !shizukuIzinli(); i++) Thread.sleep(200);
            IKomut s = shizukuIzinli() ? baglan() : null;
            return s != null && s.panoyuIzle(etiket, saniye);
        } catch (Exception e) { return false; }
    }

    private static Shizuku.UserServiceArgs servisTanimi() {
        return new Shizuku.UserServiceArgs(new ComponentName("vince.merkez", KomutServisi.class.getName()))
                .daemon(false).processNameSuffix("komut").version(2);
    }

    static String surec(String... komut) {
        try {
            Process p = new ProcessBuilder(komut).redirectErrorStream(true).start();
            p.getOutputStream().close();
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            try (InputStream g = p.getInputStream()) {
                byte[] t = new byte[8192];
                for (int n; (n = g.read(t)) > 0; ) o.write(t, 0, n);
            }
            p.waitFor();
            return o.toString("UTF-8");
        } catch (Exception e) {
            return "HATA: " + e.getMessage();
        }
    }
}
