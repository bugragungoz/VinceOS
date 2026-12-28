package com.android.incallui.call;
public class CallRecorder {
    public android.content.Context context;
    public com.android.dialer.callrecord.ICallRecorderService service;
    public boolean isRecording(){return false;}
    public boolean canRecordInCurrentCountry(){return false;}
    public boolean startRecording(String n, long t){return false;}
    public void finishRecording(){}
}
