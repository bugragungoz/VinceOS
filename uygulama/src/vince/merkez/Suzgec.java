package vince.merkez;

import android.Manifest;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.ContactsContract.PhoneLookup;
import android.telecom.Call;
import android.telecom.CallScreeningService;
import android.telecom.Connection;
import android.telecom.TelecomManager;
import android.telephony.TelephonyManager;
import android.util.Log;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** Gelen aramayı telefonun içinde, ağ kullanmadan süzer. Her hatada ve gecikmede arama geçer. */
public class Suzgec extends CallScreeningService {
    private static final long SURE = 3000; // Sistem 5 saniye bekler.
    private static final ExecutorService IS = Executors.newCachedThreadPool();
    private final Handler ana = new Handler(Looper.getMainLooper());

    @Override public void onScreenCall(Call.Details d) {
        if (d.getCallDirection() == Call.Details.DIRECTION_OUTGOING) { gideni(d); return; }
        AtomicBoolean yanitlandi = new AtomicBoolean();
        Runnable gecir = () -> yanitla(d, SuzgecKural.Eylem.GECIR, yanitlandi);
        ana.postDelayed(gecir, SURE);
        try {
            IS.execute(() -> {
                try {
                    long simdi = System.currentTimeMillis();
                    String no = SuzgecKural.duzelt(numara(d), SuzgecKayit.ulke(this));
                    SuzgecKural.Karar k = karar(d, no, simdi);
                    if (yanitla(d, k.eylem(), yanitlandi))
                        SuzgecKayit.yaz(this, new SuzgecKayit.Satir(simdi, no, k.eylem(), k.sebep()));
                } catch (Throwable t) {
                    Log.w("Suzgec", "Karar verilemedi, arama geçirildi: " + t.getClass().getSimpleName());
                    gecir.run();
                } finally { ana.removeCallbacks(gecir); }
            });
        } catch (RuntimeException e) { gecir.run(); }
    }

    private SuzgecKural.Karar karar(Call.Details d, String no, long simdi) {
        boolean acil = SuzgecKayit.acilSuresinde(this, simdi) || acilNumara(numara(d));
        return SuzgecKural.karar(new SuzgecKural.Arama(no,
                        d.getHandlePresentation() != TelecomManager.PRESENTATION_ALLOWED, rehberde(numara(d)), acil,
                        d.getCallerNumberVerificationStatus() == Connection.VERIFICATION_STATUS_FAILED,
                        simdi, no.isEmpty() ? 0 : SuzgecKayit.sonArama(this, no)),
                SuzgecKayit.kurallar(this), SuzgecKayit.engel(this), SuzgecKayit.izin(this), SuzgecKayit.ulke(this));
    }

    private boolean yanitla(Call.Details d, SuzgecKural.Eylem e, AtomicBoolean yanitlandi) {
        if (!yanitlandi.compareAndSet(false, true)) return false;
        CallResponse.Builder y = new CallResponse.Builder();
        if (e == SuzgecKural.Eylem.SUSTUR) y.setSilenceCall(true);
        // Reddedilen arama kayıtlarda "engellendi" diye görünür, bildirim çıkarmaz.
        if (e == SuzgecKural.Eylem.REDDET) y.setDisallowCall(true).setRejectCall(true).setSkipNotification(true);
        respondToCall(d, y.build());
        return true;
    }

    /** 112 arandıysa geri arama her numaradan gelebilir; bir süre hiçbir arama engellenmez. */
    private void gideni(Call.Details d) {
        try {
            if (acilNumara(numara(d))) SuzgecKayit.acilArandi(this, System.currentTimeMillis());
        } catch (RuntimeException e) { Log.w("Suzgec", "Giden arama okunamadı"); }
    }

    private static String numara(Call.Details d) {
        Uri u = d.getHandle();
        String s = u == null ? null : u.getSchemeSpecificPart();
        return s == null ? "" : s;
    }

    private boolean acilNumara(String no) {
        if (no.isEmpty()) return false;
        if (SuzgecKural.acilNumara(no)) return true;
        try { return getSystemService(TelephonyManager.class).isEmergencyNumber(no); }
        catch (RuntimeException e) { return false; }
    }

    /**
     * READ_CONTACTS izni yoksa Telecom rehberdeki numaraları bu servise hiç sormaz
     * (CallScreeningServiceFilter.startFilterLookup); gelen her numara rehber dışıdır ve izin istemek gerekmez.
     * İzin başka bir özellik için verilmişse rehberdekiler de gelir, o zaman burada bakılır.
     */
    private boolean rehberde(String no) {
        if (no.isEmpty() || checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return false;
        try (Cursor c = getContentResolver().query(Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(no)),
                new String[]{PhoneLookup._ID}, null, null, null)) {
            if (c == null) throw new IllegalStateException("rehber okunamadı");
            return c.moveToFirst();
        }
    }
}
