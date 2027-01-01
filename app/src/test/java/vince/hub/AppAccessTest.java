package vince.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Map;

public class AppAccessTest {
    /** Recorded on the phone: the app id's mode comes first and wins over the package's. */
    private static final String OUTPUT = """
            Uid mode: COARSE_LOCATION: ignore
            CAMERA: foreground
            READ_CALENDAR: ignore
            READ_CALENDAR: allow; time=+1d2h35s642ms ago; rejectTime=+4s940ms ago
            RECORD_AUDIO: allow; time=+913ms ago; duration=+1s117ms
            """;

    @Test public void parses() {
        Map<String, AppAccess.Op> m = AppAccess.parse(OUTPUT);
        assertTrue(m.get("COARSE_LOCATION").ignored());
        assertFalse(m.get("CAMERA").ignored());
        assertTrue(m.get("READ_CALENDAR").ignored());
        assertEquals("1d", m.get("READ_CALENDAR").used);
        assertEquals("4s", m.get("READ_CALENDAR").blocked);
        assertEquals("1s", m.get("RECORD_AUDIO").used);
        assertNull(m.get("RECORD_AUDIO").blocked);
        assertEquals("READ_CONTACTS", AppAccess.opName("android:read_contacts"));
    }

    @Test public void commands() {
        assertEquals("pm grant a.b p.READ; cmd appops set --uid a.b READ_CONTACTS ignore; ",
                AppAccess.permissionCommand("a.b", "p.READ", "READ_CONTACTS", AppAccess.EMPTY, false));
        assertEquals("pm revoke a.b p.READ; ", AppAccess.permissionCommand("a.b", "p.READ", "READ_CONTACTS", AppAccess.DENY, false));
        assertTrue(AppAccess.permissionCommand("a.b", "p.C", "CAMERA", AppAccess.ALLOW, false).endsWith("CAMERA foreground; "));
        assertTrue(AppAccess.permissionCommand("a.b", "p.L", "FINE_LOCATION", AppAccess.ALLOW, true).endsWith("FINE_LOCATION allow; "));
        assertTrue(AppAccess.permissionCommand("a.b", "p.C", "READ_CONTACTS", AppAccess.ALLOW, false).endsWith("READ_CONTACTS allow; "));
    }

    @Test public void ageOfTheLastUse() {
        assertEquals("1d", AppAccess.largestUnit("1d2h3m4s567ms"));
        assertEquals("4s", AppAccess.largestUnit("4s567ms"));
        assertEquals("1s", AppAccess.largestUnit("567ms"));
        assertEquals("READ_CONTACTS", AppAccess.opName("android:read_contacts"));
    }

    @Test(expected = IllegalArgumentException.class) public void refusesShellCharacters() {
        AppAccess.specialCommand("a.b;reboot", "READ_CLIPBOARD", false);
    }

    @Test public void tellsFailure() {
        for (String s : new String[]{null, "Exception occurred while executing 'set':", "Error: Unknown operation", "ERROR: null"}) assertTrue(AppAccess.failed(s));
        for (String s : new String[]{"", "@done\n"}) assertFalse(AppAccess.failed(s));
    }
}
