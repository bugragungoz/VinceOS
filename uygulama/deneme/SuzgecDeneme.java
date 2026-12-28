package vince.merkez;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import vince.merkez.SuzgecKural.Arama;
import vince.merkez.SuzgecKural.Eylem;
import vince.merkez.SuzgecKural.Kural;

public class SuzgecDeneme {
    private static int gecen, kalan;
    private static final long T = 1_800_000_000_000L;

    private static void esit(String ad, Object beklenen, Object cikan) {
        if (Objects.equals(beklenen, cikan)) { gecen++; return; }
        kalan++;
        System.out.println("HATA " + ad + ": beklenen " + beklenen + ", çıkan " + cikan);
    }

    private static Eylem sor(String ham, Map<Kural, Eylem> k, List<String> engel, List<String> izin) {
        String no = SuzgecKural.duzelt(ham, "90");
        return SuzgecKural.karar(new Arama(no, no.isEmpty(), false, false, false, T, 0), k, engel, izin, "90").eylem();
    }

    private static Eylem sor(Arama a, Map<Kural, Eylem> k) {
        return SuzgecKural.karar(a, k, List.of("+905321234567"), List.of(), "90").eylem();
    }

    public static void main(String[] x) {
        for (String s : new String[]{"+905321234567", "00905321234567", "905321234567", "05321234567", "5321234567",
                "+90 (0) 532 123 45 67", "0532-123-45-67", "05321234567,,12"})
            esit("yazım " + s, "+905321234567", SuzgecKural.duzelt(s, "90"));
        for (String s : new String[]{"4441234", "04441234", "+904441234", "904441234", "00904441234"})
            esit("444 " + s, "+904441234", SuzgecKural.duzelt(s, "90"));
        esit("kısa", "112", SuzgecKural.duzelt("112", "90"));
        esit("yurt dışı 00", "+491701234567", SuzgecKural.duzelt("00491701234567", "90"));
        esit("yurt dışı artısız", "+491701234567", SuzgecKural.duzelt("491701234567", "90"));
        esit("Alman SIM yerel", "+491701234567", SuzgecKural.duzelt("01701234567", "49"));
        for (String s : new String[]{null, "", "+", "0", "00", "abc"}) esit("boş " + s, "", SuzgecKural.duzelt(s, "90"));

        for (String s : new String[]{"0850*", "850*", "+90850*", "90850*", "0090850*", " 0850 * "})
            esit("kalıp " + s, "+90850*", SuzgecKural.kalip(s, "90"));
        esit("kalıp 444", "+90444*", SuzgecKural.kalip("444*", "90"));
        esit("kalıp yurt dışı", "+49*", SuzgecKural.kalip("+49*", "90"));
        esit("kalıp tam", "+905321234567", SuzgecKural.kalip("0532 123 45 67", "90"));
        for (String s : new String[]{null, "", "*", "0*", "05*", "+*", "+9*", "+90*", "9*", "08*50", "abc", "112", "0850*|x"})
            esit("geçersiz kalıp " + s, null, SuzgecKural.kalip(s, "90"));

        Map<Kural, Eylem> liste = Map.of(Kural.LISTE, Eylem.REDDET);
        esit("tam eşleşme", Eylem.REDDET, sor("05321234567", liste, List.of("+905321234567"), List.of()));
        esit("başka numara", Eylem.GECIR, sor("05321234568", liste, List.of("+905321234567"), List.of()));
        esit("ön ek", Eylem.REDDET, sor("+908501112233", liste, List.of("+90850*"), List.of()));
        esit("ön ek dışı", Eylem.GECIR, sor("02121112233", liste, List.of("+90850*"), List.of()));
        esit("izin ön eki ezer", Eylem.GECIR, sor("08501112233", liste, List.of("+90850*"), List.of("+908501112233")));
        esit("kural kapalı", Eylem.GECIR, sor("05321234567", Map.of(), List.of("+905321234567"), List.of()));

        Map<Kural, Eylem> ticari = Map.of(Kural.TICARI, Eylem.SUSTUR), dis = Map.of(Kural.YURTDISI, Eylem.SUSTUR);
        esit("0850", Eylem.SUSTUR, sor("08501112233", ticari, List.of(), List.of()));
        esit("444", Eylem.SUSTUR, sor("4441234", ticari, List.of(), List.of()));
        esit("0212 444", Eylem.GECIR, sor("02124441234", ticari, List.of(), List.of()));
        esit("yurt dışı", Eylem.SUSTUR, sor("+491701234567", dis, List.of(), List.of()));
        esit("yurt içi", Eylem.GECIR, sor("05321234567", dis, List.of(), List.of()));
        esit("kısa numara yurt içi", Eylem.GECIR, sor("5555", dis, List.of(), List.of()));
        esit("Alman SIM'de Alman numara", false, SuzgecKural.yurtDisi("+491701234567", "49"));
        esit("Alman SIM'de Türk numara", false, SuzgecKural.yurtDisi("+905321234567", "49"));
        esit("ülke bilinmiyor", Eylem.GECIR, SuzgecKural.karar(new Arama("+491701234567", false, false, false, false, T, 0),
                dis, List.of(), List.of(), null).eylem());

        Map<Kural, Eylem> hepsi = new java.util.EnumMap<>(Kural.class);
        for (Kural k : Kural.values()) hepsi.put(k, Eylem.REDDET);
        String no = "+905321234567";
        esit("hepsi açık", Eylem.REDDET, sor(new Arama(no, false, false, false, false, T, 0), hepsi));
        esit("rehber", Eylem.GECIR, sor(new Arama(no, false, true, false, true, T, 0), hepsi));
        esit("acil süre", Eylem.GECIR, sor(new Arama(no, false, false, true, false, T, 0), hepsi));
        esit("acil süre gizli", Eylem.GECIR, sor(new Arama("", true, false, true, false, T, 0), hepsi));
        esit("112 arıyor", Eylem.GECIR, sor(new Arama("112", false, false, false, false, T, 0), hepsi));
        esit("+90112 arıyor", Eylem.GECIR, sor(new Arama("+90112", false, false, false, false, T, 0), hepsi));
        esit("engelli numara tekrar arasa da geçmez", Eylem.REDDET, sor(new Arama(no, false, false, false, false, T, T - 60_000), hepsi));
        hepsi.put(Kural.LISTE, Eylem.GECIR);
        esit("tekrar 1 dk", Eylem.GECIR, sor(new Arama(no, false, false, false, false, T, T - 60_000), hepsi));
        esit("tekrar tam 3 dk", Eylem.GECIR, sor(new Arama(no, false, false, false, false, T, T - 180_000), hepsi));
        esit("tekrar 3 dk aştı", Eylem.REDDET, sor(new Arama(no, false, false, false, false, T, T - 180_001), hepsi));
        esit("saat geri alındı", Eylem.REDDET, sor(new Arama(no, false, false, false, false, T, T + 5_000), hepsi));

        Map<Kural, Eylem> gizli = Map.of(Kural.GIZLI, Eylem.SUSTUR), kayitsiz = Map.of(Kural.KAYITSIZ, Eylem.SUSTUR);
        esit("gizli", Eylem.SUSTUR, sor(new Arama("", true, false, false, false, T, 0), gizli));
        esit("gizli, kural kapalı", Eylem.GECIR, sor(new Arama("", true, false, false, false, T, 0), kayitsiz));
        esit("rehber dışı", Eylem.SUSTUR, sor(new Arama(no, false, false, false, false, T, 0), kayitsiz));
        esit("STIR başarısız", Eylem.SUSTUR, sor(new Arama(no, false, false, false, true, T, 0), Map.of(Kural.SAHTE, Eylem.SUSTUR)));
        esit("en ağır eylem", Eylem.REDDET, sor(new Arama(no, false, false, false, false, T, 0),
                Map.of(Kural.LISTE, Eylem.SUSTUR, Kural.KAYITSIZ, Eylem.REDDET)));
        esit("varsayılan yabancıyı geçirir", Eylem.GECIR, sor("+491701234567", SuzgecKural.varsayilan(), List.of(), List.of()));
        esit("varsayılan 0850 geçirir", Eylem.GECIR, sor("08501112233", SuzgecKural.varsayilan(), List.of(), List.of()));
        esit("varsayılan liste susturur", Eylem.SUSTUR, sor(no, SuzgecKural.varsayilan(), List.of(no), List.of()));

        System.out.println(gecen + " geçti, " + kalan + " kaldı");
        if (kalan > 0) System.exit(1);
    }
}
