package vince.merkez;

import java.util.Map;

public class PilDeneme {
    static int n, h;
    static void d(String ad, Object beklenen, Object cikan) {
        n++;
        if (!String.valueOf(beklenen).equals(String.valueOf(cikan))) { h++; System.out.println("HATA " + ad + ": beklenen " + beklenen + ", çıkan " + cikan); }
    }
    static SarjOlcu besle(String k, int kez, boolean sarj, int sev, long... ham) {
        SarjOlcu o = new SarjOlcu(k);
        for (int i = 0; i < kez; i++) for (long x : ham) o.ekle(x, sarj, sev);
        return o;
    }

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { // Kabuk sınaması için komut üretir.
            PilKural.Kayit k = PilKural.Kayit.coz(a[2]).seviyeyle(Integer.parseInt(a[1]));
            System.out.print(a[0].equals("oku") ? PilKural.oku() : PilKural.yaz("com.a.b", k) + PilKural.oku());
            return;
        }
        for (String p : new String[]{"com.a", "com.a_b.C9"}) d(p, true, PilKural.gecerli(p));
        for (String p : new String[]{"", null, "a", "com.a;reboot", "com.a b", "com..a", "com.a\nx", "com.a\n", "-r.a", "com.$(id)", "com.9a"}) d("geçersiz " + p, false, PilKural.gecerli(p));
        try { PilKural.yaz("a;b", new PilKural.Kayit(1, 1, new PilKural.Durum(10, false, false), false)); d("ret", 1, 0); } catch (IllegalArgumentException e) { d("ret", 1, 1); }

        String ham = "@kova\ncom.a.b: 40\ncom.c.d: 45\ncom.e.f: 5\n@kisitli\ncom.c.d\n@muaf\nsystem-excidle,com.gms.x,10100\nsystem,com.sys.x,10101\nuser,com.e.f,10102\n"
                + "@gorevli\nNo operations.\ncom.kb.x/.Ime\ncom.er.x/com.er.x.S:com.er.y/.T\nnull\n@dinleyen\ncom.w.x/.L\n@son\n";
        PilKural.Tablo t = PilKural.coz(ham);
        d("kova", 40, t.durum("com.a.b").kova);
        d("kısıtlı", true, t.durum("com.c.d").kisitli);
        d("muaf", true, t.durum("com.e.f").muaf);
        d("sistem muaf", 2, t.sistemMuaf.size());
        d("görevli", 3, t.gorevli.size());
        d("dinleyen", "[com.w.x]", t.dinleyen);
        d("yarım çıktı", null, PilKural.coz(ham.replace("@son\n", "")));
        d("boş", null, PilKural.coz("HATA: x"));
        d("null", null, PilKural.coz(null));

        PilKural.Durum ilk = new PilKural.Durum(20, false, true);
        PilKural.Kayit k = new PilKural.Kayit(2, 10102, ilk, false), k2 = PilKural.Kayit.coz(k.yaz());
        d("kayıt", k.yaz(), k2.yaz());
        for (String s : new String[]{"", "x", "9|1|1|1|1|1", "1|2|3"}) d("bozuk kayıt", null, PilKural.Kayit.coz(s));
        d("aşırı tam", 2, PilKural.uygun(k, new PilKural.Durum(45, true, false)));
        d("aşırı kullanıldı", 1, PilKural.uygun(k, new PilKural.Durum(10, true, false)));
        d("aşırı izinli", 0, PilKural.uygun(k, new PilKural.Durum(45, false, false)));
        d("koru tam", 2, PilKural.uygun(k.seviyeyle(1), new PilKural.Durum(40, false, false)));
        d("koru fcm kapalı", 0, PilKural.uygun(k.seviyeyle(1), new PilKural.Durum(40, true, false)));
        d("normal tam", 2, PilKural.uygun(k.seviyeyle(0), new PilKural.Durum(5, false, true)));
        d("normal muafiyet eksik", 0, PilKural.uygun(k.seviyeyle(0), new PilKural.Durum(20, false, false)));

