package vince.merkez;

import java.util.Set;

/** Telefon gerektirmeyen denemeler. */
public class BekciDeneme {
    static int hata, sayi;
    static void bekle(String ad, boolean b) { sayi++; if (!b) hata++; System.out.println((b ? "GECTI  " : "KALDI  ") + ad); }

    static final String GETEVENT = "add device 1: /dev/input/event1\n  name:     \"gpio-keys\"\n  events:\n    KEY (0001): 0072 0073\n"
            + "add device 2: /dev/input/event4\n  name:     \"synaptics_dsx_v21\"\n  events:\n    KEY (0001): 008f  014a\n"
            + "    ABS (0003): 002f  : value 0, min 0, max 9, fuzz 0, flat 0, resolution 0\n"
            + "                0035  : value 0, min 0, max 1079, fuzz 0, flat 0, resolution 0\n"
            + "                0036  : value 0, min 0, max 2159, fuzz 0, flat 0, resolution 0\n"
            + "                0039  : value 0, min 0, max 65535, fuzz 0, flat 0, resolution 0\n  input props:\n    INPUT_PROP_DIRECT\n"
            + "add device 3: /dev/input/event5\n  name:     \"baska\"\n  events:\n    ABS (0003): 0035  : value 0, min 0, max 9, fuzz 0, flat 0, resolution 0\n";

    /** Çekirdek gibi davranır: değişmeyen yuvayı ve değeri yollamaz. */
    static class Akis {
        final UcParmak u; long t = 1000; int yuva = 0, kimlik = 1, atis;
        final int[] x = new int[10], y = new int[10]; int inik;
        Akis(int donus) { u = new UcParmak(UcParmak.Panel.bul(GETEVENT), 1080, 2160, () -> donus); }
        void o(int tur, int kod, int d) { if (u.olay(t, tur, kod, d)) atis++; }
        void sec(int s) { if (s != yuva) { o(3, 0x2f, s); yuva = s; } }
        void yer(int s, int a, int b) { sec(s); if (x[s] != a) o(3, 0x35, x[s] = a); if (y[s] != b) o(3, 0x36, y[s] = b); }
        void in(int s, int a, int b) { sec(s); o(3, 0x39, kimlik++); if (inik++ == 0) o(1, 0x14a, 1); yer(s, a, b); }
        void kalk(int s) { sec(s); o(3, 0x39, -1); if (--inik == 0) o(1, 0x14a, 0); }
        void kare(int ms) { o(0, 0, 0); t += ms; }
        /** Parmaklar {x0,y0,x1,y1}; adım başına 10 ms. */
        void kaydir(int inisArasi, int adim, int[]... p) {
            for (int i = 0; i < p.length; i++) { in(i, p[i][0], p[i][1]); kare(inisArasi); }
            for (int a = 1; a <= adim; a++) {
                for (int i = 0; i < p.length; i++)
                    yer(i, p[i][0] + (p[i][2] - p[i][0]) * a / adim, p[i][1] + (p[i][3] - p[i][1]) * a / adim);
                kare(10);
            }
            for (int i = 0; i < p.length; i++) kalk(i);
            kare(10);
        }
    }

    static final int[][] ASAGI = {{300, 600, 310, 1200}, {500, 550, 500, 1150}, {700, 600, 690, 1200}};
    static int say(int donus, int aralik, int adim, int[]... p) { Akis a = new Akis(donus); a.kaydir(aralik, adim, p); return a.atis; }

