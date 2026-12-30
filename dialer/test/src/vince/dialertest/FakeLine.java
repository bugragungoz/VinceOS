package vince.dialertest;

import android.content.ComponentName;
import android.telecom.Conference;
import android.telecom.Connection;
import android.telecom.ConnectionRequest;
import android.telecom.ConnectionService;
import android.telecom.DisconnectCause;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;

import java.util.ArrayList;
import java.util.List;

/** Calls that can be put on hold and merged. In a conference each party can be hung up or split off. */
public class FakeLine extends ConnectionService {
    @Override public Connection onCreateIncomingConnection(PhoneAccountHandle account, ConnectionRequest request) {
        Connection call = new Connection() {
            @Override public void onAnswer() { setActive(); }
            @Override public void onHold() { setOnHold(); }
            @Override public void onUnhold() { setActive(); }
            @Override public void onReject() { end(this); }
            @Override public void onAbort() { end(this); }
            @Override public void onDisconnect() { end(this); }
        };
        call.setConnectionCapabilities(Connection.CAPABILITY_HOLD | Connection.CAPABILITY_SUPPORT_HOLD
                | Connection.CAPABILITY_SEPARATE_FROM_CONFERENCE | Connection.CAPABILITY_DISCONNECT_FROM_CONFERENCE);
        call.setAddress(request.getAddress(), request.getAddress() == null
                ? TelecomManager.PRESENTATION_RESTRICTED : TelecomManager.PRESENTATION_ALLOWED);
        call.setRinging();
        // Lets the call screen offer "merge".
        List<Connection> others = new ArrayList<>(getAllConnections());
        others.removeIf(other -> other.getConference() != null);
        call.setConferenceableConnections(others);
        return call;
    }

    @Override public void onConference(Connection first, Connection second) {
        Conference conference = new Conference(
                new PhoneAccountHandle(new ComponentName(this, FakeLine.class), "test")) {
            @Override public void onHold() { setOnHold(); }
            @Override public void onUnhold() { setActive(); }
            @Override public void onDisconnect() {
                for (Connection party : List.copyOf(getConnections())) end(party);
            }
            @Override public void onDisconnect(Connection party) { leave(this, party, true); }
            @Override public void onSeparate(Connection party) { leave(this, party, false); }
        };
        conference.setConnectionCapabilities(Connection.CAPABILITY_HOLD | Connection.CAPABILITY_SUPPORT_HOLD
                | Connection.CAPABILITY_MANAGE_CONFERENCE);
        for (Connection party : new Connection[] {first, second}) {
            party.setActive();
            conference.addConnection(party);
        }
        conference.setActive();
        addConference(conference);
    }

    /** With one party left the conference is over and that call goes on alone. */
    private static void leave(Conference conference, Connection party, boolean hangUp) {
        conference.removeConnection(party);
        if (hangUp) end(party); else party.setOnHold();
        if (conference.getConnections().size() > 1) return;
        for (Connection last : List.copyOf(conference.getConnections())) conference.removeConnection(last);
        conference.setDisconnected(new DisconnectCause(DisconnectCause.OTHER));
        conference.destroy();
    }

    private static void end(Connection call) {
        Conference conference = call.getConference();
        if (conference != null) {
            leave(conference, call, true);
            return;
        }
        call.setDisconnected(new DisconnectCause(DisconnectCause.LOCAL));
        call.destroy();
    }
}
