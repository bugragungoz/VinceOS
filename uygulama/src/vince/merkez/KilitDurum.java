package vince.merkez;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Hangi kilitli uygulamanın şu an açık sayıldığını tutar. Android'e bağlı değildir; süreler ms. */
final class KilitDurum {
    private static final long ONDE = Long.MAX_VALUE;
    private final Set<String> kilitli = new HashSet<>();
    /** Kilidi açılmış paket: öndeyse ONDE, değilse bırakıldığı an. */
    private final Map<String, Long> acik = new HashMap<>();
    private long sure;

    /** sure 0 ise ekran kapanana kadar, değilse uygulamadan çıktıktan sonra o kadar açık kalır. */
    void ayarla(Set<String> paketler, long sure) {
        kilitli.clear();
        kilitli.addAll(paketler);
        acik.keySet().retainAll(kilitli);
        this.sure = sure;
    }

    void acildi(String paket, long simdi) { if (kilitli.contains(paket)) acik.put(paket, simdi); }

    void ekranKapandi(long simdi) {
        if (sure == 0) acik.clear();
        else onde(new HashSet<>(), simdi);
    }

    void suresiDolan(long simdi) {
        acik.entrySet().removeIf(e -> sure > 0 && e.getValue() != ONDE && simdi - e.getValue() > sure);
    }

    /** Ekranda görünen paketleri bildirir; önce suresiDolan çağrılır. */
    void onde(Set<String> paketler, long simdi) {
        for (Map.Entry<String, Long> e : acik.entrySet()) {
            if (paketler.contains(e.getKey())) e.setValue(ONDE);
            else if (e.getValue() == ONDE) e.setValue(simdi);
        }
    }

    boolean sorulmali(String paket) { return kilitli.contains(paket) && !acik.containsKey(paket); }
}
