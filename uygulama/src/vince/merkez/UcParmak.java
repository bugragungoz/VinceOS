package vince.merkez;

import java.util.Arrays;
import java.util.function.IntSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Ham dokunmatik olaylarından (çoklu dokunma B protokolü) üç parmakla aşağı kaydırmayı tanır. Android'e bağlı değildir. */
final class UcParmak {
    /** Üç parmak bu sürede inmeli, sonra bu sürede ekranın uzun kenarının bu payı kadar kaymalı. */
    static final int INIS_MS = 200, KAYMA_MS = 800, ARA_MS = 1000;
    static final double PAY = 0.15;

    private static final int SYN = 0, TUS = 1, MUTLAK = 3, RAPOR = 0, DUSTU = 3, DOKUNMA = 0x14a,
            YUVA = 0x2f, X = 0x35, Y = 0x36, KIMLIK = 0x39, YOK = Integer.MIN_VALUE;
    private static final int BOS = 0, SAYIYOR = 1, KAYIYOR = 2, BITTI = 3;

    /** `getevent -p` çıktısındaki dokunmatik panel. */
    static final class Panel {
        String yol;
        int yuvalar, yuva, enAzX, enCokX, enAzY, enCokY;
        boolean dogrudan;

        /** Aygıt adına ya da numarasına değil yeteneğine bakar; ekranla bire bir olan panel önce gelir. */
        static Panel bul(String cikti) {
            Panel aday = null;
            for (String b : cikti.split("add device \\d+: ")) {
                Panel p = new Panel();
                int[] y = eksen(b, "002f"), px = eksen(b, "0035"), py = eksen(b, "0036");
                if (!b.startsWith("/dev/input/") || y == null || px == null || py == null || eksen(b, "0039") == null) continue;
                if (px[2] <= px[1] || py[2] <= py[1]) continue;
                p.yol = b.split("\\s", 2)[0];
                p.yuva = y[0]; p.yuvalar = y[2] + 1;
                p.enAzX = px[1]; p.enCokX = px[2]; p.enAzY = py[1]; p.enCokY = py[2];
                p.dogrudan = b.contains("INPUT_PROP_DIRECT");
                if (aday == null || p.dogrudan && !aday.dogrudan) aday = p;
            }
            return aday;
        }

        private static int[] eksen(String b, String kod) {
            Matcher m = Pattern.compile("\\b" + kod + "\\s*: value (-?\\d+), min (-?\\d+), max (-?\\d+)").matcher(b);
            return m.find() ? new int[]{Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3))} : null;
        }
    }

    private final Panel p;
    private final int gen, yuk;
    private final IntSupplier donus;
    private final int[] kimlik, x, y;
    private final double[] basX, basY;
    private final boolean[] yeni;
    private int yuva, durum = BOS, enCok, yon;
    private long ilk, uc, son = Long.MIN_VALUE / 2;
    private boolean dustu, degisti;
    /** Tanınan hareketteki bir parmağın görünen ekrandaki yeri. */
    float ekranX, ekranY;

    /** gen ve yuk: ekranın dik durumdaki piksel ölçüsü. donus: Surface.ROTATION_* değeri. */
    UcParmak(Panel p, int gen, int yuk, IntSupplier donus) {
        this.p = p; this.gen = gen; this.yuk = yuk; this.donus = donus;
        int n = p.yuvalar;
        kimlik = new int[n]; x = new int[n]; y = new int[n];
        basX = new double[n]; basY = new double[n]; yeni = new boolean[n];
        Arrays.fill(x, YOK);
        Arrays.fill(y, YOK);
        sifirla();
        yuva = p.yuva;
    }

    /** Olayı işler; hareket tamamlandığı anda bir kez true döner. */
    boolean olay(long ms, int tur, int kod, int deger) {
        if (tur == SYN && kod == DUSTU) { dustu = true; return false; }
        if (dustu) {
            // Aradaki olaylar kayıp: parmaklar ve yuva bilinmiyor, sıradaki dokunuştan başlanır.
            if (tur == SYN && kod == RAPOR) { sifirla(); dustu = false; }
            return false;
        }
        if (tur == SYN && kod == RAPOR) return kare(ms);
        if (tur == TUS && kod == DOKUNMA && deger == 0) Arrays.fill(kimlik, -1);
        if (tur != MUTLAK) return false;
        if (kod == YUVA) { yuva = deger; return false; }
        if (yuva < 0 || yuva >= kimlik.length) return false;
        // Çekirdek değişmeyen değeri yollamaz: x ve y, parmak kalksa da yuvada saklı kalır.
        if (kod == X) x[yuva] = deger;
        else if (kod == Y) y[yuva] = deger;
        else if (kod == KIMLIK) {
            if (deger >= 0) {
                if (kimlik[yuva] >= 0 && kimlik[yuva] != deger) degisti = true;
                yeni[yuva] = true;
            }
            kimlik[yuva] = deger;
        }
        return false;
    }

    private void sifirla() {
        Arrays.fill(kimlik, -1);
        yuva = -1; durum = BOS; degisti = false;
    }

    private boolean kare(long ms) {
        int n = 0;
        boolean eksik = false;
        for (int i = 0; i < kimlik.length; i++) {
            if (kimlik[i] < 0) { yeni[i] = false; continue; }
            n++;
            eksik |= x[i] == YOK || y[i] == YOK;
            if (yeni[i]) { basX[i] = pikselX(i); basY[i] = pikselY(i); yeni[i] = false; }
        }
        boolean bozuldu = degisti;
        degisti = false;
        if (n == 0) { durum = BOS; enCok = 0; return false; }
        if (durum == BOS) { durum = SAYIYOR; ilk = ms; enCok = 0; }
        if (durum == BITTI) return false;
        if (bozuldu || eksik || n > 3 || n < enCok) { durum = BITTI; return false; }
        enCok = n;
        if (n < 3) return false;
        if (durum == SAYIYOR) {
            if (ms - ilk > INIS_MS || ms - son < ARA_MS) { durum = BITTI; return false; }
            durum = KAYIYOR; uc = ms; yon = donus.getAsInt();
        }
        if (ms - uc > KAYMA_MS) { durum = BITTI; return false; }
        double esik = PAY * Math.max(gen, yuk);
        int parmak = -1;
        for (int i = 0; i < kimlik.length; i++) {
            if (kimlik[i] < 0) continue;
            double dx = pikselX(i) - basX[i], dy = pikselY(i) - basY[i];
            double asagi = yon == 0 ? dy : yon == 1 ? -dx : yon == 2 ? -dy : dx;
            if (asagi < esik || Math.abs(yon % 2 == 0 ? dx : dy) > asagi) return false;
            parmak = i;
        }
        double a = pikselX(parmak), b = pikselY(parmak);
        ekranX = (float) (yon == 0 ? a : yon == 1 ? b : yon == 2 ? gen - 1 - a : yuk - 1 - b);
        ekranY = (float) (yon == 0 ? b : yon == 1 ? gen - 1 - a : yon == 2 ? yuk - 1 - b : a);
        durum = BITTI; son = ms;
        return true;
    }

    private double pikselX(int i) { return ((double) x[i] - p.enAzX) * gen / (p.enCokX - p.enAzX + 1.0); }
    private double pikselY(int i) { return ((double) y[i] - p.enAzY) * yuk / (p.enCokY - p.enAzY + 1.0); }
}
