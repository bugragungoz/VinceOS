package vince.merkez;

import java.nio.file.*;
import java.util.*;

/** java -cp <sınıflar> vince.merkez.KodBulDeneme ornekler.txt ornekler2.txt */
public class KodBulDeneme {
    public static void main(String[] a) throws Exception {
        int olumlu = 0, olumsuz = 0, hata = 0;
        List<String> satirlar = new ArrayList<>();
        for (String d : a) satirlar.addAll(Files.readAllLines(Paths.get(d)));
        for (String s : satirlar) {
            if (s.isBlank() || s.startsWith("#")) continue;
            String[] p = s.split("\\|", 3);
            KodBul k = KodBul.bul(p[2]);
            boolean iyi = p[0].equals("-") ? k == null : k != null && k.kod.equals(p[0]) && k.amac.name().equals(p[1]);
            if (p[0].equals("-")) olumsuz++; else olumlu++;
            if (!iyi) { hata++; System.out.println("YANLIS beklenen " + p[0] + "/" + p[1] + " cikan " + (k == null ? "-" : k.kod + "/" + k.amac) + " : " + p[2]); }
        }
        String uzun = "kod ".repeat(200) + "1-".repeat(300);
        long t = System.nanoTime();
        KodBul.bul(uzun); KodBul.bul("1 ".repeat(700)); KodBul.bul("a".repeat(1500)); KodBul.bul("kod " + "x".repeat(1500)); KodBul.bul("*.".repeat(700)); KodBul.bul("1.".repeat(700));
        long ms = (System.nanoTime() - t) / 1_000_000;
        if (KodBul.bul(null) != null || KodBul.bul("") != null || ms > 1500) { hata++; System.out.println("YANLIS bos/uzun metin, ms=" + ms); }
        System.out.println(olumlu + " olumlu, " + olumsuz + " olumsuz, " + hata + " hata; zorlayici metinler " + ms + " ms");
        System.exit(hata == 0 ? 0 : 1);
    }
}
