package vince.merkez;

import android.content.Context;
import android.content.SharedPreferences;
import android.telephony.TelephonyManager;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Süzgecin ayarları ve son aramaları. Yalnız uygulamanın kendi alanında durur, hiçbir yere gönderilmez. */
final class SuzgecKayit {
    record Satir(long zaman, String no, SuzgecKural.Eylem eylem, String sebep) { }

    private static final int SINIR = 100;
    private static final Map<String, String> ULKELER = Map.ofEntries(Map.entry("tr", "90"), Map.entry("de", "49"),
            Map.entry("at", "43"), Map.entry("ch", "41"), Map.entry("nl", "31"), Map.entry("be", "32"),
            Map.entry("fr", "33"), Map.entry("gb", "44"), Map.entry("se", "46"), Map.entry("dk", "45"),
            Map.entry("no", "47"), Map.entry("az", "994"), Map.entry("bg", "359"), Map.entry("gr", "30"),
            Map.entry("us", "1"), Map.entry("ca", "1"));

    private SuzgecKayit() { }

    private static SharedPreferences p(Context c) { return c.getSharedPreferences("suzgec", Context.MODE_PRIVATE); }

    static String ulke(Context c) {
        try {
            String iso = c.getSystemService(TelephonyManager.class).getSimCountryIso();
            return iso == null || iso.isEmpty() ? "90" : ULKELER.get(iso.toLowerCase(java.util.Locale.ROOT));
        } catch (RuntimeException e) { return "90"; }
    }

    static Map<SuzgecKural.Kural, SuzgecKural.Eylem> kurallar(Context c) {
        Map<SuzgecKural.Kural, SuzgecKural.Eylem> m = new EnumMap<>(SuzgecKural.Kural.class);
        for (SuzgecKural.Kural k : SuzgecKural.Kural.values())
            m.put(k, acik(c, k) ? eylem(c, k) : SuzgecKural.Eylem.GECIR);
        return m;
    }

    static boolean acik(Context c, SuzgecKural.Kural k) { return p(c).getBoolean("acik_" + k, k.basta); }
    static void ac(Context c, SuzgecKural.Kural k, boolean a) { p(c).edit().putBoolean("acik_" + k, a).apply(); }

    static SuzgecKural.Eylem eylem(Context c, SuzgecKural.Kural k) {
        return p(c).getBoolean("red_" + k, false) ? SuzgecKural.Eylem.REDDET : SuzgecKural.Eylem.SUSTUR;
    }
    static void eylem(Context c, SuzgecKural.Kural k, SuzgecKural.Eylem e) {
        p(c).edit().putBoolean("red_" + k, e == SuzgecKural.Eylem.REDDET).apply();
    }

    static Set<String> engel(Context c) { return new TreeSet<>(p(c).getStringSet("engel", Set.of())); }
    static Set<String> izin(Context c) { return new TreeSet<>(p(c).getStringSet("izin", Set.of())); }

    /** Bir numara iki listede birden durmaz; son söylenen geçerlidir. */
    static synchronized void ekle(Context c, String kalip, boolean izinli) {
        Set<String> e = new HashSet<>(engel(c)), i = new HashSet<>(izin(c));
        (izinli ? e : i).remove(kalip);
        (izinli ? i : e).add(kalip);
        p(c).edit().putStringSet("engel", e).putStringSet("izin", i).apply();
    }

    static synchronized void cikar(Context c, String kalip, boolean izinli) {
        Set<String> s = new HashSet<>(izinli ? izin(c) : engel(c));
        s.remove(kalip);
        p(c).edit().putStringSet(izinli ? "izin" : "engel", s).apply();
    }

    static void acilArandi(Context c, long an) { p(c).edit().putLong("acil", an).apply(); }

    static boolean acilSuresinde(Context c, long simdi) {
        long a = p(c).getLong("acil", 0);
        // Saat geri alınmışsa da engelleme yapılmaz.
        return a > 0 && simdi - a <= SuzgecKural.ACIL_SURESI;
    }

    static synchronized List<Satir> sonlar(Context c) {
        List<Satir> l = new ArrayList<>();
        for (String s : p(c).getString("sonlar", "").split("\n")) {
            String[] a = s.split("\\|", 4);
            try {
                if (a.length == 4) l.add(new Satir(Long.parseLong(a[0]), a[1], SuzgecKural.Eylem.valueOf(a[2]), a[3]));
            } catch (IllegalArgumentException e) { /* bozuk satır atlanır */ }
        }
        return l;
    }

    static long sonArama(Context c, String no) {
        for (Satir s : sonlar(c)) if (s.no.equals(no)) return s.zaman;
        return 0;
    }

    static synchronized void yaz(Context c, Satir yeni) {
        List<Satir> l = sonlar(c);
        l.add(0, yeni);
        StringBuilder b = new StringBuilder();
        for (Satir s : l.subList(0, Math.min(SINIR, l.size())))
            b.append(s.zaman).append('|').append(s.no).append('|').append(s.eylem).append('|').append(s.sebep).append('\n');
        p(c).edit().putString("sonlar", b.toString()).apply();
    }

    static synchronized void temizle(Context c) { p(c).edit().remove("sonlar").apply(); }
}
