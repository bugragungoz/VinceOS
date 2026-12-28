package vince.merkez;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** SMS metninden tek kullanımlık kodu ayıklar. Android'e bağlı değildir; testi deneme/KodBulDeneme.java. */
final class KodBul {
    enum Amac {
        PARA("Para işlemi", true), SIFRE("Şifre değişikliği", true), TANITMA("Cihaz ya da kart tanıtma", true),
        GIRIS("Giriş", false), DIGER("Doğrulama", false);

        final String ad;
        /** Mesajı okumadan kullanılırsa zarar verebilir; kendiliğinden kopyalanmaz. */
        final boolean riskli;

        Amac(String ad, boolean riskli) { this.ad = ad; this.riskli = riskli; }
    }

    final String kod, tutar;
    final Amac amac;
    final boolean paylasma;

    private KodBul(String kod, String tutar, Amac amac, boolean paylasma) {
        this.kod = kod; this.tutar = tutar; this.amac = amac; this.paylasma = paylasma;
    }

    /** Kod yazıya dökülmez; yanlışlıkla günlüğe basılsa da görünmez. */
    @Override public String toString() { return "KodBul(" + amac + ")"; }

    private static final String PARA = "(?:tl|try|usd|eur|gbp|euro|dolar|lira|krs|\\u20ba|\\$|\\u20ac|\\u00a3)";
    private static final Pattern TUTAR = d("(?:[\\u20ba$\\u20ac\\u00a3] ?\\d[\\d.,]*|(?<![\\w.,])(?:usd|eur|try|tl) ?\\d[\\d.,]*|(?<![\\w.,])\\d[\\d.,]*(?: \\d{3}(?!\\d))? ?"
            + PARA + "(?![a-z0-9]))");

    /** Kod olamayacak parçalar; bulunanlar aynı uzunlukta boşa çevrilir ki konumlar kaymasın. */
    private static final Pattern[] ELE = {
            d("(?:https?://|www\\.)\\S+|\\b[\\w.-]+\\.(?:com|net|org|gov|edu|tr|ly|me|co|app|link|io)(?:\\.tr)?(?:/\\S*)?(?![a-z0-9])"),
            d("\\S+@\\S+\\.\\S+"),
            d("\\btr ?\\d{2}(?: ?[\\dx*]{4}){1,5}(?: ?[\\dx*]{1,2})?(?![a-z0-9])"),
            TUTAR,
            d("(?<!\\d)\\d{1,2}[./-]\\d{1,2}[./-](?:\\d{4}|\\d{2})(?!\\d)|(?<!\\d)\\d{4}[./-]\\d{2}[./-]\\d{2}(?!\\d)"),
            d("(?<!\\d)\\d{1,2} ?(?:ocak|subat|mart|nisan|mayis|haziran|temmuz|agustos|eylul|ekim|kasim|aralik|jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]* ?(?:\\d{4})?(?!\\d)"),
            d("(?:19|20)\\d{2} (?:yil|sezon|ocak|subat|mart|nisan|mayis|haziran|temmuz|agustos|eylul|ekim|kasim|aralik)\\w*"),
            d("(?<!\\d)\\d{1,2}[:.]\\d{2}(?:[:.]\\d{2})?(?![\\d.,]*\\d)"),
            // Telefon: +90 5xx, 05xx, 0850, 0212, (0212), 444 0 123
            d("(?<![\\w-])(?:\\+|00)\\d[\\d ()-]{7,16}\\d|(?<![\\w-])\\(?0 ?\\(?[2-58]\\d{2}\\)?[ -]?\\d{3}[ -]?\\d{2}[ -]?\\d{2}(?!\\d)|(?<![\\w-])444[ -]?\\d[ -]?\\d{3}(?!\\d)|(?<![\\w-])444[ -]?\\d{2}[ -]?\\d{2}(?!\\d)"),
            // Kart ve hesap sonu
            d("[*x\\u2022.]{2,}[ -]?\\d{3,6}(?!\\d)|(?<!\\d)\\d{4,6}[*x\\u2022]{2,}\\d{0,4}"),
            d("(?<!\\d)\\d{3,6} ?(?:['\\u2019]?(?:ile|la|le)\\b ?)?(?:biten|sonlanan|nolu|no'?lu|numarali|hesab|kart|sube)\\w*"),
            d("(?:sonu|son (?:dort|4|3|2) (?:hane|rakam)\\w*|ending(?: in| with)?|ends (?:in|with)|last (?:4|four)(?: digits)?|biten|kartiniz|card)(?: is)?[ :(]{1,3}\\d{3,4}(?!\\d)"),
            // Numara olduğu yazan her şey: sipariş no, takip numarası, ref: ...
            d("\\b(?:siparis|takip|gonderi|kargo|barkod|fatura|abone|abonelik|tesisat|musteri|uye|police|dosya|basvuru|talep|evrak|sozlesme|referans|ref|islem|dekont|provizyon|seri|imei|mersis|tckn|tc|t\\.c\\.|vkn|sicil|bilet|pnr|rezervasyon|randevu|hesap|kart|telefon|order|tracking|shipment|parcel|invoice|reference|booking|account|ticket|case|customer)"
                    + "(?: (?:kimlik|kart|vergi))?(?: ?(?:no|nr|num|numara\\w*|number|id|#))?(?:'?(?:nuz|niz|su|si|lu))?(?: is)?[ .:#]{1,3}[a-z]{0,4}-?\\d[\\d-]{2,}[a-z]{0,3}"),
            d("(?<![\\w-])\\d{4,} ?(?:nolu|no'?lu|numarali|sayili|takip|siparis)\\w*"),
            // Kod adı taşıyan ama tek kullanımlık olmayanlar
            d("\\b(?:indirim|kampanya|promosyon|promo|kupon|hediye|davet|referans|posta|kargo|teslimat|teslim|iade|takip|urun|stok|musteri|kurum|bayi|swift|hata|ulke|alan|magaza|puan|cekilis|randevu|bilet|rezervasyon|katilim|sube|discount|coupon|voucher|gift|invite|referral|postal|zip|error|country|area|tracking|delivery|pickup|product|store|offer|reward)"
                    + " (?:kod|code|cek|sifre)[a-z]*(?:'[a-z]+)?[ :=-]{0,3}(?:(?:is|ile|olan|:) ?)?[a-z0-9-]{0,14}"),
            d("(?<![\\w-])[a-z0-9]{4,12} (?:indirim|kampanya|promosyon|kupon|hediye|teslimat|iade|kargo|takip|promo|discount|coupon|delivery|tracking) (?:kod|code)[a-z]*"),
            // Kısa numaraya gönderme: IPTAL yazıp 4455'e gönderin, RET 3340
            d("(?<![\\w-])\\d{4,5}(?:['\\u2019]?[a-z]{1,3})? ?(?:sms|mesaj|ucretsiz sms|kisa mesaj|gonder|arayin|araya|numara|yazip)\\w*|\\b(?:ret|iptal|stop|red|dur) ?(?:yaz\\w*)?[ ,]*\\d{4,5}|\\b(?:text|call|reply|dial)\\b[a-z ]{0,20}\\d{4,6}"),
            d("\\bb\\d{3}\\b"),
            // Ölçü ve süre
            d("(?<![\\w-])%? ?\\d[\\d.,]* ?(?:%|dk|dakika|sn|saniye|saat|gun|ay|yil|gb|mb|kb|kwh|km|kg|gr|puan|mil|adet|kisi|taksit|min|minutes?|sec|seconds?|hours?|days?|points?|miles|items?)(?:[a-z]{0,6})(?![a-z0-9])"),
            d("(?<!\\d)\\d{1,3}(?:[.,]\\d{3})+(?:[.,]\\d{1,2})?(?!\\d)|(?<!\\d)\\d+[.,]\\d{1,2}(?!\\d)"),
    };

