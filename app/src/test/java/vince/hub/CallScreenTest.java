package vince.hub;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Screens of a call are never covered by the app lock, so the names must not match too much. */
public class CallScreenTest {
    @Test public void callScreens() {
        for (String s : new String[]{"com.whatsapp.voipcalling.VoipActivityV2", "org.telegram.ui.VoIPFragment",
                "org.thoughtcrime.securesms.WebRtcCallActivity", "com.example.IncomingCallActivity", "com.example.calling.Main"})
            assertTrue(s, Watcher.isCallScreen(s));
        for (String s : new String[]{"com.whatsapp.HomeActivity", "com.example.bank.CallUsActivity", "com.example.calls.History"})
            assertFalse(s, Watcher.isCallScreen(s));
    }
}
