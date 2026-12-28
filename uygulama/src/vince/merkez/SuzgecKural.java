package vince.merkez;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/** Arama süzgecinin kararı. Android'e bağlı değildir; deneme/SuzgecDeneme.java ile bilgisayarda sınanır. */
final class SuzgecKural {
    enum Eylem { GECIR, SUSTUR, REDDET }

    enum Kural {
        LISTE("Engel listem", "Aşağıdaki listeye eklediğin numaralar ve ön ekler.", true),
        GIZLI("Gizli numaralar", "Numarası gizlenen veya şebekenin iletmediği aramalar.", false),
        TICARI("0850 ve 444 hatları", "Tanıtım aramalarında sık görülür; banka, kargo ve hastaneler de bu hatlardan arar.", false),
        YURTDISI("Yurt dışı numaralar", "Ülke kodu Türkiye'nin veya SIM kartının ülkesinin kodu olmayanlar.", false),
        KAYITSIZ("Rehberde olmayanlar", "Rehberinde bulunmayan bütün numaralar. Kurye ve hastane aramaları da buna takılır.", false),
        SAHTE("Doğrulanamayan numaralar", "Şebekenin sahte diye işaretledikleri (STIR). Operatör desteklemiyorsa etkisizdir.", false);

        final String ad, aciklama;
        final boolean basta;
        Kural(String ad, String aciklama, boolean basta) { this.ad = ad; this.aciklama = aciklama; this.basta = basta; }
    }

    record Karar(Eylem eylem, String sebep) { }

    /** no: duzelt() çıktısı, numara yoksa boş. oncekiArama: aynı numaranın son araması, yoksa 0. */
    record Arama(String no, boolean gizli, boolean rehberde, boolean acil, boolean sahte, long simdi, long oncekiArama) { }

    static final long TEKRAR_SURESI = 3 * 60_000L;
    static final long ACIL_SURESI = 48 * 3_600_000L;
    private static final String TR = "90";
    private static final String[] TICARI = {"+90850", "+90444"};
    private static final Set<String> ACIL = Set.of("112", "110", "122", "155", "156", "158", "177", "911");

    private SuzgecKural() { }

    /** ulke: SIM'in ülke kodu ("90"); bilinmiyorsa null, o zaman yurt dışı kuralı uygulanmaz. */
    static Karar karar(Arama a, Map<Kural, Eylem> kurallar, Collection<String> engel, Collection<String> izin, String ulke) {
        if (a.acil || acilNumara(a.no)) return gecir("Acil çağrı");
        if (!a.no.isEmpty() && izin.contains(a.no)) return gecir("İzin verdiğin numara");
        if (a.rehberde) return gecir("Rehberde kayıtlı");
        long gecen = a.simdi - a.oncekiArama;
        // Elle engellenen numara ısrarla ararsa da geçmez.
        boolean engelli = kurallar.getOrDefault(Kural.LISTE, Eylem.GECIR) != Eylem.GECIR && !a.gizli && takildi(Kural.LISTE, a, engel, ulke);
        if (!engelli && !a.no.isEmpty() && a.oncekiArama > 0 && gecen >= 0 && gecen <= TEKRAR_SURESI) return gecir("3 dakika içinde yeniden aradı");
        // Birden çok kurala takılan aramada en ağır eylem geçerlidir.
        Karar k = gecir("Kurala takılmadı");
        for (Kural r : Kural.values()) {
            Eylem e = kurallar.getOrDefault(r, Eylem.GECIR);
            if (e.compareTo(k.eylem) > 0 && takildi(r, a, engel, ulke)) k = new Karar(e, r.ad);
        }
        return k;
    }

    private static Karar gecir(String sebep) { return new Karar(Eylem.GECIR, sebep); }

    private static boolean takildi(Kural r, Arama a, Collection<String> engel, String ulke) {
        boolean gizli = a.gizli || a.no.isEmpty();
        if (r == Kural.GIZLI) return gizli;
        if (r == Kural.SAHTE) return a.sahte;
        if (gizli) return false;
        return switch (r) {
            case LISTE -> engel.stream().anyMatch(k -> uyar(k, a.no));
            case TICARI -> ticari(a.no);
            case YURTDISI -> ulke != null && yurtDisi(a.no, ulke);
            default -> true; // KAYITSIZ: rehberdekiler yukarıda geçti
        };
    }

