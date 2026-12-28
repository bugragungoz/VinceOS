package vince.deneme;

import android.telecom.Connection;
import android.telecom.ConnectionRequest;
import android.telecom.ConnectionService;
import android.telecom.DisconnectCause;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;

public class Hat extends ConnectionService {
    @Override public Connection onCreateIncomingConnection(PhoneAccountHandle h, ConnectionRequest r) {
        Connection c = new Connection() {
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
        c.setConnectionCapabilities(Connection.CAPABILITY_HOLD | Connection.CAPABILITY_SUPPORT_HOLD);
        c.setAddress(r.getAddress(), r.getAddress() == null
                ? TelecomManager.PRESENTATION_RESTRICTED : TelecomManager.PRESENTATION_ALLOWED);
        c.setRinging();
        return c;
    }
}
