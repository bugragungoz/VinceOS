package vince.merkez;

import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;

/** ROM'da olup zor bulunan özellikler. Anahtar ve ekran adları LineageOS lineage-23.2 kaynağından alındı. */
enum Gizli {
    TEK_EL(Grup.EKRAN, "Tek el modu", "Alt kenardan aşağı kaydırınca ekranın üstü başparmağına iner",
            "secure one_handed_mode_enabled", "1", "Ayrıntılar", "com.android.settings", "android.settings.action.ONE_HANDED_SETTINGS"),
    LOS(Grup.EKRAN, "Ekstra loş", "Ekranı en düşük parlaklığın da altına indirir",
            "secure reduce_bright_colors_activated", "1", "Ayrıntılar", "com.android.settings", "android.settings.REDUCE_BRIGHT_COLORS_SETTINGS"),
    AG_HIZI(Grup.EKRAN, "Ağ trafiği göstergesi", "Durum çubuğunda anlık indirme ve yükleme hızı",
            "--lineage secure network_traffic_mode", "3", "Durum çubuğu ayarları", "org.lineageos.lineageparts", "org.lineageos.lineageparts.STATUS_BAR_SETTINGS"),
    RENK(Grup.EKRAN, "LiveDisplay", "Ekran rengi gündüz ve gece kendiliğinden değişir; renk ayarı da burada",
            null, null, "Aç", "org.lineageos.lineageparts", "org.lineageos.lineageparts.LIVEDISPLAY_SETTINGS"),
    TUSLAR(Grup.EKRAN, "Tuşlar", "Ses tuşuyla şarkı atlama, güç tuşuyla arama kapatma gibi ek görevler",
            null, null, "Aç", "org.lineageos.lineageparts", "org.lineageos.lineageparts.BUTTON_SETTINGS"),

    FLAS(Grup.BILDIRIM, "Işıklı bildirim", "Arama, bildirim ve alarmda kamera ışığı yanıp söner",
            "system camera_flash_notification", "1", "Ayrıntılar", "com.android.settings", "android.settings.FLASH_NOTIFICATIONS_SETTINGS"),
    GECMIS(Grup.BILDIRIM, "Bildirim geçmişi", "Yanlışlıkla sildiğin bildirimleri 24 saat boyunca görebilirsin",
            "secure notification_history_enabled", "1", "Geçmişi aç", "com.android.settings", "android.settings.NOTIFICATION_HISTORY"),
    PROFILLER(Grup.BILDIRIM, "Sistem profilleri", "Ev, iş, gece gibi durumlara göre ses ve bağlantı ayarları birlikte değişir",
            null, null, "Aç", "org.lineageos.lineageparts", "org.lineageos.lineageparts.PROFILES_SETTINGS"),

    SARJ(Grup.PIL, "Şarj kontrolü", "Pili örneğin %80'de durdurup ömrünü uzatır",
            null, null, "Aç", "org.lineageos.lineageparts", "org.lineageos.lineageparts.CHARGING_CONTROL_SETTINGS"),

    OZEL_ALAN(Grup.GIZLILIK, "Özel alan", "Ayrı kilitli, gizlenebilen ikinci uygulama bölümü. Açılan sayfada Özel alan'a dokun",
            null, null, "Aç", "com.android.settings", "android.settings.SECURITY_SETTINGS"),
    GIZLI_UYGULAMA(Grup.GIZLILIK, "Gizli ve korunan uygulamalar", "Uygulamayı menüden gizler ya da açılırken kilit sorar. Açılan sayfada aynı adlı satıra dokun",
            null, null, "Aç", "com.android.launcher3", Intent.ACTION_APPLICATION_PREFERENCES),
    INTERNET(Grup.GIZLILIK, "Uygulamanın internetini kes", "Uygulamayı seç, açılan sayfada \"Ağ erişimine izin ver\"i kapat",
            null, null, "Seç", "com.android.settings", "android.settings.IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS"),
    YEDEK(Grup.GIZLILIK, "Seedvault yedekleme", "Uygulamaları ve verilerini şifreli olarak USB belleğe ya da buluta yedekler",
            null, null, "Aç", "com.android.settings", "com.android.settings.BACKUP_SETTINGS"),

    EKOLAYZER(Grup.SES, "AudioFX ekolayzer", "Hoparlör, kulaklık ve Bluetooth için ayrı ses ayarı",
            null, null, "Aç", "org.lineageos.audiofx", Intent.ACTION_MAIN),
    RADYO(Grup.SES, "FM radyo", "İnternetsiz çalışır; anten olarak kablolu kulaklık ister",
            null, null, "Aç", "com.android.fmradio", Intent.ACTION_MAIN),
    KAYIT(Grup.SES, "Ekran kaydı", "Hızlı ayarlarda \"Ekran kaydı\" kutusu. Telefonun sesi için başlatırken \"Cihaz sesi\"ni seç",
            null, null, "Göster", null, null),
    KAYAN(Grup.SES, "Kayan ekran görüntüsü", "Güç + ses kısma ile görüntü al, çıkan önizlemede \"Alanı genişlet\"e dokun. Uygulama desteklemiyorsa düğme çıkmaz",
            null, null, null, null, null);

