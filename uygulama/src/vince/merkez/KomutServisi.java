package vince.merkez;

import android.content.ClipDescription;

/** Shizuku'nun shell (ya da root) yetkisiyle başlattığı süreçte çalışır. */
public class KomutServisi extends IKomut.Stub {
    private static final String PANO = "android.content.IClipboard", BEN = "com.android.shell";
    private volatile String izlenen;

    /** Uygulama ölürse de çağrılır; kod panoda kalmasın diye beklemeden silinir. */
    @Override public void destroy() {
        String e = izlenen;
        try { if (e != null && bizim(e)) sil(); } catch (Throwable ignored) { }
        System.exit(0);
    }

    @Override public String calistir(String komut) { return Yetki.surec("timeout", "60", "sh", "-c", komut); }

    /**
     * Süre dolunca panoyu siler; araya başka bir kopyalama girerse dokunmaz. Odağı olmayan uygulama panonun
     * kime ait olduğunu göremez, shell görebilir. İçerik okunmaz, yalnız etikete bakılır.
     */
    @Override public boolean panoyuIzle(String etiket, int saniye) {
        try {
            if (!bizim(etiket)) return true;
        } catch (Throwable t) { return false; }
        izlenen = etiket;
        new Thread(() -> {
            try {
                for (int g = 0; g < saniye; g += 5) {
                    Thread.sleep(5000);
                    if (!etiket.equals(izlenen)) return;
                    if (!bizim(etiket)) { izlenen = null; return; }
                }
                sil();
                izlenen = null;
            } catch (Throwable ignored) { }
        }).start();
        return true;
    }

    /** Telefon kilitliyken açıklama null döner; kilitliyken kopyalama yapılamadığından son bilinen durum geçerlidir. */
    private static boolean bizim(String etiket) throws Exception {
        ClipDescription d = (ClipDescription) cagir("getPrimaryClipDescription");
        return d == null || etiket.contentEquals(d.getLabel() == null ? "" : d.getLabel());
    }

    private static void sil() throws Exception { cagir("clearPrimaryClip"); }

    private static Object cagir(String ad) throws Exception {
        Object b = Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "clipboard");
        Object p = Class.forName(PANO + "$Stub").getMethod("asInterface", android.os.IBinder.class).invoke(null, b);
        return Class.forName(PANO).getMethod(ad, String.class, String.class, int.class, int.class).invoke(p, BEN, null, 0, 0);
    }
}
