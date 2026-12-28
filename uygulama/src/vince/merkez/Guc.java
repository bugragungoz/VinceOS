package vince.merkez;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.function.Consumer;

/** Sınırlar vendor/init.vince.guc.rc ile aynıdır (kHz). */
enum Guc {
    TASARRUF("tasarruf", "Tasarruf", 652800, 1401600),
    DENGELI("dengeli", "Dengeli", 652800, 2016000),
    PERFORMANS("performans", "Performans", 1401600, 2016000);

    private static final String SINIR = "/sys/devices/system/cpu/cpufreq/policy0/scaling_";
    static final String OKU = "cat " + SINIR + "min_freq " + SINIR + "max_freq " + SINIR + "cur_freq";

    final String kod, ad;
    final int dusuk, yuksek;

    Guc(String kod, String ad, int dusuk, int yuksek) {
        this.kod = kod; this.ad = ad; this.dusuk = dusuk; this.yuksek = yuksek;
    }

    static Guc coz(String cikti) {
        int[] s = sayilar(cikti);
        if (s != null) for (Guc g : values()) if (g.dusuk == s[0] && g.yuksek == s[1]) return g;
        return null;
    }

    /** {en düşük, en yüksek, o anki} ya da null. */
    static int[] sayilar(String cikti) {
        if (cikti == null) return null;
        String[] p = cikti.trim().split("\\s+");
        if (p.length != 3) return null;
        try {
            return new int[]{Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2])};
        } catch (NumberFormatException e) { return null; }
    }

    /** Uygular, sonra telefondan okuyup doğrular. Başarısızsa false. */
    void uygula(Context c, Consumer<Boolean> sonuc) {
        Context u = c.getApplicationContext();
        Yetki.calistir("setprop debug.vince.guc " + kod + "; sleep 1; " + OKU, cikti -> {
            boolean oldu = coz(cikti) == this;
            if (oldu) ayar(u).edit().putString("guc", kod).apply();
            GucDugmesi.yenile(u);
            sonuc.accept(oldu);
        });
    }

    static Guc kayitli(Context c) {
        String k = ayar(c).getString("guc", DENGELI.kod);
        for (Guc g : values()) if (g.kod.equals(k)) return g;
        return DENGELI;
    }

    /** Yeniden başlatma modu dengeliye döndürür; yetki gelince kullanıcının seçimi geri konur. */
    static void geriKoy(Context c) {
        Guc g = kayitli(c);
        if (g == DENGELI) return;
        // Bilgisayardan başka bir mod seçildiyse ona dokunma.
        Yetki.calistir(OKU, s -> { if (coz(s) == DENGELI) g.uygula(c, x -> { }); });
    }

    private static SharedPreferences ayar(Context c) { return c.getSharedPreferences("ayar", Context.MODE_PRIVATE); }
}
