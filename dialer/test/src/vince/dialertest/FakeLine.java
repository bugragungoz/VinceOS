package vince.dialertest;

import android.telecom.Connection;
import android.telecom.ConnectionRequest;
import android.telecom.ConnectionService;
import android.telecom.DisconnectCause;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;

public class FakeLine extends ConnectionService {
    @Override public Connection onCreateIncomingConnection(PhoneAccountHandle account, ConnectionRequest request) {
        Connection call = new Connection() {
            @Override public void onAnswer() { setActive(); }
            @Override public void onHold() { setOnHold(); }
            @Override public void onUnhold() { setActive(); }
            @Override public void onReject() { onDisconnect(); }
            @Override public void onAbort() { onDisconnect(); }
            @Override public void onDisconnect() {
                setDisconnected(new DisconnectCause(DisconnectCause.LOCAL));
                destroy();
            }
        };
        call.setConnectionCapabilities(Connection.CAPABILITY_HOLD | Connection.CAPABILITY_SUPPORT_HOLD);
        call.setAddress(request.getAddress(), request.getAddress() == null
                ? TelecomManager.PRESENTATION_RESTRICTED : TelecomManager.PRESENTATION_ALLOWED);
        call.setRinging();
        return call;
    }
}
