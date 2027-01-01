package vince.dialer;

import android.Manifest;
import android.content.ContentUris;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.provider.MediaStore;
import android.util.Log;

import com.android.dialer.callrecord.CallRecording;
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
    /** Left free for the phone. A recording that hits a full disk cannot be ended and is lost. */
    private static final long RESERVE = 100L << 20;
    private static final long SMALLEST = 1L << 20;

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
            // The Dialer ends a recording when any call with its number ends: one party leaves a conference,
            // or a hidden caller gives up while another one is on the line. Then this starts the next file.
            if (attemptsLeft <= 0 || retryPending || recorder.getActiveRecording() != null || isStoppedByUser(call)) return;
            if (!isEnabled(recorder.context) || !recorder.canRecordInCurrentCountry()) return;
            if (room() < SMALLEST) {
                attemptsLeft = 0;
                Hub.toast(recorder.context, Hub.text("Storage is full, the call is not recorded", "Depolama dolu, arama kaydedilmiyor"));
                return;
            }
            // Without the permission one try is enough to show the Dialer's message.
            boolean allowed = recorder.context.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                    == PackageManager.PERMISSION_GRANTED;
            attemptsLeft = allowed ? attemptsLeft - 1 : 0;
            if (recorder.startRecording(call.getNumber(), call.getCreationTimeMillis())) {
                attemptsLeft = MAX_ATTEMPTS;
                automatic = true;
                Log.i(TAG, "recording started");
            } else if (attemptsLeft > 0) {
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
        if (call == null) return;
        stoppedByUser.add(call);
        // One of them may stay on the line alone.
        for (String id : call.getChildCallIds()) {
            DialerCall child = CallList.getInstance().getCallById(id);
            if (child != null) stoppedByUser.add(child);
        }
    }

    /** A conference is a call of its own, so it counts as stopped if one of its calls was. */
    private static boolean isStoppedByUser(DialerCall call) {
        if (stoppedByUser.contains(call)) return true;
        for (String id : call.getChildCallIds()) {
            if (stoppedByUser.contains(CallList.getInstance().getCallById(id))) return true;
        }
        return false;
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
        MAIN.removeCallbacksAndMessages(null);
        retryPending = false;
        automatic = false;
        current = null;
        recorder.service = null;
    }

    /** Ends a recording. Nothing here may throw: it runs when the user hangs up. */
    public static void finish(Context context, MediaRecorder recorder, CallRecording recording) {
        boolean ended = stop(recorder);
        // Null if the start failed halfway.
        if (recording == null) return;
        Uri file = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, recording.mediaId);
        try {
            // A file that was not ended cannot be played.
            if (ended) context.getContentResolver().update(file, CallRecording.generateCompletedValues(), null, null);
            else context.getContentResolver().delete(file, null, null);
        } catch (RuntimeException e) {
            Log.e(TAG, "could not complete the entry", e);
        }
    }

    /** stop() fails after a full disk or a call without sound; the microphone must be free anyway. */
    static boolean stop(MediaRecorder recorder) {
        try {
            recorder.stop();
            return true;
        } catch (RuntimeException e) {
            Log.e(TAG, "could not end the file", e);
            return false;
        } finally {
            recorder.release();
        }
    }

    /** Bytes that may still be written. */
    static long room() {
        return new StatFs(Environment.getExternalStorageDirectory().getPath()).getAvailableBytes() - RESERVE;
    }

    /** Android ends the file properly at its largest size. */
    private static void limitSize(Context context, MediaRecorder recorder) {
        recorder.setMaxFileSize(Math.max(room(), SMALLEST));
        recorder.setOnInfoListener((r, what, extra) -> {
            // The recorder waits with the finished file until the call ends, so no second one is started.
            if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED)
                Hub.toast(context, Hub.text("Storage is full, recording has stopped", "Depolama dolu, arama kaydı durdu"));
        });
    }

    /** Called by the recorder service, which has a process of its own, while it sets the recorder up. The AAC default of 8 kHz and 12 kbit/s is too low for speech. */
    public static void setQuality(Context context, MediaRecorder recorder, int format) {
        limitSize(context, recorder);
        if (format == 0) return;
        recorder.setAudioSamplingRate(16000);
        recorder.setAudioEncodingBitRate(64000);
    }
}
