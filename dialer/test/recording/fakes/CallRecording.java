package com.android.dialer.callrecord;
public class CallRecording {
    public final String phoneNumber;
    public long mediaId;
    public CallRecording(String phoneNumber) { this.phoneNumber = phoneNumber; }
    public static android.content.ContentValues generateCompletedValues() { return null; }
}
