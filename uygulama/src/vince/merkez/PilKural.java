package vince.merkez;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Pil korumasının Android'den bağımsız kısmı: komutlar, çıktı çözme, karar. */
final class PilKural {
    static final int NORMAL = 0, KORU = 1, ASIRI = 2;
    static final int YOK = 0, KISMEN = 1, TAM = 2;
    /** UsageStatsManager kovaları: 5 muaf, 10 etkin, 40 seyrek, 45 kısıtlı. */
    static final int MUAF = 5, ETKIN = 10, SEYREK = 40, KISITLI = 45;

    private static final String OP = "RUN_ANY_IN_BACKGROUND";
    private static final Pattern PAKET = Pattern.compile("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+");

    private PilKural() {}

    static boolean gecerli(String paket) { return paket != null && paket.length() < 256 && PAKET.matcher(paket).matches(); }

    /** Bir uygulamanın telefondaki durumu. */
    static final class Durum {
        final int kova;
        /** kisitli: arka plan izni kapalı; muaf: kullanıcı pil muafiyeti vermiş. */
        final boolean kisitli, muaf;
        Durum(int kova, boolean kisitli, boolean muaf) { this.kova = kova; this.kisitli = kisitli; this.muaf = muaf; }
    }

    /** Seçilen seviye ve ilk değişiklikten önceki durum. */
    static final class Kayit {
        final int seviye, uid;
        final Durum ilk;
        final boolean durdurulmustu;
        Kayit(int seviye, int uid, Durum ilk, boolean durdurulmustu) {
            this.seviye = seviye; this.uid = uid; this.ilk = ilk; this.durdurulmustu = durdurulmustu;
        }
        Kayit seviyeyle(int yeni) { return new Kayit(yeni, uid, ilk, durdurulmustu); }
        String yaz() {
            return seviye + "|" + uid + "|" + ilk.kova + "|" + (ilk.kisitli ? 1 : 0) + "|" + (ilk.muaf ? 1 : 0) + "|" + (durdurulmustu ? 1 : 0);
        }
        static Kayit coz(String s) {
            try {
                String[] p = s.split("\\|");
                int seviye = Integer.parseInt(p[0]);
                if (p.length != 6 || seviye < NORMAL || seviye > ASIRI) return null;
                return new Kayit(seviye, Integer.parseInt(p[1]),
                        new Durum(Integer.parseInt(p[2]), p[3].equals("1"), p[4].equals("1")), p[5].equals("1"));
            } catch (RuntimeException e) { return null; }
        }
    }

    /** Bütün uygulamaların durumu, tek okumadan. */
    static final class Tablo {
        final Map<String, Integer> kova = new HashMap<>();
        final Set<String> kisitli = new HashSet<>(), muaf = new HashSet<>(), sistemMuaf = new HashSet<>(),
                gorevli = new HashSet<>(), dinleyen = new HashSet<>();
        /** Kovası hiç yazılmamış uygulama yeni kurulmuştur; Android onu etkin sayar. */
        Durum durum(String p) { return new Durum(kova.getOrDefault(p, ETKIN), kisitli.contains(p), muaf.contains(p)); }
    }

    static String oku() {
        return "echo @kova; am get-standby-bucket; echo @kisitli; cmd appops query-op " + OP + " ignore; "
                + "echo @muaf; cmd deviceidle whitelist; echo @gorevli; cmd appops query-op ACTIVATE_VPN allow; "
                + "for a in default_input_method enabled_accessibility_services autofill_service credential_service "
                + "always_on_vpn_app assistant; do settings get secure $a; done; "
                + "echo @dinleyen; settings get secure enabled_notification_listeners; echo @son";
    }

    /** Çıktı eksikse null; eksik okumayla karar verilmez. */
    static Tablo coz(String cikti) {
        if (cikti == null) return null;
        Tablo t = new Tablo();
        String bolum = "";
        for (String s : cikti.split("\n")) {
            s = s.trim();
            if (s.startsWith("@")) { bolum = s; continue; }
            switch (bolum) {
                case "@kova": {
                    int i = s.indexOf(": ");
                    if (i < 0 || !gecerli(s.substring(0, i))) break;
                    try { t.kova.put(s.substring(0, i), Integer.parseInt(s.substring(i + 2).trim())); } catch (NumberFormatException ignored) { }
                    break;
                }
                case "@kisitli": if (gecerli(s)) t.kisitli.add(s); break;
                case "@muaf": {
                    String[] p = s.split(",");
                    if (p.length == 3 && gecerli(p[1])) (p[0].equals("user") ? t.muaf : t.sistemMuaf).add(p[1]);
                    break;
                }
                case "@gorevli": bilesenler(s, t.gorevli); break;
                case "@dinleyen": bilesenler(s, t.dinleyen); break;
                default:
            }
        }
        return bolum.equals("@son") && !t.kova.isEmpty() ? t : null;
    }

    private static void bilesenler(String s, Set<String> k) {
        for (String b : s.split("[:;,\\s]+")) {
            String p = b.split("/")[0];
            if (gecerli(p)) k.add(p);
        }
    }

