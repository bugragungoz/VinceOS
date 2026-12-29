package vince.hub;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Extracts a one-time code from SMS text. No Android dependency. */
final class OtpParser {
    enum Purpose {
        MONEY(R.string.otp_money, true), PASSWORD(R.string.otp_password, true), ENROLL(R.string.otp_enroll, true),
        LOGIN(R.string.otp_login, false), OTHER(R.string.otp_other, false);

        final int label;
        /** Harmful if used without reading the message, so never copied automatically. */
        final boolean risky;

        Purpose(int label, boolean risky) { this.label = label; this.risky = risky; }
    }

    final String code, amount;
    final Purpose purpose;

    private OtpParser(String code, String amount, Purpose purpose) {
        this.code = code; this.amount = amount; this.purpose = purpose;
    }

    /** Leaves the code out so it cannot end up in a log. */
    @Override public String toString() { return "OtpParser(" + purpose + ")"; }

    private static final String MONEY = "(?:tl|try|usd|eur|gbp|euro|dolar|lira|krs|\\u20ba|\\$|\\u20ac|\\u00a3)";
    private static final Pattern AMOUNT = re("(?:[\\u20ba$\\u20ac\\u00a3] ?\\d[\\d.,]*|(?<![\\w.,])(?:usd|eur|try|tl) ?\\d[\\d.,]*|(?<![\\w.,])\\d[\\d.,]*(?: \\d{3}(?!\\d))? ?"
            + MONEY + "(?![a-z0-9]))");

    /** Parts that cannot be the code. Matches are blanked at equal length so positions stay valid. */
    private static final Pattern[] NOISE = {
            re("(?:https?://|www\\.)\\S+|\\b[\\w.-]+\\.(?:com|net|org|gov|edu|tr|ly|me|co|app|link|io)(?:\\.tr)?(?:/\\S*)?(?![a-z0-9])"),
            re("\\S+@\\S+\\.\\S+"),
            re("\\btr ?\\d{2}(?: ?[\\dx*]{4}){1,5}(?: ?[\\dx*]{1,2})?(?![a-z0-9])"),
            AMOUNT,
            re("(?<!\\d)\\d{1,2}[./-]\\d{1,2}[./-](?:\\d{4}|\\d{2})(?!\\d)|(?<!\\d)\\d{4}[./-]\\d{2}[./-]\\d{2}(?!\\d)"),
            re("(?<!\\d)\\d{1,2} ?(?:ocak|subat|mart|nisan|mayis|haziran|temmuz|agustos|eylul|ekim|kasim|aralik|jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]* ?(?:\\d{4})?(?!\\d)"),
            re("(?:19|20)\\d{2} (?:yil|sezon|ocak|subat|mart|nisan|mayis|haziran|temmuz|agustos|eylul|ekim|kasim|aralik)\\w*"),
            re("(?<!\\d)\\d{1,2}[:.]\\d{2}(?:[:.]\\d{2})?(?![\\d.,]*\\d)"),
            // Phone numbers: +90 5xx, 05xx, 0850, 0212, (0212), 444 0 123
            re("(?<![\\w-])(?:\\+|00)\\d[\\d ()-]{7,16}\\d|(?<![\\w-])\\(?0 ?\\(?[2-58]\\d{2}\\)?[ -]?\\d{3}[ -]?\\d{2}[ -]?\\d{2}(?!\\d)|(?<![\\w-])444[ -]?\\d[ -]?\\d{3}(?!\\d)|(?<![\\w-])444[ -]?\\d{2}[ -]?\\d{2}(?!\\d)"),
            // Card and account endings
            re("[*x\\u2022.]{2,}[ -]?\\d{3,6}(?!\\d)|(?<!\\d)\\d{4,6}[*x\\u2022]{2,}\\d{0,4}"),
            re("(?<!\\d)\\d{3,6} ?(?:['\\u2019]?(?:ile|la|le)\\b ?)?(?:biten|sonlanan|nolu|no'?lu|numarali|hesab|kart|sube)\\w*"),
            re("(?:sonu|son (?:dort|4|3|2) (?:hane|rakam)\\w*|ending(?: in| with)?|ends (?:in|with)|last (?:4|four)(?: digits)?|biten|kartiniz|card)(?: is)?[ :(]{1,3}\\d{3,4}(?!\\d)"),
            // Anything labelled as a number: order, tracking, reference
            re("\\b(?:siparis|takip|gonderi|kargo|barkod|fatura|abone|abonelik|tesisat|musteri|uye|police|dosya|basvuru|talep|evrak|sozlesme|referans|ref|islem|dekont|provizyon|seri|imei|mersis|tckn|tc|t\\.c\\.|vkn|sicil|bilet|pnr|rezervasyon|randevu|hesap|kart|telefon|order|tracking|shipment|parcel|invoice|reference|booking|account|ticket|case|customer)"
                    + "(?: (?:kimlik|kart|vergi))?(?: ?(?:no|nr|num|numara\\w*|number|id|#))?(?:'?(?:nuz|niz|su|si|lu))?(?: is)?[ .:#]{1,3}[a-z]{0,4}-?\\d[\\d-]{2,}[a-z]{0,3}"),
            re("(?<![\\w-])\\d{4,} ?(?:nolu|no'?lu|numarali|sayili|takip|siparis)\\w*"),
            // Called a code but not one-time
            re("\\b(?:indirim|kampanya|promosyon|promo|kupon|hediye|davet|referans|posta|kargo|teslimat|teslim|iade|takip|urun|stok|musteri|kurum|bayi|swift|hata|ulke|alan|magaza|puan|cekilis|randevu|bilet|rezervasyon|katilim|sube|discount|coupon|voucher|gift|invite|referral|postal|zip|error|country|area|tracking|delivery|pickup|product|store|offer|reward)"
                    + " (?:kod|code|cek|sifre)[a-z]*(?:'[a-z]+)?[ :=-]{0,3}(?:(?:is|ile|olan|:) ?)?[a-z0-9-]{0,14}"),
            re("(?<![\\w-])[a-z0-9]{4,12} (?:indirim|kampanya|promosyon|kupon|hediye|teslimat|iade|kargo|takip|promo|discount|coupon|delivery|tracking) (?:kod|code)[a-z]*"),
            // Instructions to text a short number
            re("(?<![\\w-])\\d{4,5}(?:['\\u2019]?[a-z]{1,3})? ?(?:sms|mesaj|ucretsiz sms|kisa mesaj|gonder|arayin|araya|numara|yazip)\\w*|\\b(?:ret|iptal|stop|red|dur) ?(?:yaz\\w*)?[ ,]*\\d{4,5}|\\b(?:text|call|reply|dial)\\b[a-z ]{0,20}\\d{4,6}"),
            re("\\bb\\d{3}\\b"),
            // Amounts and durations
            re("(?<![\\w-])%? ?\\d[\\d.,]* ?(?:%|dk|dakika|sn|saniye|saat|gun|ay|yil|gb|mb|kb|kwh|km|kg|gr|puan|mil|adet|kisi|taksit|min|minutes?|sec|seconds?|hours?|days?|points?|miles|items?)(?:[a-z]{0,6})(?![a-z0-9])"),
            re("(?<!\\d)\\d{1,3}(?:[.,]\\d{3})+(?:[.,]\\d{1,2})?(?!\\d)|(?<!\\d)\\d+[.,]\\d{1,2}(?!\\d)"),
    };

