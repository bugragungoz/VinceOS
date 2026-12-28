package vince.merkez;

/** Shizuku'nun shell (ya da root) yetkisiyle başlattığı süreçte çalışır. */
public class KomutServisi extends IKomut.Stub {
    @Override public void destroy() { System.exit(0); }

    @Override public String calistir(String komut) { return Yetki.surec("timeout", "60", "sh", "-c", komut); }
}
