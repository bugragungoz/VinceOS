package com.android.incallui.call;
public class CallRecorder {
    public interface RecordingProgressListener { void onStartRecording(); }
    public android.content.Context context;
    public com.android.dialer.callrecord.ICallRecorderService service;
    public static CallRecorder getInstance(){return null;}
    public com.android.dialer.callrecord.CallRecording getActiveRecording(){return null;}
    public boolean isRecording(){return false;}
    public boolean canRecordInCurrentCountry(){return false;}
    public boolean startRecording(String n, long t){return false;}
    public void finishRecording(){}
}
