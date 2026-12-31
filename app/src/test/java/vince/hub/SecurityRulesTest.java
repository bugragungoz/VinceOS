package vince.hub;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import vince.hub.SecurityRules.Power;
import vince.hub.SecurityRules.Toggle;

public class SecurityRulesTest {
    private static final String OUTPUT = """
            @selinux Enforcing
            @adb 1
            @adbwifi 0
            @verify null 1
            @usb 1
            @private 1
            @expiry 0
            @accessibility com.fake.bank/.Service:com.reader/com.reader.A
            @listeners null
            @overlay
            com.fake.bank
            @install
            @sensors
            SENSOR PRIVACY MANAGER STATE (dumpsys sensor_privacy)
                  {
                    sensor=1
                    toggles={
                      toggle_type=1
                      state_type=2
                    }
                  }
                  {
                    sensor=2
                    toggles={
                      toggle_type=1
                      state_type=1
                    }
                  }
            @end
            """;

    @Test public void readsThePhone() {
        SecurityRules.Table t = SecurityRules.parse(OUTPUT);
        assertTrue(t.enforcing && t.adb && t.playProtect);
        assertFalse(t.adbWifi);
        assertEquals(EnumSet.of(Toggle.USB, Toggle.CAMERA), t.on);
        assertEquals(Set.of("com.fake.bank", "com.reader"), t.accessibility);
        assertEquals(Set.of("com.fake.bank"), t.overlay);
        assertTrue(t.notifications.isEmpty());
    }

    @Test public void everySectionIsRead() {
        for (String s : OUTPUT.split("\n")) if (s.startsWith("@")) assertTrue(s, SecurityRules.READ.contains(s.split(" ")[0]));
        assertEquals("cmd sensor_privacy disable 0 microphone; ", Toggle.MICROPHONE.writeCommand(false));
        // Hiding is the "off" of Android's setting.
        assertEquals("settings put secure lock_screen_allow_private_notifications 0; ", Toggle.LOCK_SCREEN.writeCommand(true));
    }

    @Test public void partialOutputIsNotTrusted() {
        assertNull(SecurityRules.parse(null));
        assertNull(SecurityRules.parse(OUTPUT.replace("@end", "")));
    }

    @Test public void playProtectRefusedOrOff() {
        assertFalse(SecurityRules.parse(OUTPUT.replace("@verify null 1", "@verify null -1")).playProtect);
        assertFalse(SecurityRules.parse(OUTPUT.replace("@verify null 1", "@verify 0 1")).playProtect);
    }

    @Test public void romKeyIsAlwaysDangerous() {
        assertEquals(SecurityRules.DANGER, SecurityRules.risk(EnumSet.of(Power.SYSTEM_KEY), true));
    }

    @Test public void risk() {
        assertEquals(SecurityRules.DANGER, SecurityRules.risk(EnumSet.of(Power.ACCESSIBILITY, Power.OVERLAY), false));
        assertEquals(SecurityRules.CHECK, SecurityRules.risk(EnumSet.of(Power.ACCESSIBILITY, Power.OVERLAY), true));
        assertEquals(SecurityRules.CHECK, SecurityRules.risk(EnumSet.of(Power.ADMIN), true));
        assertEquals(SecurityRules.CHECK, SecurityRules.risk(EnumSet.of(Power.SMS, Power.OVERLAY), false));
        assertEquals(SecurityRules.CALM, SecurityRules.risk(EnumSet.of(Power.OVERLAY), false));
    }

    @Test public void patchAge() {
        assertEquals(150, SecurityRules.patchAge("2026-08-01", LocalDate.of(2026, 12, 29)));
        assertEquals(-1, SecurityRules.patchAge("?", LocalDate.of(2026, 12, 29)));
    }

    @Test public void warnsOnlyAboutWhatGotWorse() {
        assertEquals(Set.of("a.b|SMS"), SecurityRules.added(Set.of("c.d|SMS"), Set.of("a.b|SMS", "c.d|SMS")));
        assertEquals(Set.of("certificates|1"), SecurityRules.added(Set.of(), Set.of("certificates|1")));
        assertEquals(Set.of("certificates|10"), SecurityRules.added(Set.of("certificates|9"), Set.of("certificates|10")));
        assertEquals(Set.of(), SecurityRules.added(Set.of("certificates|2"), Set.of("certificates|1")));
        // They could not be read the last time, or now.
        assertEquals(Set.of(), SecurityRules.added(Set.of("certificates|-1"), Set.of("certificates|1")));
        assertEquals(Set.of(), SecurityRules.added(Set.of("certificates|1"), Set.of("certificates|-1")));
    }

    /** A new root certificate must not slip in behind a scan that could not read them. */
    @Test public void failedReadIsNotRemembered() {
        for (Set<String> known : List.of(Set.<String>of(), Set.of("certificates|1"))) {
            Set<String> kept = SecurityRules.remember(known, Set.of("certificates|-1", "a.b|SYSTEM_KEY"));
            assertEquals(Set.of("certificates|2"), SecurityRules.added(kept, Set.of("certificates|2", "a.b|SYSTEM_KEY")));
        }
        // The first scan of all is only remembered.
        assertEquals(Set.of("certificates|-1"), SecurityRules.remember(null, Set.of("certificates|-1")));
        assertEquals(Set.of(), SecurityRules.remember(Set.of("certificates|1"), Set.of()));
    }

    @Test public void idleRadios() {
        String s = "@wifi\nWifi is enabled\nWifi is %s\n@bt\n  enabled: true\n  ConnectionState: STATE_%s\n@end";
        assertArrayEquals(new boolean[]{true, true}, SecurityRules.idleRadios(String.format(s, "not connected", "DISCONNECTED")));
        assertArrayEquals(new boolean[]{false, false}, SecurityRules.idleRadios(String.format(s, "connected to \"x\"", "CONNECTED")));
        assertArrayEquals(new boolean[]{false, false}, SecurityRules.idleRadios("@wifi\nWifi is disabled\n@bt\n  enabled: false\n  ConnectionState: STATE_DISCONNECTED\n@end"));
        assertNull(SecurityRules.idleRadios("@wifi\nWifi is enabled"));
    }
}