    public static void main(String[] x) {
        UcParmak.Panel p = UcParmak.Panel.bul(GETEVENT);
        bekle("panel yeteneginden bulunur", p.yol.equals("/dev/input/event4") && p.yuvalar == 10 && p.enCokX == 1079 && p.enCokY == 2159 && p.dogrudan);
        bekle("panel yoksa null", UcParmak.Panel.bul("add device 1: /dev/input/event1\n  name: \"tus\"\n") == null);
        bekle("uc parmak asagi: bir kez", say(0, 20, 30, ASAGI) == 1);
        bekle("yukari: yok", say(0, 20, 30, new int[]{300, 1200, 300, 600}, new int[]{500, 1200, 500, 600}, new int[]{700, 1200, 700, 600}) == 0);
        bekle("iki parmak kaydirma: yok", say(0, 20, 30, ASAGI[0], ASAGI[1]) == 0);
        bekle("dort parmak: yok", say(0, 20, 30, ASAGI[0], ASAGI[1], ASAGI[2], new int[]{900, 600, 900, 1200}) == 0);
        bekle("uc parmak kistirma: yok", say(0, 20, 30, new int[]{300, 400, 480, 900}, new int[]{700, 400, 560, 900}, new int[]{500, 1500, 500, 1000}) == 0);
        bekle("yana: yok", say(0, 20, 30, new int[]{100, 600, 700, 640}, new int[]{100, 800, 700, 840}, new int[]{100, 1000, 700, 1040}) == 0);
        bekle("kisa: yok", say(0, 20, 30, new int[]{300, 600, 300, 800}, new int[]{500, 600, 500, 800}, new int[]{700, 600, 700, 800}) == 0);
        bekle("cok yavas: yok", say(0, 20, 300, ASAGI) == 0);
        bekle("parmaklar gec indi: yok", say(0, 150, 30, ASAGI) == 0);
        int[][] c = {{300, 600, 900, 610}, {300, 1000, 900, 1000}, {300, 1400, 900, 1390}}, ters = new int[3][];
        for (int i = 0; i < 3; i++) ters[i] = new int[]{c[i][2], c[i][3], c[i][0], c[i][1]};
        bekle("90 derece: x azalinca", say(1, 20, 30, ters) == 1 && say(1, 20, 30, c) == 0);
        bekle("270 derece: x artinca", say(3, 20, 30, c) == 1 && say(3, 20, 30, ters) == 0);
        bekle("90 derecede panel asagisi: yok", say(1, 20, 30, ASAGI) == 0);
        int[][] bas = {{300, 1200, 300, 600}, {500, 1200, 500, 600}, {700, 1200, 700, 600}};
        bekle("180 derece", say(2, 20, 30, bas) == 1);
        Akis a = new Akis(1); a.kaydir(20, 30, ters);
        bekle("donmus ekranda yer dogru", a.u.ekranX > 1300 && a.u.ekranX < 1450 && a.u.ekranY > 300 && a.u.ekranY < 780);
        a = new Akis(0); a.kaydir(20, 30, ASAGI); a.kaydir(20, 30, ASAGI);
        bekle("bekleme suresinde ikinci: yok", a.atis == 1);
        a.t += 2000; a.kaydir(20, 30, ASAGI);
        bekle("bekleme sonrasi: var (degismeyen deger yollanmadan)", a.atis == 2);
        a = new Akis(0);
        for (int i = 0; i < 3; i++) { a.in(i, ASAGI[i][0], 600); a.kare(20); }
        a.o(0, 3, 0);
        for (int k = 1; k <= 30; k++) { for (int i = 0; i < 3; i++) a.yer(i, ASAGI[i][0], 600 + 20 * k); a.kare(10); }
        bekle("SYN_DROPPED hareketi bozar", a.atis == 0);
        for (int i = 0; i < 3; i++) a.kalk(i);
        a.kare(10); a.t += 500; a.kaydir(20, 30, ASAGI);
        bekle("SYN_DROPPED sonrasi toparlar", a.atis == 1);

        KilitDurum d = new KilitDurum();
        d.ayarla(Set.of("a", "b"), 0);
        bekle("kilitli sorulur, oteki sorulmaz", d.sorulmali("a") && !d.sorulmali("c"));
        d.acildi("a", 0); d.onde(Set.of("a"), 1); d.onde(Set.of("ev"), 2); d.suresiDolan(9_999_999);
        bekle("ekran kapanana dek acik", !d.sorulmali("a") && d.sorulmali("b"));
        d.ekranKapandi(10);
        bekle("ekran kapaninca kilitlenir", d.sorulmali("a"));
        d.ayarla(Set.of("a"), 60_000); d.acildi("a", 0); d.onde(Set.of("a"), 1); d.suresiDolan(500_000);
        bekle("ondeyken sure islemez", !d.sorulmali("a"));
        d.onde(Set.of("ev"), 500_000); d.suresiDolan(559_000);
        bekle("1 dakika dolmadan acik", !d.sorulmali("a"));
        d.suresiDolan(560_001);
        bekle("1 dakika dolunca kilitli", d.sorulmali("a"));
        d.acildi("a", 0); d.onde(Set.of("a"), 1); d.ekranKapandi(100); d.suresiDolan(60_101);
        bekle("sureliyken ekran kapanmasi cikis sayilir", d.sorulmali("a"));
        d.acildi("a", 0); d.ayarla(Set.of("b"), 60_000); d.ayarla(Set.of("a"), 60_000);
        bekle("listeden cikan acik kalmaz", d.sorulmali("a"));
        d.acildi("yabanci", 0);
        bekle("listede olmayan acilamaz", !d.sorulmali("yabanci"));

        System.out.println(sayi - hata + "/" + sayi + " gecti");
        if (hata > 0) System.exit(1);
    }
}
