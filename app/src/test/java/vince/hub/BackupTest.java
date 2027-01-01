package vince.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public class BackupTest {
    private static final char[] PASSWORD = "doğru at pil zımba".toCharArray();

    private static Map<String, Object> sample() {
        return new TreeMap<>(Map.of("guard/on", true, "scan/days", 7L, "power/mode", PowerMode.values()[0].name(),
                "calls/blocked", Set.of("+902124440333", "+90850*"), "app/com.example.app", Set.of("certificate none", "offline")));
    }

    @Test public void comesBackWithThePassword() throws IOException {
        byte[] file = Backup.encrypt(sample(), PASSWORD);
        assertTrue(Backup.isBackup(file));
        assertEquals(sample(), Backup.decrypt(file, PASSWORD));
        assertFalse(new String(file, java.nio.charset.StandardCharsets.ISO_8859_1).contains("4440333"));
        assertThrows(Backup.WrongPassword.class, () -> Backup.decrypt(file, "wrong password".toCharArray()));
    }

    @Test public void aChangedFileIsRefused() throws IOException {
        byte[] file = Backup.encrypt(sample(), PASSWORD);
        for (int i : new int[]{15, 30, file.length - 1}) {
            byte[] b = file.clone();
            b[i] ^= 1;
            assertThrows(IOException.class, () -> Backup.decrypt(b, PASSWORD));
        }
        byte[] slow = file.clone();
        slow[8] = 0x7f;
        assertFalse(Backup.isBackup(slow));
        assertFalse(Backup.isBackup(new byte[0]));
        assertFalse(Backup.isBackup("VINCEBK1".getBytes()));
    }

    @Test public void dropsWhatVinceWouldNotWrite() throws IOException {
        Map<String, Object> m = new TreeMap<>(Map.of("scan/days", 0L, "scan/minute", 5000L, "guard/on", "yes", "unknown/key", true,
                "calls/blocked", Set.of("1; reboot"), "lookup/site", "http://example.org/%s", "quick/USB_DEBUGGING", true,
                "secure/CAMERA", true, "app/a b", Set.of("offline"), "rule/NOTHING", true));
        assertEquals(Map.of(), Backup.decode(Backup.encode(m)));
        assertThrows(IOException.class, () -> Backup.decode(new byte[]{0, 0, 0, 9, 1}));
    }

    /** One argument for a program in Linux ends at 128 KB. */
    @Test public void longRestoreGoesInParts() {
        java.util.List<String> commands = new java.util.ArrayList<>();
        for (int i = 0; i < 3000; i++) commands.add("cmd appops set com.example.app" + i + " READ_CLIPBOARD ignore; ");
        java.util.List<String> parts = Backup.parts(commands);
        assertEquals(String.join("", commands), String.join("", parts));
        for (String p : parts) assertTrue(p.length() <= 8000 && p.startsWith("cmd ") && p.endsWith("; "));
        assertTrue(Backup.parts(java.util.List.of()).isEmpty());
    }

    @Test public void appRulesOnlyLimit() {
        Backup.AppRules a = Backup.AppRules.decode(Set.of("certificate ab", "battery 2", "offline", "locked", "guard SMS", "guard X",
                "refused READ_CLIPBOARD", "refused SYSTEM_ALERT_WINDOW", "empty android.permission.READ_CONTACTS READ_CONTACTS",
                "empty android.permission.X;reboot X", "granted android.permission.CAMERA"));
        assertEquals(BatteryRules.STRICT, a.battery);
        assertEquals(Set.of("SMS"), a.guards);
        assertEquals(Set.of("READ_CLIPBOARD"), a.refused);
        assertEquals(Set.of("android.permission.READ_CONTACTS READ_CONTACTS"), a.empty);
        assertEquals(a.encode(), Backup.AppRules.decode(a.encode()).encode());
        assertTrue(Backup.AppRules.decode(Set.of("certificate ab")).isEmpty());
    }

    @Test public void aGuardThatIsOnKeepsItsLists() {
        Backup.AppRules a = Backup.AppRules.decode(Set.of("guard SMS", "guard OVERLAY"));
        Map<Guard, Set<String>> lists = new TreeMap<>();
        for (Guard g : Guard.values()) lists.put(g, new java.util.HashSet<>());
        lists.get(Guard.SMS).add("a.b");
        assertTrue(a.join("a.b", lists, true));
        assertEquals(Set.of(), lists.get(Guard.OVERLAY));
        // An app that is on all its lists already loses nothing.
        assertFalse(Backup.AppRules.decode(Set.of("guard SMS")).join("a.b", lists, true));
        // The guard was off: the lists of the backup count.
        assertFalse(a.join("a.b", lists, false));
        assertEquals(Set.of("a.b"), lists.get(Guard.OVERLAY));
    }

    @Test public void emptyDataNeverGrants() {
        Backup.AppRules a = Backup.AppRules.decode(Set.of("empty android.permission.READ_CONTACTS READ_CONTACTS"));
        assertTrue(a.empties("android.permission.READ_CONTACTS", "READ_CONTACTS", true));
        assertFalse(a.empties("android.permission.READ_CONTACTS", "READ_CONTACTS", false));
        assertFalse(a.empties("android.permission.CAMERA", "CAMERA", true));
    }

    @Test public void summaryCountsWhatComesBack() throws IOException {
        Map<String, Object> m = sample();
        m.put("lock/on", false);
        m.put("app/a.b", Set.of("certificate none", "locked"));
        Backup.Summary s = new Backup.Summary(Backup.decode(Backup.encode(m)));
        assertTrue(s.guard && !s.lock && !s.scan);
        assertEquals(java.util.List.of(2, 1, 1, 2), java.util.List.of(s.apps, s.offline, s.locked, s.blocked));
        Backup.Summary none = new Backup.Summary(Map.of());
        assertFalse(none.guard || none.lock || none.scan);
        assertEquals(0, none.apps + none.offline + none.locked + none.blocked);
    }
}
