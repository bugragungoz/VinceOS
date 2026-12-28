package vince.merkez;

/**
 * CURRENT_NOW değerinin birimini ve işaretini verinin kendisinden öğrenir.
 * Android µA ve "pile giren artı" der; bazı çekirdekler mA ya da ters işaret verir.
 */
final class SarjOlcu {
    static final int BILINMIYOR = 0, MA = 1, UA = 2;
    /** mA olsa 20 A demek olurdu; bu büyüklük ancak µA olabilir. */
    private static final int UA_ALT = 20000;
    private static final int OY_ALT = 3, OY_UST = 20;

    private int birim, oy, kucuk, sonSeviye = -1;

    SarjOlcu(String kayit) {
        try {
            String[] p = kayit.split(",");
            birim = Math.max(BILINMIYOR, Math.min(UA, Integer.parseInt(p[0])));
            oy = sinirla(Integer.parseInt(p[1]));
        } catch (RuntimeException e) { birim = BILINMIYOR; oy = 0; }
    }

    String kayit() { return birim + "," + oy; }

    /** sarjda: Android "şarj oluyor" diyor (dolu ya da durmuş değil). */
    void ekle(long ham, boolean sarjda, int seviye) {
        long b = Math.abs(ham);
        if (gecersiz(ham)) return;
        if (b >= UA_ALT) birim = UA;
        else if (birim == BILINMIYOR && sarjda && seviye < 90) {
            // Hızlı dolması gereken pilde sürekli küçük sayı: birim mA. Tek büyük değer bunu sonradan düzeltir.
            kucuk = b >= 50 ? kucuk + 1 : 0;
            if (kucuk >= 6) birim = MA;
        }
        Integer m = buyukluk(ham);
        if (sarjda && m != null && m >= 50) {
            int yon = ham > 0 ? 1 : -1;
            // Seviye artışı akımın gerçekten pile girdiğini gösterir; "şarj oluyor" yazısından güçlü kanıttır.
            oy = sinirla(oy + yon * (sonSeviye >= 0 && seviye > sonSeviye ? 5 : 1));
        }
        sonSeviye = seviye;
    }

    /** mA, işaretsiz; birim bilinmiyorsa null. */
    Integer buyukluk(long ham) {
        if (gecersiz(ham) || birim == BILINMIYOR) return null;
        return (int) Math.round(Math.abs(ham) / (birim == UA ? 1000.0 : 1.0));
    }

    boolean yonBelli() { return Math.abs(oy) >= OY_ALT; }

    /** mA; pile giren artı, çıkan eksi. Yön henüz belli değilse artı döner, bkz. yonBelli. */
    Integer akim(long ham) {
        Integer m = buyukluk(ham);
        return m == null ? null : yonBelli() && Long.signum(ham) != Integer.signum(oy) ? -m : m;
    }

    private static boolean gecersiz(long ham) { return ham == Long.MIN_VALUE || ham == Integer.MIN_VALUE || Math.abs(ham) > 20_000_000L; }

    private static int sinirla(int x) { return Math.max(-OY_UST, Math.min(OY_UST, x)); }

    /** Bazı çekirdekler gerilimi V ya da µV verir; mV'a çevirir, anlamsızsa 0. */
    static int milivolt(int v) {
        if (v >= 2_500_000 && v <= 20_000_000) v /= 1000;
        else if (v >= 3 && v <= 20) return 0;
        return v >= 2500 && v <= 20000 ? v : 0;
    }

    /**
     * Doluma kalan dakika; bilinmiyorsa -1. Önce Android'in kendi tahmini (ms), yoksa kalan yük / akım.
     * sayac: pildeki yük (µAh).
     */
    static int kalanDakika(long sistemMs, long sayac, int seviye, Integer akim) {
        if (seviye >= 100) return 0;
        if (sistemMs > 0) return (int) Math.min(Integer.MAX_VALUE, Math.round(sistemMs / 60000.0));
        if (akim == null || akim < 100 || seviye < 5 || sayac < 50_000 || sayac > 20_000_000) return -1;
        double kalan = sayac / 1000.0 * (100 - seviye) / seviye;
        return (int) Math.round(kalan / akim * 60);
    }

    /** Fiş takılıyken her sınır için bir uyarı. */
    static final class Uyari {
        private boolean seviyeBitti, isiBitti;

        Uyari(String kayit) { seviyeBitti = kayit.contains("s"); isiBitti = kayit.contains("i"); }

        String kayit() { return (seviyeBitti ? "s" : "") + (isiBitti ? "i" : ""); }

        boolean seviye(int simdi, int hedef) {
            if (simdi < hedef) { seviyeBitti = false; return false; }
            boolean u = !seviyeBitti;
            seviyeBitti = true;
            return u;
        }

        /** Onda bir derece. Sınırda gidip gelmesin diye 3 derece soğuyunca yeniden kurulur. */
        boolean isi(int simdi, int sinir) {
            if (simdi <= sinir - 30) isiBitti = false;
            if (simdi < sinir || isiBitti) return false;
            isiBitti = true;
            return true;
        }
    }
}
