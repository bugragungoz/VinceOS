package vince.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Map;
import java.util.Set;

public class CallNeedTest {
    private static final Set<String> GRANTED = Set.of("android.permission.CAMERA", "android.permission.USE_FULL_SCREEN_INTENT", "android.permission.SYSTEM_ALERT_WINDOW");

    @Test public void met() {
        Map<String, AppAccess.Op> none = Map.of();
        assertTrue(CallNeed.CAMERA.met(GRANTED, none));
        assertTrue(CallNeed.FULL_SCREEN.met(GRANTED, none));
        assertFalse(CallNeed.MICROPHONE.met(GRANTED, none));
        // The manifest entry alone does not let an app draw over others.
        assertFalse(CallNeed.OVERLAY.met(GRANTED, none));
        assertTrue(CallNeed.OVERLAY.met(GRANTED, AppAccess.parse("SYSTEM_ALERT_WINDOW: allow")));
        assertFalse(CallNeed.CAMERA.met(GRANTED, AppAccess.parse("Uid mode: CAMERA: ignore")));
        assertFalse(CallNeed.FULL_SCREEN.met(GRANTED, AppAccess.parse("USE_FULL_SCREEN_INTENT: ignore")));
    }

    @Test public void commands() {
        assertEquals("pm grant a.b android.permission.CAMERA; cmd appops set --uid a.b CAMERA foreground; ", CallNeed.CAMERA.command("a.b", true));
        assertEquals("pm revoke a.b android.permission.POST_NOTIFICATIONS; ", CallNeed.NOTIFICATIONS.command("a.b", false));
        assertEquals("cmd appops set --uid a.b USE_FULL_SCREEN_INTENT allow; cmd appops set a.b USE_FULL_SCREEN_INTENT allow; ", CallNeed.FULL_SCREEN.command("a.b", true));
    }
}