    private static final Pattern ANAHTAR = d("\\b(?:(?:tek kullanimlik|sms|gecici|dogrulama|onay|guvenlik|giris|aktivasyon|islem|3d|3-d)? ?(?:sifre|parola|kod)(?:n?[iu]?[a-z]{0,12})?"
            + "|otp|tan|mtan|pin|passcode|password|one[- ]time (?:code|pin|password)|(?:verification|security|login|sign[- ]?in|confirmation|access|auth(?:entication)?|activation)? ?code)(?![a-z])");
    private static final Pattern RAKAM = Pattern.compile("(?<![\\p{L}\\d*#/+.,-])(?:([a-z]{1,3})-)?(\\d{3}[- ]\\d{3}|\\d{4}[- ]\\d{4}|\\d{4,8})(?!\\d|[\\p{L}*/]|[-.,:]\\d|[- ]\\d{2})");
    private static final Pattern KARISIK = Pattern.compile("(?<![\\p{L}\\d*#/+.,-])(?=[A-Z-]*\\d)(?=[\\d-]*[A-Z])[A-Z\\d]{3,8}(?:-[A-Z\\d]{3,4})?(?![\\p{L}\\d*/-])");

    private static Pattern d(String s) { return Pattern.compile(s); }

    /** Kod yoksa ya da hangisi olduğu belli değilse null. */
    static KodBul bul(String metin) {
        if (metin == null || metin.length() > 1600) return null;
        String asil = metin.replaceAll("\\s", " "), duz = duzle(asil), ele = duz;
        Matcher m = TUTAR.matcher(duz);
        String tutar = m.find() ? asil.substring(m.start(), m.end()).trim() : null;
        for (Pattern p : ELE) {
            StringBuilder b = new StringBuilder(ele);
            for (m = p.matcher(ele); m.find(); ) for (int i = m.start(); i < m.end(); i++) b.setCharAt(i, '_');
            ele = b.toString();
        }

        String en = null;
        int enPuan = 0;
        boolean esit = false;
        for (int tur = 0; tur < 2; tur++) {
            StringBuilder aranan = new StringBuilder(tur == 0 ? ele : asil);
            for (int i = 0; tur == 1 && i < aranan.length(); i++) if (ele.charAt(i) == '_') aranan.setCharAt(i, '_');
            for (m = (tur == 0 ? RAKAM : KARISIK).matcher(aranan); m.find(); ) {
                String k = tur == 0 ? m.group(2).replaceAll("[- ]", "") : m.group();
                if (tur == 1 && k.replace("-", "").length() < 4) continue;
                int p = puan(ele, m.start(), m.end(), tur == 1);
                // "G-123456" biçimi tek başına yeterince özgündür, ama yine de anahtar sözcük ister.
                if (p > 0 && tur == 0 && m.group(1) != null) p += 20;
                if (p == enPuan && p > 0 && !k.equals(en)) esit = true;
                if (p > enPuan) { enPuan = p; en = k; esit = false; }
            }
            if (en != null) break;
        }
        return en == null || esit ? null : new KodBul(en, tutar, amac(duz, tutar), PAYLASMA.matcher(duz).find());
    }

