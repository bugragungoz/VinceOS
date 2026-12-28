package vince;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.SwitchPreferenceCompat;

import com.android.incallui.call.CallList;
import com.android.incallui.call.CallRecorder;
import com.android.incallui.call.DialerCall;

import java.util.Collections;
import java.util.Locale;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Lineage Telefon uygulamasının kendi kaydedicisini görüşme bağlanınca kendiliğinden başlatır.
 * Yalnız kayıt yolunu kullanır; görüşmeye ses çalan ya da karşıya bir şey gönderen kod yoktur.
 */
public final class OtoKayit {
    private static final String AD = "VinceOtoKayit";
    private static final String ACIK = "vince_oto_kayit";
    private static final String BICIM = "call_recording_format";
    private static final String SECILDI = "vince_bicim_secildi";
    private static final int DENEME = 4;

    private static final Handler ana = new Handler(Looper.getMainLooper());
    private static DialerCall bakilan;
    private static int kalan;
    private static boolean bekliyor;
    /** Kaydı elle durdurulan görüşmeler. Bekletip dönünce de kayıt geri açılmaz. */
    private static final Set<DialerCall> elle = Collections.newSetFromMap(new WeakHashMap<>());

    private OtoKayit() {}

    /** Uygulamanın ayar dosyası. Ayar ekranı ve kaydedici ayrı süreçlerde olabilir, bu yüzden her seferinde diskten okunur. */
    @SuppressWarnings("deprecation")
    private static SharedPreferences ayarlar(Context c) {
        SharedPreferences a = c.createDeviceProtectedStorageContext()
                .getSharedPreferences(c.getPackageName() + "_preferences", Context.MODE_MULTI_PROCESS);
        // AMR yerine AAC: her uygulamada açılır ve ses kalitesi daha iyidir. Uygulama AMR'yi kendiliğinden
        // yazdığı için bir kez değiştirilir; sonra kullanıcının seçimi kalır.
        if (!a.contains(SECILDI)) a.edit().putString(BICIM, "1").putBoolean(SECILDI, true).commit();
        return a;
    }

    /** Görüşme listesi değiştiğinde ve kayıt servisi bağlandığında çağrılır. */
    public static void dene(CallRecorder k) {
        try {
            DialerCall g = CallList.getInstance().getActiveCall();
            if (g == null) { bakilan = null; return; }
            if (k.context == null || k.service == null) return;
            if (g != bakilan) { bakilan = g; kalan = DENEME; }
            // Liste sık değişir; bekleyen deneme varken yeni deneme hakkı harcanmaz.
            if (kalan <= 0 || bekliyor || elle.contains(g)) return;
            // Yarım kalan başlatma isRecording'i açık bırakır ama kayıt bilgisi olmaz; servis onu yeni başlatmada temizler.
            if (k.isRecording() && k.getActiveRecording() != null) { kalan = 0; return; }
            if (!ayarlar(k.context).getBoolean(ACIK, true) || !k.canRecordInCurrentCountry()) return;
            if (k.startRecording(g.getNumber(), g.getCreationTimeMillis())) {
                kalan = 0;
                Log.i(AD, "kayıt başladı");
            } else if (--kalan > 0) {
                // Modem ses yolu görüşme bağlandıktan biraz sonra hazır olabilir.
                bekliyor = true;
                ana.postDelayed(() -> { bekliyor = false; dene(k); }, 1000);
            }
        } catch (RuntimeException e) {
            kalan = 0;
            Log.e(AD, "kayıt başlatılamadı", e);
        }
    }

    /** Kullanıcı görüşme ekranında kaydı durdurdu. */
    public static void elleDurdu() {
        DialerCall g = CallList.getInstance().getActiveCall();
        if (g != null) elle.add(g);
    }

    /** Görüşme ekranı yeniden açıldı: süren kayıt düğmede görünsün, yoksa kayıt oradan durdurulamaz. */
    public static void ekranHazir(CallRecorder.RecordingProgressListener dugme) {
        try {
            if (CallRecorder.getInstance().getActiveRecording() != null) dugme.onStartRecording();
        } catch (RuntimeException e) {
            Log.e(AD, "düğme güncellenemedi", e);
        }
    }

    /** Son görüşme bitti: açık kalan kaydı kapatır, ölü servise bağlı kalmayı önler. */
    public static void bitti(CallRecorder k) {
        try {
            if (k.isRecording()) k.finishRecording();
        } catch (RuntimeException e) {
            Log.e(AD, "kayıt kapatılamadı", e);
        }
        bakilan = null;
        k.service = null;
    }

    /** AAC'nin varsayılanı 8 kHz ve 12 kbit/sn; görüşme sesi için yükseltilir. */
    public static void kalite(MediaRecorder m, int bicim) {
        if (bicim == 0) return;
        m.setAudioSamplingRate(16000);
        m.setAudioEncodingBitRate(64000);
    }

    public static void ayarEkle(PreferenceFragmentCompat f) {
        Context c = f.getContext();
        boolean tr = "tr".equals(Locale.getDefault().getLanguage());
        SharedPreferences a = ayarlar(c);
        SwitchPreferenceCompat s = new SwitchPreferenceCompat(c, null);
        s.setTitle(tr ? "Görüşmeleri otomatik kaydet" : "Record calls automatically");
        s.setSummary(tr ? "Karşı tarafa ses ya da bildirim gitmez" : "The other party gets no sound or notice");
        s.setIconSpaceReserved(false);
        s.setChecked(a.getBoolean(ACIK, true));
        s.setOnPreferenceChangeListener((p, yeni) -> {
            a.edit().putBoolean(ACIK, (Boolean) yeni).commit();
            CallRecorder r = CallRecorder.getInstance();
            if (!(Boolean) yeni && r.isRecording()) r.finishRecording();
            return true;
        });
        f.getPreferenceScreen().addPreference(s);

        Preference k = new Preference(c);
        k.setTitle(tr ? "Görüşme kayıtları" : "Call recordings");
        k.setIconSpaceReserved(false);
        k.setIntent(new Intent(Intent.ACTION_VIEW).setPackage("com.android.documentsui").setDataAndType(
                Uri.parse("content://com.android.externalstorage.documents/document/primary%3ARecordings%2FCall%20recordings"),
                "vnd.android.document/directory"));
        f.getPreferenceScreen().addPreference(k);

        Intent i = new Intent("vince.merkez.ARAMA_SUZGECI").setPackage("vince.merkez");
        Preference e = new Preference(c);
        e.setTitle(tr ? "İstenmeyen aramalar" : "Unwanted calls");
        e.setSummary(tr ? "Susturma ve engelleme kuralları" : "Rules to silence or block calls");
        e.setIconSpaceReserved(false);
        e.setOnPreferenceClickListener(p -> {
            try {
                c.startActivity(i);
            } catch (android.content.ActivityNotFoundException x) {
                Toast.makeText(c, tr ? "Vince uygulaması kurulu değil" : "Vince app is not installed", Toast.LENGTH_LONG).show();
            }
            return true;
        });
        f.getPreferenceScreen().addPreference(e);
    }
}
