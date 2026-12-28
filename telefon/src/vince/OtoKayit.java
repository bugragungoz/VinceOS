package vince;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.SwitchPreferenceCompat;

import com.android.incallui.call.CallList;
import com.android.incallui.call.CallRecorder;
import com.android.incallui.call.DialerCall;

import java.util.Locale;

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
    /** Bu görüşme için iş bitti: ya başladı ya da kullanıcı durdurdu. Elle durdurulan kayıt geri açılmaz. */
    private static DialerCall bakilan;
    private static int kalan;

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
            if (kalan <= 0) return;
            if (k.isRecording()) { kalan = 0; return; }
            if (!ayarlar(k.context).getBoolean(ACIK, true) || !k.canRecordInCurrentCountry()) return;
            if (k.startRecording(g.getNumber(), g.getCreationTimeMillis())) {
                kalan = 0;
                Log.i(AD, "kayıt başladı");
            } else if (--kalan > 0) {
                // Modem ses yolu görüşme bağlandıktan biraz sonra hazır olabilir.
                ana.postDelayed(() -> dene(k), 1000);
            }
        } catch (RuntimeException e) {
            kalan = 0;
            Log.e(AD, "kayıt başlatılamadı", e);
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
    }
}