    /** Anahtar sözcüğe yakınlık; 0 ise aday değildir. */
    private static int puan(String s, int bas, int son, boolean karisik) {
        int en = 0;
        for (Matcher a = ANAHTAR.matcher(s); a.find(); ) {
            int p;
            if (a.end() <= bas) {
                String ara = s.substring(a.end(), bas);
                if (YAPISIK.matcher(ara).matches()) p = 100 - ara.length();
                else if (karisik || ara.length() > 60 || CUMLE.matcher(ara).find()) continue;
                else p = 60 - ara.length() / 2 - (ara.contains("_") ? 20 : 0);
            } else if (a.start() >= son) {
                String ara = s.substring(son, a.start());
                if (ONCE.matcher(ara).matches()) p = 95 - ara.length();
                else if (karisik || ara.length() > 40 || CUMLE.matcher(ara).find() || ara.contains("_")) continue;
                else p = 50 - ara.length() / 2;
            } else continue;
            en = Math.max(en, p);
        }
        return en;
    }

    private static final Pattern CUMLE = d("[.!?;](?: |$)");
    private static final Pattern YAPISIK = d("[a-z']{0,8} ?(?:\\([a-z ]{0,20}\\))? ?(?:is|olan|olarak)? ?[:=>\"'(\\[ -]{0,5}");
    private static final Pattern ONCE = d("['\\u2019]?[a-z]{0,5}[\"')\\] ]{0,3}[:=-]? ?(?:is|olan|numarali)? ?(?:your|the)? ?(?:[a-z0-9]{1,14} )?");
    private static final Pattern PAYLASMA = d("paylasma|soylemeyin|vermeyin|iletmeyin|(?:do not|don'?t|never) (?:share|give|tell|forward|disclose)");
    private static final Pattern PARALI = d("\\b(?:odeme|havale|eft|fast|para (?:gonder|transfer|cek)|transfer|alisveris|harcama|satin al|tahsilat|provizyon|3d secure|3-d|payment|purchase|withdraw)");
    private static final Pattern SIFRELI = d("sifre[a-z]* (?:degis|sifirla|yenile|belirle|olustur|unut)|(?:reset|change)[a-z]* (?:your |the )?(?:\\w+ )?(?:password|pin)|(?:password|pin) (?:reset|change)");
    private static final Pattern TANITAN = d("(?:cihaz|telefon|kart)[a-z]* (?:ekle|tanit|tanim|eslestir|kayit|aktif)|(?:yeni|new) (?:cihaz|device)|aktivasyon|(?:google|apple) (?:pay|wallet|cuzdan)|(?:limit|talimat|hat tasi|numara tasi|e-?imza|kredi basvuru)|register[a-z]* (?:your |a )?(?:device|phone)|\\badd(?:ing)? (?:your |a )?card");
    private static final Pattern GIRISLI = d("giris|oturum|log ?in|sign[- ]?in|\\blog on");

    private static Amac amac(String s, String tutar) {
        return tutar != null || PARALI.matcher(s).find() ? Amac.PARA
                : SIFRELI.matcher(s).find() ? Amac.SIFRE
                : TANITAN.matcher(s).find() ? Amac.TANITMA
                : GIRISLI.matcher(s).find() ? Amac.GIRIS : Amac.DIGER;
    }

    /** Küçük harf ve Türkçe harflerin sade hali; uzunluk değişmez. */
    private static String duzle(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (char c : s.toCharArray()) {
            int i = "İIıŞşĞğÜüÖöÇçÂâÎîÛû\u2019\u00a0".indexOf(c);
            b.append(i >= 0 ? "iiissgguuooccaaiiuu' ".charAt(i) : Character.toLowerCase(c));
        }
        return b.toString();
    }
}
