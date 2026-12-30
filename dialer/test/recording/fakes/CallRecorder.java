package com.android.incallui.call;
import android.content.Context;
import com.android.dialer.callrecord.CallRecording;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import vince.dialer.AutoRecord;
/** The rules of the Dialer's class of the same name, with the calls that patches/auto-record.patch adds. */
public class CallRecorder {
    public interface RecordingProgressListener { void onStartRecording(); }
    private static CallRecorder instance = new CallRecorder();
    public Context context = new Context();
    public Object service;
    public int failures;
    public final List<String> files = new ArrayList<>();
    private boolean initialized;
    private CallRecording active;

    public static CallRecorder getInstance() { return instance; }
    public static CallRecorder reset() { return instance = new CallRecorder(); }
    public CallRecording getActiveRecording() { return service == null ? null : active; }
    public boolean isRecording() { return getActiveRecording() != null; }
    public boolean canRecordInCurrentCountry() { return true; }
    public boolean startRecording(String number, long time) {
        if (service == null) return false;
        files.add(failures > 0 ? "failed" : String.valueOf(number));
        if (failures > 0) { failures--; return false; }
        active = new CallRecording(number);
        return true;
    }
    public void finishRecording() { active = null; }
    public void userStops() { AutoRecord.onStoppedByUser(); finishRecording(); }
    public void onServiceConnected() { service = new Object(); AutoRecord.tryStart(this); }
    public void onCallListChange() {
        if (!initialized && CallList.getInstance().getActiveCall() != null) {
            initialized = true;
            onServiceConnected();
        } else if (getActiveRecording() != null && CallList.getInstance().calls.values().stream()
                .anyMatch(call -> !call.active && Objects.equals(call.number, active.phoneNumber))) {
            finishRecording();
        }
        AutoRecord.tryStart(this);
    }
    public void onDisconnect(DialerCall call) {
        if (getActiveRecording() != null && Objects.equals(call.number, active.phoneNumber)) finishRecording();
        if (CallList.getInstance().getActiveCall() == null) {
            AutoRecord.onLastCallEnded(this);
            initialized = false;
        }
        AutoRecord.tryStart(this);
    }
}
