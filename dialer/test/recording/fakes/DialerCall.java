package com.android.incallui.call;
import java.util.List;
public class DialerCall {
    public final String id, number;
    public boolean active;
    public List<String> children = List.of();
    public DialerCall(String id, String number) { this.id = id; this.number = number; }
    public String getNumber() { return number; }
    public long getCreationTimeMillis() { return 0; }
    public List<String> getChildCallIds() { return children; }
}