    private static final Pattern KEYWORD = re("\\b(?:(?:tek kullanimlik|sms|gecici|dogrulama|onay|guvenlik|giris|aktivasyon|islem|3d|3-d)? ?(?:sifre|parola|kod)(?:n?[iu]?[a-z]{0,12})?"
            + "|otp|tan|mtan|pin|passcode|password|one[- ]time (?:code|pin|password)|(?:verification|security|login|sign[- ]?in|confirmation|access|auth(?:entication)?|activation)? ?code)(?![a-z])");
    private static final Pattern DIGITS = Pattern.compile("(?<![\\p{L}\\d*#/+.,-])(?:([a-z]{1,3})-)?(\\d{3}[- ]\\d{3}|\\d{4}[- ]\\d{4}|\\d{4,8})(?!\\d|[\\p{L}*/]|[-.,:]\\d|[- ]\\d{2})");
    private static final Pattern MIXED = Pattern.compile("(?<![\\p{L}\\d*#/+.,-])(?=[A-Z-]*\\d)(?=[\\d-]*[A-Z])[A-Z\\d]{3,8}(?:-[A-Z\\d]{3,4})?(?![\\p{L}\\d*/-])");

    private static Pattern re(String s) { return Pattern.compile(s); }

    /** Null if there is no code or it is ambiguous. */
    static OtpParser parse(String text) {
        if (text == null || text.length() > 1600) return null;
        String original = text.replaceAll("\\s", " "), plain = flatten(original), masked = plain;
        Matcher m = AMOUNT.matcher(plain);
        String amount = m.find() ? original.substring(m.start(), m.end()).trim() : null;
        for (Pattern p : NOISE) {
            StringBuilder b = new StringBuilder(masked);
            for (m = p.matcher(masked); m.find(); ) for (int i = m.start(); i < m.end(); i++) b.setCharAt(i, '_');
            masked = b.toString();
        }

        String best = null;
        int bestScore = 0;
        boolean tie = false;
        for (int pass = 0; pass < 2; pass++) {
            StringBuilder target = new StringBuilder(pass == 0 ? masked : original);
            for (int i = 0; pass == 1 && i < target.length(); i++) if (masked.charAt(i) == '_') target.setCharAt(i, '_');
            for (m = (pass == 0 ? DIGITS : MIXED).matcher(target); m.find(); ) {
                String k = pass == 0 ? m.group(2).replaceAll("[- ]", "") : m.group();
                if (pass == 1 && k.replace("-", "").length() < 4) continue;
                int p = score(masked, m.start(), m.end(), pass == 1);
                // "G-123456" is distinctive but still needs a keyword.
                if (p > 0 && pass == 0 && m.group(1) != null) p += 20;
                if (p == bestScore && p > 0 && !k.equals(best)) tie = true;
                if (p > bestScore) { bestScore = p; best = k; tie = false; }
            }
            if (best != null) break;
        }
        return best == null || tie ? null : new OtpParser(best, amount, classify(plain, amount));
    }

