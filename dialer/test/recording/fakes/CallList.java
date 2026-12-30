package com.android.incallui.call;
import java.util.LinkedHashMap;
import java.util.Map;
public class CallList {
    private static final CallList instance = new CallList();
    public final Map<String, DialerCall> calls = new LinkedHashMap<>();
    public static CallList getInstance() { return instance; }
    public DialerCall getCallById(String id) { return calls.get(id); }
    public DialerCall getActiveCall() {
        return calls.values().stream().filter(call -> call.active).findFirst().orElse(null);
    }
}