    static boolean acilNumara(String no) {
        return ACIL.contains(no.startsWith("+90") ? no.substring(3) : no);
    }

    static boolean ticari(String no) {
        for (String t : TICARI) if (no.startsWith(t)) return true;
        return false;
    }

    static boolean yurtDisi(String no, String ulke) {
        return no.startsWith("+") && !no.startsWith("+" + TR) && !no.startsWith("+" + ulke);
    }

    /** Her yazımı tek biçime getirir: +90532..., 0090532..., 90532..., 0532..., 532... -> +90532... */
    static String duzelt(String ham, String ulke) {
        String s = rakamlar(ham);
        if (s.startsWith("+")) return s.length() == 1 ? "" : sifirsiz(s);
        if (s.startsWith("00")) return s.length() == 2 ? "" : sifirsiz("+" + s.substring(2));
        String u = ulke == null ? TR : ulke;
        if (s.startsWith("0")) return s.length() == 1 ? "" : "+" + u + s.substring(1);
        if (s.length() < 7) return s; // 112 gibi kısa numara
        if (u.equals(TR)) {
            if (s.length() == 12 && s.startsWith(TR) || s.length() == 9 && s.startsWith("90444")) return "+" + s;
            if (s.length() == 10 || s.length() == 7 && s.startsWith("444")) return "+90" + s;
            // Bazı şebekeler yurt dışı numarayı başında + olmadan iletir.
            return s.length() > 10 ? "+" + s : s;
        }
        return "+" + (s.length() > 10 && s.startsWith(u) ? s : u + s);
    }

    /** +90 (0) 532 ... yazımındaki fazladan sıfırı atar. */
    private static String sifirsiz(String s) { return s.startsWith("+900") ? "+90" + s.substring(4) : s; }

    private static String rakamlar(String ham) {
        StringBuilder b = new StringBuilder();
        if (ham != null) for (char c : ham.toCharArray()) {
            if (c == ',' || c == ';') break; // sonradan çevrilen ek rakamlar
            int r = Character.digit(c, 10);
            if (r >= 0) b.append(r); else if (c == '+' && b.length() == 0) b.append('+');
        }
        return b.toString();
    }

    /** Kullanıcının yazdığını listeye yazılacak biçime getirir; geçersiz veya fazla genişse null. */
    static String kalip(String yazilan, String ulke) {
        String y = yazilan == null ? "" : yazilan.trim();
        if (!y.matches("[+0-9 ()./-]+\\*?")) return null;
        if (!y.endsWith("*")) {
            String no = duzelt(y, ulke);
            return no.length() < 3 || acilNumara(no) ? null : no;
        }
        String s = rakamlar(y), u = ulke == null ? TR : ulke;
        if (s.startsWith("00")) s = "+" + s.substring(2);
        else if (s.startsWith("0")) s = "+" + u + s.substring(1);
        else if (!s.startsWith("+")) s = "+" + (s.startsWith(u) && s.length() >= u.length() + 3 ? "" : u) + s;
        s = sifirsiz(s);
        // "0*", "05*" veya "+9*" neredeyse herkesi engellerdi.
        for (String ev : new String[]{"+" + TR, "+" + u})
            if (ev.startsWith(s) || s.startsWith(ev) && s.length() < ev.length() + 3) return null;
        return s + "*";
    }

    static boolean uyar(String kalip, String no) {
        if (no.isEmpty()) return false;
        return kalip.endsWith("*") ? no.startsWith(kalip.substring(0, kalip.length() - 1)) : kalip.equals(no);
    }

    /** Ekranda okunacak biçim: +90532... -> 0532..., +90444xxxx -> 444xxxx */
    static String goster(String no) {
        if (no.isEmpty()) return "Gizli numara";
        if (!no.startsWith("+90")) return no;
        String s = no.substring(3);
        return s.startsWith("444") ? s : "0" + s;
    }

    static Map<Kural, Eylem> varsayilan() {
        Map<Kural, Eylem> m = new EnumMap<>(Kural.class);
        for (Kural k : Kural.values()) m.put(k, k.basta ? Eylem.SUSTUR : Eylem.GECIR);
        return m;
    }
}
