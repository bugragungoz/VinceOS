package com.android.incallui.call;
public class CallList {
    public static CallList getInstance(){return null;}
    public DialerCall getActiveCall(){return null;}
    public DialerCall getActiveOrBackgroundCall(){return null;}
    public DialerCall getCallById(String id){return null;}
    public DialerCall getIncomingCall(){return null;}
    public DialerCall getOutgoingCall(){return null;}
    public DialerCall getPendingOutgoingCall(){return null;}
    public final void notifyGenericListeners(){}
}