        d("banka", true, PilKural.uyari("com.garanti.cepsubesi", "Garanti BBVA", false, false).contains("banka"));
        d("mesaj", true, PilKural.uyari("com.whatsapp", "WhatsApp", true, false).contains("mesajlaşma"));
        d("doğrulama", true, PilKural.uyari("com.google.android.apps.authenticator2", "Authenticator", false, false).contains("doğrulama"));
        d("alarm", true, PilKural.uyari("com.x.y", "Uyandır", true, false).contains("alarm"));
        d("oyun", null, PilKural.uyari("com.king.candy", "Candy", false, false));

        Map<Integer, Double> m = PilKural.kullanim("    UID u0a123: 4.10 fg: 1.20 (3m 2s 1ms) bg: 0.900 (1h 2m) fgs: 0.5 cached: 0.1\n    UID u0a7: 3.0 fg: 3.0 (1s)\n    UID 1000: 9 bg: 9\n");
        d("kullanım", "{10123=1.5}", m);

        // Birim ve işaret
        SarjOlcu q = besle("", 5, true, 40, -1_450_000, -1_380_000);
        d("Qualcomm µA eksi", 1450, q.akim(-1_450_000));
        d("aynı telefonda boşalma", -300, q.akim(300_000));
        d("dolu -152 µA", 0, q.akim(-152));
        d("kayıttan", 1450, new SarjOlcu(q.kayit()).akim(-1_450_000));
        d("Android kuralı", 900, besle("", 5, true, 40, 900_000).akim(900_000));
        d("mA artı", 1500, besle("", 6, true, 40, 1500).akim(1500));
        d("mA eksi", 1500, besle("", 6, true, 40, -1500).akim(-1500));
        d("yalnız -152, dolu", null, besle("", 50, false, 100, -152).akim(-152));
        d("yalnız -152, %95", null, besle("", 50, true, 95, -152).akim(-152));
        SarjOlcu y = besle("", 6, true, 40, -152);
        d("yanlış mA", 152, y.akim(-152));
        for (int i = 0; i < 3; i++) y.ekle(-1_000_000, true, 40);
        d("mA sonradan µA", 1000, y.akim(-1_000_000));
        SarjOlcu z = besle("", 2, true, 40, 500_000);
        d("yön belirsiz", false, z.yonBelli());
        for (int i = 41; i < 46; i++) z.ekle(-500_000, true, i);
        d("seviye artışı yönü düzeltir", 500, z.akim(-500_000));
        d("destek yok", null, q.akim(Long.MIN_VALUE));
        d("bozuk kayıt", 0, new SarjOlcu("x").yonBelli() ? 1 : 0);
        d("mV", 4200, SarjOlcu.milivolt(4200)); d("µV", 4200, SarjOlcu.milivolt(4_200_000)); d("V", 0, SarjOlcu.milivolt(4)); d("yok", 0, SarjOlcu.milivolt(0));
        d("süre sistem", 90, SarjOlcu.kalanDakika(5_400_000, 0, 50, null));
        d("süre hesap", 80, SarjOlcu.kalanDakika(-1, 2_000_000, 50, 1500));
        d("süre yok", -1, SarjOlcu.kalanDakika(-1, 2_000_000, 50, -200));

        SarjOlcu.Uyari u = new SarjOlcu.Uyari("");
        d("79", false, u.seviye(79, 80)); d("80", true, u.seviye(80, 80)); d("81", false, u.seviye(81, 80));
        d("hizmet yeniden", false, new SarjOlcu.Uyari(u.kayit()).seviye(82, 80));
        d("44.9", false, u.isi(449, 450)); d("45", true, u.isi(450, 450)); d("oynama", false, u.isi(440, 450)); d("yine", false, u.isi(455, 450));
        u.isi(420, 450); d("soğudu ısındı", true, u.isi(450, 450));
        System.out.println(n + " sınama, " + h + " hata");
        if (h > 0) System.exit(1);
    }
}
