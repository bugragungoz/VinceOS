package vince.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Map;

/** Screens of a call are never covered by the app lock, so the names must not match too much. */
public class CallScreenTest {
    @Test public void callScreens() {
        for (String s : new String[]{"com.whatsapp.voipcalling.VoipActivityV2", "org.telegram.ui.VoIPFragment",
                "org.thoughtcrime.securesms.WebRtcCallActivity", "com.example.IncomingCallActivity", "com.example.calling.Main"})
            assertTrue(s, Watcher.isCallScreen(s));
        for (String s : new String[]{"com.whatsapp.HomeActivity", "com.example.bank.CallUsActivity", "com.example.calls.History"})
            assertFalse(s, Watcher.isCallScreen(s));
    }

    @Test public void callsThatRunAlready() {
        String services = String.join("\n",
                "  * ServiceRecord{1a u0 com.chat/.CallService c:com.chat}",
                "    app=ProcessRecord{5795bff 4874:com.chat/u0a184}",
                "    isForeground=true foregroundId=1 types=0x00000084 foregroundNoti=Notification(channel=calls)",
                "  * ServiceRecord{1b u10 com.chat/.CallService c:com.chat}",
                "    app=ProcessRecord{5795bfe 4875:com.chat:calls/u10a184}",
                "    isForeground=true foregroundId=1 types=0x4 foregroundNoti=Notification(channel=calls)",
                "  * ServiceRecord{1c u0 com.music/.Player c:com.music}",
                "    app=ProcessRecord{5795bfd 4876:com.music/u0a185}",
                "    isForeground=true foregroundId=1 types=0x00000002 foregroundNoti=Notification(types=0x4)",
                "  * ServiceRecord{1d u0 com.stopped/.CallService c:com.stopped}",
                "    app=null",
                "    isForeground=true foregroundId=1 types=0x00000004 foregroundNoti=null",
                "  * ServiceRecord{1e u0 com.android.phone/.Calls c:android}",
                "    app=ProcessRecord{5795bfc 4877:com.android.phone/1001}",
                "    isForeground=true foregroundId=1 types=0x00000004 foregroundNoti=null");
        assertEquals(Map.of(4874, 10184, 4875, 1010184, 4877, 1001), Watcher.runningCalls(services));
        assertEquals(Map.of(), Watcher.runningCalls("ERROR: no such program"));
    }
}
