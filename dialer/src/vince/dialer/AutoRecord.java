package vince.dialer;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.android.incallui.call.CallList;
import com.android.incallui.call.CallRecorder;
import com.android.incallui.call.DialerCall;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/** Starts the Dialer's own call recorder when a call connects. */
public final class AutoRecord {
    private static final String TAG = "VinceAutoRecord";
    private static final String ENABLED = "vince_auto_record";
    private static final String FORMAT = "call_recording_format";
    private static final String FORMAT_AAC = "1";
    private static final int MAX_ATTEMPTS = 4;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Set<DialerCall> stoppedByUser = Collections.newSetFromMap(new WeakHashMap<>());
    private static DialerCall current;
    private static int attemptsLeft;
    private static boolean retryPending;
    /** The running recording was started here, not with the button. */
    private static boolean automatic;

    private AutoRecord() {}

    /** Settings and recorder may run in different processes, so this is read from disk every time. */
    @SuppressWarnings("deprecation")
    private static SharedPreferences prefs(Context context) {
        SharedPreferences prefs = context.createDeviceProtectedStorageContext()
                .getSharedPreferences(context.getPackageName() + "_preferences", Context.MODE_MULTI_PROCESS);
        if (!prefs.contains(ENABLED)) {
            // First run: carry over the keys of the first release and replace the AMR default with AAC once.
            SharedPreferences.Editor editor = prefs.edit().putBoolean(ENABLED, prefs.getBoolean("vince_oto_kayit", true));
            if (!prefs.contains("vince_bicim_secildi")) editor.putString(FORMAT, FORMAT_AAC);
            editor.commit();
        }
        return prefs;
    }

    static boolean isEnabled(Context context) {
        return prefs(context).getBoolean(ENABLED, true);
    }

    static void setEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(ENABLED, enabled).commit();
        CallRecorder recorder = CallRecorder.getInstance();
        if (!enabled && automatic && recorder.isRecording()) recorder.finishRecording();
    }

    /** Called when the call list changes and when the recorder service connects. */
    public static void tryStart(CallRecorder recorder) {
        try {
            DialerCall call = CallList.getInstance().getActiveCall();
            if (call == null) {
                current = null;
                return;
            }
            if (recorder.context == null || recorder.service == null) return;
            if (call != current) {
                current = call;
                attemptsLeft = MAX_ATTEMPTS;
            }
            if (attemptsLeft <= 0 || retryPending || stoppedByUser.contains(call)) return;
            // A failed start leaves isRecording() set without an active recording.
            if (recorder.isRecording() && recorder.getActiveRecording() != null) {
                attemptsLeft = 0;
                return;
            }
            if (!isEnabled(recorder.context) || !recorder.canRecordInCurrentCountry()) return;
            if (recorder.startRecording(call.getNumber(), call.getCreationTimeMillis())) {
                attemptsLeft = 0;
                automatic = true;
                Log.i(TAG, "recording started");
            } else if (--attemptsLeft > 0) {
                // The modem audio path can come up slightly after the call connects.
                retryPending = true;
                MAIN.postDelayed(() -> {
                    retryPending = false;
                    tryStart(recorder);
                }, 1000);
            }
        } catch (RuntimeException e) {
            attemptsLeft = 0;
            Log.e(TAG, "could not start recording", e);
        }
    }

    public static void onStoppedByUser() {
        automatic = false;
        DialerCall call = CallList.getInstance().getActiveCall();
        if (call != null) stoppedByUser.add(call);
    }

    /** Shows a running recording on the button when the call screen reopens. */
    public static void syncButton(CallRecorder.RecordingProgressListener button) {
        try {
            if (CallRecorder.getInstance().getActiveRecording() != null) button.onStartRecording();
        } catch (RuntimeException e) {
            Log.e(TAG, "could not update button", e);
        }
    }

    public static void onLastCallEnded(CallRecorder recorder) {
        try {
            if (recorder.isRecording()) recorder.finishRecording();
        } catch (RuntimeException e) {
            Log.e(TAG, "could not finish recording", e);
        }
        automatic = false;
        current = null;
        recorder.service = null;
    }

    /** The AAC default of 8 kHz and 12 kbit/s is too low for speech. */
    public static void setQuality(MediaRecorder recorder, int format) {
        if (format == 0) return;
        recorder.setAudioSamplingRate(16000);
        recorder.setAudioEncodingBitRate(64000);
    }
}