    /** Closeness to a keyword; 0 means not a candidate. */
    private static int score(String s, int from, int to, boolean mixed) {
        int best = 0;
        for (Matcher a = KEYWORD.matcher(s); a.find(); ) {
            int p;
            if (a.end() <= from) {
                String between = s.substring(a.end(), from);
                if (ADJACENT.matcher(between).matches()) p = 100 - between.length();
                else if (mixed || between.length() > 60 || SENTENCE.matcher(between).find()) continue;
                else p = 60 - between.length() / 2 - (between.contains("_") ? 20 : 0);
            } else if (a.start() >= to) {
                String between = s.substring(to, a.start());
                if (BEFORE.matcher(between).matches()) p = 95 - between.length();
                else if (mixed || between.length() > 40 || SENTENCE.matcher(between).find() || between.contains("_")) continue;
                else p = 50 - between.length() / 2;
            } else continue;
            best = Math.max(best, p);
        }
        return best;
    }

    private static final Pattern SENTENCE = re("[.!?;](?: |$)");
    private static final Pattern ADJACENT = re("[a-z']{0,8} ?(?:\\([a-z ]{0,20}\\))? ?(?:is|olan|olarak)? ?[:=>\"'(\\[ -]{0,5}");
    private static final Pattern BEFORE = re("['\\u2019]?[a-z]{0,5}[\"')\\] ]{0,3}[:=-]? ?(?:is|olan|numarali)? ?(?:your|the)? ?(?:[a-z0-9]{1,14} )?");
    private static final Pattern MONEY_WORDS = re("\\b(?:odeme|havale|eft|fast|para (?:gonder|transfer|cek)|transfer|alisveris|harcama|satin al|tahsilat|provizyon|3d secure|3-d|payment|purchase|withdraw|islem (?:sifre|kod|onay|parola|dogrula)|islemi[a-z]* onay)");
    private static final Pattern PASSWORD_WORDS = re("sifre[a-z]* (?:degis|sifirla|yenile|belirle|olustur|unut)|(?:reset|change)[a-z]* (?:your |the )?(?:\\w+ )?(?:password|pin)|(?:password|pin) (?:reset|change)");
    private static final Pattern ENROLL_WORDS = re("(?:cihaz|telefon|kart)[a-z]* (?:ekle|tanit|tanim|eslestir|kayit|aktif)|(?:yeni|new) (?:cihaz|device)|aktivasyon|(?:google|apple) (?:pay|wallet|cuzdan)|(?:limit|talimat|hat tasi|numara tasi|e-?imza|kredi basvuru)|register[a-z]* (?:your |a )?(?:device|phone)|\\badd(?:ing)? (?:your |a )?card");
    private static final Pattern LOGIN_WORDS = re("giris|oturum|log ?in|sign[- ]?in|\\blog on");

    private static Purpose classify(String s, String amount) {
        return amount != null || MONEY_WORDS.matcher(s).find() ? Purpose.MONEY
                : PASSWORD_WORDS.matcher(s).find() ? Purpose.PASSWORD
                : ENROLL_WORDS.matcher(s).find() ? Purpose.ENROLL
                : LOGIN_WORDS.matcher(s).find() ? Purpose.LOGIN : Purpose.OTHER;
    }

    /** Lower case without Turkish accents; the length does not change. */
    private static String flatten(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (char c : s.toCharArray()) {
            int i = "İIıŞşĞğÜüÖöÇçÂâÎîÛû\u2019\u00a0".indexOf(c);
            b.append(i >= 0 ? "iiissgguuooccaaiiuu' ".charAt(i) : Character.toLowerCase(c));
        }
        return b.toString();
    }
}