    enum Grup {
        EKRAN("Ekran ve tuşlar"), BILDIRIM("Bildirim ve profil"), PIL("Pil"), GIZLILIK("Gizlilik ve yedek"), SES("Ses ve kayıt");
        final String ad;
        Grup(String ad) { this.ad = ad; }
    }

    final Grup grup;
    final String ad, aciklama, dugme;
    /** "settings get/put" sonrasına yazılacak yer ve anahtar; anahtarsız satırda null. */
    final String ayar;
    private final String acikDeger, paket, eylem;

    Gizli(Grup grup, String ad, String aciklama, String ayar, String acikDeger, String dugme, String paket, String eylem) {
        this.grup = grup; this.ad = ad; this.aciklama = aciklama; this.ayar = ayar; this.acikDeger = acikDeger;
        this.dugme = dugme; this.paket = paket; this.eylem = eylem;
    }

    /** Her anahtar için tek satır basar; tek el modunda ROM desteği de yazılır. */
    static String oku() {
        StringBuilder s = new StringBuilder();
        for (Gizli g : values()) if (g.ayar != null) s.append("echo \"").append(g.name()).append(" $(settings ")
                .append(g.komut("get")).append(" 2>&1 | head -n 1)\"; ");
        return s.append("echo \"DESTEK $(getprop ro.support_one_handed_mode)\"").toString();
    }

    String yaz(boolean ac) { return "settings " + komut("put") + " " + (ac ? acikDeger : "0") + "; "; }

    private String komut(String fiil) {
        return ayar.startsWith("--lineage ") ? "--lineage " + fiil + ayar.substring(9) : fiil + " " + ayar;
    }

    /** Açık/kapalı; okunamadıysa ya da ROM desteklemiyorsa null. */
    Boolean coz(String cikti) {
        if (cikti == null || this == TEK_EL && !cikti.contains("DESTEK true") && !cikti.contains("DESTEK 1")) return null;
        for (String s : cikti.split("\n")) if (s.startsWith(name() + " ")) {
            String d = s.substring(name().length() + 1).trim();
            return d.equals("null") ? Boolean.FALSE : d.matches("-?\\d+") ? (Boolean) !d.equals("0") : null;
        }
        return null;
    }

    Intent niyet(Context c) {
        if (paket == null) return null;
        if (Intent.ACTION_MAIN.equals(eylem)) return c.getPackageManager().getLaunchIntentForPackage(paket);
        Intent i = new Intent(eylem).setPackage(paket);
        if (this == GIZLI_UYGULAMA) i.putExtra(":settings:fragment_args_key", "pref_trust_apps");
        if (this == INTERNET) i.setData(android.net.Uri.fromParts("package", c.getPackageName(), null));
        return i;
    }

    /** Hedefi bu telefonda olmayan ya da bize kapalı olan satır gösterilmez. */
    boolean var(Context c) {
        PackageManager y = c.getPackageManager();
        switch (this) {
            case KAYIT: case KAYAN: return true;
            case FLAS: if (!y.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)) return false; break;
            case LOS: if (!sistemDegeri("config_reduceBrightColorsAvailable")) return false; break;
            case YEDEK: if (!paketVar(y, "com.stevesoltys.seedvault")) return false; break;
            // Özel alan ekranı dışa kapalıdır; yalnız varlığına bakılır, giriş Güvenlik ve gizlilik sayfasındandır.
            case OZEL_ALAN: if (!ekranVar(y, "com.android.settings", "com.android.settings.privatespace.PrivateSpaceAuthenticationActivity")) return false; break;
            case GIZLI_UYGULAMA: if (!ekranVar(y, "com.android.launcher3", "com.android.launcher3.lineage.trust.TrustAppsActivity")) return false; break;
            default:
        }
        Intent i = niyet(c);
        ResolveInfo r = i == null ? null : y.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY);
        if (r == null && i != null && i.getComponent() != null) r = y.resolveActivity(i, 0);
        ActivityInfo a = r == null ? null : r.activityInfo;
        return a != null && a.exported && (a.permission == null || c.checkSelfPermission(a.permission) == PackageManager.PERMISSION_GRANTED);
    }

    /** Başarısızsa false. */
    boolean ac(Context c, Intent i) {
        try { c.startActivity(i); return true; } catch (ActivityNotFoundException | SecurityException | NullPointerException e) { return false; }
    }

    private static boolean paketVar(PackageManager y, String p) {
        try { return y.getApplicationInfo(p, 0).enabled; } catch (PackageManager.NameNotFoundException e) { return false; }
    }

    private static boolean ekranVar(PackageManager y, String p, String s) {
        try { return paketVar(y, p) && y.getActivityInfo(new ComponentName(p, s), 0) != null; }
        catch (PackageManager.NameNotFoundException e) { return false; }
    }

    private static boolean sistemDegeri(String ad) {
        int n = Resources.getSystem().getIdentifier(ad, "bool", "android");
        return n == 0 || Resources.getSystem().getBoolean(n);
    }
}