    /** Seviyeyi kuran komut. NORMAL ilk duruma döner. */
    static String yaz(String p, Kayit k) {
        if (!gecerli(p)) throw new IllegalArgumentException("paket adı");
        boolean asiri = k.seviye == ASIRI;
        String op = "cmd appops set " + p + " " + OP + " ";
        if (k.seviye == NORMAL) {
            int kova = Math.max(ETKIN, k.ilk.kova);
            // Kova elle konur: Android'e bırakılsa eski kısıtlama kaydı yüzünden uygulamayı yeniden kısıtlı kovaya atabilir.
            return (k.ilk.muaf ? "cmd deviceidle whitelist +" : "cmd deviceidle whitelist -") + p + "; "
                    + op + (k.ilk.kisitli ? "ignore; " : "allow; ") + "am set-standby-bucket " + p + " " + kova + "; "
                    + (k.durdurulmustu ? "" : "cmd package unstop " + p + "; ");
        }
        return muafiyetiKaldir(p) + op + (asiri ? "ignore; " : "allow; ")
                + "am set-standby-bucket " + p + " " + (asiri ? KISITLI : SEYREK) + "; " + (asiri ? durdur(p, k.uid) : "");
    }

    /** Muaf kovadan (5) set-standby-bucket ile çıkılamaz; set-inactive çıkarır ama muafiyet listesi az sonra yenilenir. */
    private static String muafiyetiKaldir(String p) {
        return "cmd deviceidle whitelist -" + p + "; for i in 1 2 3 4 5 6; do [ \"$(am get-standby-bucket " + p + ")\" = " + MUAF
                + " ] || break; am set-inactive " + p + " true; sleep 0.3; done; ";
    }

    /** Yalnız arkada kalmışsa durdurur: önde, ses çalan, ön plan hizmeti süren ya da kilit altında bekleyen uygulamaya dokunmaz. */
    static String durdur(String p, int uid) {
        return "s=$(am get-uid-state " + uid + "); case ${s%% *} in 10|11|13|14|15|16|17|18|19) am force-stop " + p + ";; esac; ";
    }

    /** Telefondaki durum seçilen seviyeye uyuyor mu? KISMEN: Android kovayı istenenden yüksekte tutuyor. */
    static int uygun(Kayit k, Durum d) {
        if (k.seviye == NORMAL) {
            if (d.kisitli != k.ilk.kisitli || d.muaf != k.ilk.muaf) return YOK;
            return k.ilk.muaf || d.kova <= Math.max(ETKIN, k.ilk.kova) ? TAM : KISMEN;
        }
        if (d.muaf || d.kisitli != (k.seviye == ASIRI)) return YOK;
        return d.kova >= (k.seviye == ASIRI ? KISITLI : SEYREK) ? TAM : KISMEN;
    }

    /** Aşırı korumadan önce uyarılacak uygulama türü ya da null. */
    static String uyari(String paket, String ad, boolean alarmIzni, boolean dinleyen) {
        String s = (paket + " " + ad).toLowerCase(Locale.ROOT);
        if (icerir(s, "authenticator", "otp", "2fa", "aegis", "authy", "e-devlet", "turkiye.gov"))
            return "Bu bir doğrulama uygulaması olabilir: giriş onayı bildirimleri gelmez.";
        if (icerir(s, "bank", "banka", "garanti", "ziraat", "yapikredi", "ykb", "vakif", "halkb", "enpara", "akbank",
                "finansb", "denizb", "teb.", "papara", "param", "paycell", "paypal", "wise", "midas", "binance", "btcturk"))
            return "Bu bir banka ya da ödeme uygulaması olabilir: harcama ve onay bildirimleri gelmez.";
        if (icerir(s, "whatsapp", "telegram", "signal", "securesms", "orca", "messenger", "discord", "viber", "skype", "teams",
                "slack", "bip", "threema", "wechat", "tencent.mm", "line.android", "element", "snapchat", "instagram", "mail",
                "outlook", "messag", "mesaj", "chat"))
            return "Bu bir mesajlaşma uygulaması olabilir: mesaj ve arama bildirimleri gelmez.";
        if (alarmIzni || icerir(s, "alarm", "clock", "saat", "takvim", "calendar", "reminder", "hatirlat", "hatırlat"))
            return "Bu uygulama alarm kurabiliyor: alarmı ve hatırlatıcısı çalmaz.";
        return dinleyen ? "Bu uygulama bildirimleri okuyor (saat ya da bileklik olabilir): aktarım durur." : null;
    }

    private static boolean icerir(String s, String... k) {
        for (String x : k) if (s.contains(x)) return true;
        return false;
    }

    static final String KULLANIM = "timeout 15 dumpsys batterystats --usage | grep '^ *UID u0a'";

    /**
     * "UID u0a123: 4.10 fg: 1.2 (3m) bg: 0.9 (1h) fgs: … cached: …" satırlarından uid başına arka plan mAh.
     * Telefon arka planı ayrı ölçmüyorsa boş döner; toplam tüketim ekran süresini de saydığı için yerine konmaz.
     */
    static Map<Integer, Double> kullanim(String cikti) {
        Map<Integer, Double> m = new HashMap<>();
        if (cikti == null) return m;
        for (String s : cikti.split("\n")) {
            String[] p = s.trim().split("\\s+");
            if (p.length < 3 || !p[0].equals("UID") || !p[1].matches("u0a\\d+:")) continue;
            double t = 0;
            for (int i = 3; i + 1 < p.length; i++)
                if (p[i].equals("bg:") || p[i].equals("fgs:") || p[i].equals("cached:"))
                    try { t += Double.parseDouble(p[i + 1].replace(',', '.')); } catch (NumberFormatException ignored) { }
            if (t > 0) m.put(10000 + Integer.parseInt(p[1].substring(3, p[1].length() - 1)), t);
        }
        return m;
    }
}
