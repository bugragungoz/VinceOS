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
            @proxy null null:null null
            @dns opportunistic dns.example.org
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

    private static SecurityRules.Table with(String line) { return SecurityRules.parse(line + "\n@end"); }

    @Test public void proxy() {
        assertNull(SecurityRules.parse(OUTPUT).proxy);
        // After a proxy was removed.
        assertNull(with("@proxy  :0 :0").proxy);
        assertNull(with("@proxy null :null :0").proxy);
        assertEquals("10.0.0.1:8080", with("@proxy null 10.0.0.1:8080 10.0.0.1:8080").proxy);
        assertEquals("10.0.0.1:8080", with("@proxy null null:null 10.0.0.1:8080").proxy);
        assertEquals("null.example:80", with("@proxy null null.example:80 null").proxy);
        assertEquals("http://a.example/p.pac", with("@proxy http://a.example/p.pac :0 null").proxy);
    }

    @Test public void privateDns() {
        assertNull(SecurityRules.parse(OUTPUT).dns);
        assertNull(with("@dns null null").dns);
        assertNull(with("@dns hostname " + QuickSetting.DNS_SERVER).dns);
        assertEquals("dns.example.org", with("@dns hostname dns.example.org").dns);
        assertNull(with("@dns hostname null").dns);
        assertEquals("off", with("@dns off dns.example.org").dns);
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

    @Test public void webViewAge() {
        LocalDate day = LocalDate.of(2027, 1, 5);
        assertEquals(0, SecurityRules.webViewAge("160.0.1.2", day));
        // Every two weeks a new one, also across the day the count starts from.
        assertEquals(0, SecurityRules.webViewAge("159.0.8154.80", day.minusDays(4)));
        assertEquals(2, SecurityRules.webViewAge("160.0.1.2", LocalDate.of(2027, 1, 19)));
        assertEquals(8, SecurityRules.webViewAge("159.0.8154.80", LocalDate.of(2027, 2, 16)));
        // Newer than this rule expects, or the clock is wrong.
        assertEquals(0, SecurityRules.webViewAge("170.0.1.2", day));
        assertEquals(0, SecurityRules.webViewAge("160.0.1.2", LocalDate.of(1970, 1, 1)));
        for (String s : new String[]{null, "", "159", ".1", "x.1", "99999999999.0"}) assertEquals(-1, SecurityRules.webViewAge(s, day));
    }

    @Test public void warnsOnlyAboutWhatGotWorse() {
        assertEquals(Set.of("a.b|SMS"), SecurityRules.added(Set.of("c.d|SMS"), Set.of("a.b|SMS", "c.d|SMS")));
        assertEquals(Set.of("certificate|a"), SecurityRules.added(Set.of(), Set.of("certificate|a")));
        // One was removed and another one came: the number is the same.
        assertEquals(Set.of("certificate|b"), SecurityRules.added(Set.of("certificate|a"), Set.of("certificate|b")));
        assertEquals(Set.of(), SecurityRules.added(Set.of("certificate|a", "certificate|b"), Set.of("certificate|a")));
        // They could not be read the last time, or now.
        assertEquals(Set.of(), SecurityRules.added(Set.of("certificates|-1"), Set.of("certificate|a")));
        assertEquals(Set.of(), SecurityRules.added(Set.of("certificate|a"), Set.of("certificates|-1")));
    }

    /** Scans up to Vince 6.8.3 held only the number. */
    @Test public void oldCountOfCertificates() {
        assertEquals(Set.of(), SecurityRules.added(Set.of("certificates|1"), Set.of("certificate|a")));
        assertEquals(Set.of("certificate|a", "certificate|b"), SecurityRules.added(Set.of("certificates|1"), Set.of("certificate|a", "certificate|b")));
        assertEquals(Set.of("certificate|a"), SecurityRules.remember(Set.of("certificates|1"), Set.of("certificate|a")));
        assertEquals(Set.of("certificates|1"), SecurityRules.remember(Set.of("certificates|1"), Set.of("certificates|-1")));
    }

    /** A new root certificate must not slip in behind a scan that could not read them. */
    @Test public void failedReadIsNotRemembered() {
        for (Set<String> known : List.of(Set.<String>of(), Set.of("certificate|a"))) {
            Set<String> kept = SecurityRules.remember(known, Set.of("certificates|-1", "a.b|SYSTEM_KEY"));
            assertEquals(Set.of("certificate|b"), SecurityRules.added(kept, Set.of("certificate|b", "a.b|SYSTEM_KEY")));
        }
        // The first scan of all is only remembered.
        assertEquals(Set.of("certificates|-1"), SecurityRules.remember(null, Set.of("certificates|-1")));
        assertEquals(Set.of(), SecurityRules.remember(Set.of("certificate|a"), Set.of()));
    }

    @Test public void certificateNames() {
        assertEquals("My CA", SecurityRules.plain(" My\n\u202e CA\u0000 "));
        assertEquals("", SecurityRules.plain("\u200b "));
        assertEquals("a".repeat(60) + "\u2026", SecurityRules.plain("a".repeat(61)));
        assertEquals("A, B", SecurityRules.names(List.of("B", "A")));
        assertEquals("1, 2, 3, 4, 5\u2026", SecurityRules.names(List.of("6", "5", "4", "3", "2", "1")));
    }

    @Test public void idleRadios() {
        String s = "@wifi\nWifi is enabled\nWifi is %s\n@bt\n  enabled: true\n  ConnectionState: STATE_%s\n@end";
        assertArrayEquals(new boolean[]{true, true}, SecurityRules.idleRadios(String.format(s, "not connected", "DISCONNECTED")));
        assertArrayEquals(new boolean[]{false, false}, SecurityRules.idleRadios(String.format(s, "connected to \"x\"", "CONNECTED")));
        assertArrayEquals(new boolean[]{false, false}, SecurityRules.idleRadios("@wifi\nWifi is disabled\n@bt\n  enabled: false\n  ConnectionState: STATE_DISCONNECTED\n@end"));
        assertNull(SecurityRules.idleRadios("@wifi\nWifi is enabled"));
    }

    @Test public void sensorsOfAPrivateSpaceAreItsOwn() {
        String one = "sensor=%d\nstate_type=%d\n";
        assertEquals(EnumSet.of(Toggle.MICROPHONE), with("@sensors\nuser_id=10\n" + String.format(one, 2, 1) + "user_id=0\n" + String.format(one, 1, 1) + String.format(one, 2, 2)).on);
    }
}
