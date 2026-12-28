package vince.merkez;

/** Tek dokunuşla açılıp kapanan sistem ayarları. Değer her zaman telefondan okunur. */
enum HizliAyar {
    USB("USB hata ayıklama", "Bilgisayardan adb. Bankaya girerken kapalı olsun", "global", "adb_enabled", "1", "0"),
    KABLOSUZ("Kablosuz hata ayıklama", "Aynı Wi-Fi ağından adb. Android onay ister", "global", "adb_wifi_enabled", "1", "0"),
    GELISTIRICI("Geliştirici seçenekleri", "Ayarlar menüsünde görünür", "global", "development_settings_enabled", "1", "0"),
    UYANIK("Şarjda ekran açık kalsın", "Kablo takılıyken ekran sönmez", "global", "stay_on_while_plugged_in", "7", "0"),
    ANIMASYON("Hızlı animasyon", "Geçişler yarı sürede biter", "global", "window_animation_scale", "0.5", "1"),
    DNS("Reklam engelleyen DNS", "Adres sorguları AdGuard'a gider", "global", "private_dns_mode", "hostname", "opportunistic"),
    DONDUR("Otomatik döndürme", "Ekran telefonla birlikte döner", "system", "accelerometer_rotation", "1", "0");

    private static final String SUNUCU = "dns.adguard-dns.com";

    final String ad, aciklama;
    private final String yer, anahtar, acikDeger, kapaliDeger;

    HizliAyar(String ad, String aciklama, String yer, String anahtar, String acikDeger, String kapaliDeger) {
        this.ad = ad; this.aciklama = aciklama; this.yer = yer; this.anahtar = anahtar;
        this.acikDeger = acikDeger; this.kapaliDeger = kapaliDeger;
    }

    /** Bütün ayarları tek komutta, her birini ayrı satırda okur. */
    static String oku() {
        StringBuilder s = new StringBuilder();
        for (HizliAyar h : values()) s.append(h.okuKomutu()).append("; ");
        return s.toString();
    }

    /** oku() çıktısından açık/kapalı; çıktı eksikse null. */
    static boolean[] coz(String cikti) {
        String[] p = cikti == null ? new String[0] : cikti.trim().split("\n");
        if (p.length != values().length) return null;
        boolean[] a = new boolean[p.length];
        for (HizliAyar h : values()) a[h.ordinal()] = h.acik(p[h.ordinal()].trim());
        return a;
    }

    String yaz(boolean ac) {
        String d = ac ? acikDeger : kapaliDeger;
        switch (this) {
            case ANIMASYON:
                return "for k in window_animation_scale transition_animation_scale animator_duration_scale; do settings put global $k " + d + "; done; ";
            case DNS:
                return (ac ? "settings put global private_dns_specifier " + SUNUCU + "; " : "")
                        + "settings put global private_dns_mode " + d + "; ";
            default:
                return "settings put " + yer + " " + anahtar + " " + d + "; ";
        }
    }

    private String okuKomutu() {
        return this == DNS ? "echo $(settings get global private_dns_mode) $(settings get global private_dns_specifier)"
                : "settings get " + yer + " " + anahtar;
    }

    private boolean acik(String d) {
        switch (this) {
            case UYANIK: return !d.equals("0") && !d.equals("null");
            case ANIMASYON: try { return Float.parseFloat(d) < 1; } catch (NumberFormatException e) { return false; }
            case DNS: return d.equals(acikDeger + " " + SUNUCU);
            default: return d.equals(acikDeger);
        }
    }
}
