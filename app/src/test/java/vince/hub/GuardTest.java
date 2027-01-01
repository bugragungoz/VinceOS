package vince.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;
import java.util.ArrayList;
import java.util.Set;

public class GuardTest {
    private static final String TWO = "a.b/.S:c.d/c.d.T$U:a.b/x.Y";

    @Test public void splitsAllowedAndOthers() {
        assertEquals(List.of("a.b/.S", "a.b/x.Y"), new ArrayList<>(Guard.components(TWO, Set.of("a.b"), true)));
        assertEquals(List.of("c.d/c.d.T$U"), new ArrayList<>(Guard.components(TWO, Set.of("a.b"), false)));
        assertEquals(Set.of("a.b", "c.d"), Guard.packages(TWO));
    }

    @Test public void switchesOffOnlyTheOthers() {
        assertEquals("cmd notification disallow_listener 'c.d/c.d.T$U'; ", Guard.NOTIFICATIONS.off(TWO, Set.of("a.b")));
        assertEquals("settings put secure enabled_accessibility_services 'a.b/.S:a.b/x.Y'; ", Guard.SCREEN.off(TWO, Set.of("a.b")));
        assertEquals("settings delete secure enabled_accessibility_services; settings put secure accessibility_enabled 0; ", Guard.SCREEN.off(TWO, Set.of()));
        assertEquals("cmd notification disallow_listener 'a.b/x'\\''; reboot'; ", Guard.NOTIFICATIONS.off("a.b/x'; reboot", Set.of()));
    }

    @Test public void keyboardsWithLanguages() {
        String v = "a.b/.Ime;12;-3:c.d/.K";
        assertEquals(Set.of("a.b", "c.d"), Guard.packages(v));
        assertEquals("ime disable 'c.d/.K'; ", Guard.KEYBOARD.off(v, Set.of("a.b")));
        assertEquals("ime disable 'a.b/.Ime'; ", Guard.KEYBOARD.off(v, Set.of("c.d")));
    }

    @Test public void powers() {
        assertEquals(Set.of("a.b", "c.d"), Guard.holders("a.b\r\nc.d\nNo operations.\n"));
        assertEquals("cmd appops set 'a.b' SYSTEM_ALERT_WINDOW deny; ", Guard.OVERLAY.set("a.b", false));
        assertEquals("cmd appops set 'a.b' GET_USAGE_STATS allow; ", Guard.USAGE.set("a.b", true));
        assertEquals("cmd appops set 'a.b' ACTIVATE_VPN ignore; cmd appops set 'a.b' ACTIVATE_PLATFORM_VPN ignore; am force-stop 'a.b'; ", Guard.VPN.set("a.b", false));
        assertEquals("cmd appops set 'a.b' ACTIVATE_VPN allow; cmd appops set 'a.b' ACTIVATE_PLATFORM_VPN allow; ", Guard.VPN.set("a.b", true));
        assertEquals("cmd appops set --uid 'a.b' MANAGE_EXTERNAL_STORAGE deny; cmd appops set 'a.b' MANAGE_EXTERNAL_STORAGE deny; ", Guard.FILES.set("a.b", false));
        assertEquals(Guard.INSTALL, Guard.ofOp("REQUEST_INSTALL_PACKAGES"));
        assertEquals(Guard.VPN, Guard.ofOp("ACTIVATE_PLATFORM_VPN"));
        assertEquals(null, Guard.ofOp("WAKE_LOCK"));
    }

    @Test public void shell() throws Exception {
        String s = Guard.revokeShell("a.b");
        // The server first: from then on the app can do nothing more.
        assertEquals("kill -9 $(pidof shizuku_server); pm revoke 'a.b' moe.shizuku.manager.permission.API_V23; am force-stop 'a.b'; ", s.substring(0, s.indexOf("sleep")));
        // The rest must be a complete command.
        assertEquals("done", RealShell.run("sleep() { :; }; kill() { :; }; " + s.substring(s.indexOf("sleep")) + "echo done").trim());
    }

    /** Android installs apps with empty parts in the name. */
    /** Any other app that still has the permission gave it back to itself, so the guard must not leave it alone. */
    @Test public void onlyFixedPermissionsStay() {
        assertTrue(Guard.fixed(1 << 2));
        assertTrue(Guard.fixed(1 << 4 | 1));
        // Chosen by the user, denied for ever, granted by default.
        for (int flags : new int[]{0, 1, 1 << 1, 1 << 5}) assertFalse(Guard.fixed(flags));
    }

    @Test public void oddPackageNames() {
        assertEquals(Set.of("com.evil.", "com..evil"), Guard.holders("com.evil.\ncom..evil\n"));
        assertEquals("for p in com.evil.; do ", Guard.FILES.readHolders(List.of("com.evil.")).split("case")[0]);
    }

    @Test public void readsHolders() {
        assertEquals("cmd appops query-op GET_USAGE_STATS allow", Guard.USAGE.readHolders(List.of()));
        String s = Guard.FILES.readHolders(List.of("a.b", "c.d; reboot", "e.f"));
        assertEquals("for p in a.b e.f; do ", s.substring(0, s.indexOf("case")));
    }

    /** The loop runs in a real shell, with a stand-in for Android's command. */
    @Test public void holdersOfAllFiles() throws Exception {
        String cmd = "cmd() { case $3 in a.b) echo 'Uid mode: MANAGE_EXTERNAL_STORAGE: allow';; *) echo 'MANAGE_EXTERNAL_STORAGE: deny';; esac; }; ";
        assertEquals(Set.of("a.b"), Guard.holders(RealShell.run(cmd + Guard.FILES.readHolders(List.of("a.b", "c.d")))));
        assertEquals("", RealShell.run(cmd + Guard.FILES.readHolders(List.of())));
    }

    /** Android takes any text as the name of a service, and only the exact one switches it off. */
    @Test public void oddServiceNames() {
        assertEquals("cmd notification disallow_listener 'a.b/a.b.S;1'; ", Guard.NOTIFICATIONS.off("a.b/a.b.S;1\n", Set.of()));
        assertEquals("cmd notification disallow_listener 'a.b/a.b.S '; ", Guard.NOTIFICATIONS.off("a.b/a.b.S \n", Set.of()));
    }

    @Test public void serviceNamesWithTheSeparator() {
        String now = "a.b/a.b.S:c.d/x:c.d/.T\n";
        assertEquals("cmd notification disallow_listener 'a.b/a.b.S'; cmd notification disallow_listener 'a.b/a.b.S:c.d/x'; ",
                Guard.NOTIFICATIONS.off(now, Set.of("c.d"), List.of("a.b/a.b.S:c.d/x", "a.b/a.b.Other", "c.d/.T")));
        assertEquals("cmd notification disallow_listener 'a.b/x'; cmd notification disallow_listener 'a.b/x:'; ",
                Guard.NOTIFICATIONS.off("a.b/x:\n", Set.of(), List.of("a.b/x:")));
    }

    @Test public void emptySetting() {
        for (String s : new String[]{null, "", "null", ":", "/x"}) assertEquals(Set.of(), Guard.packages(s));
    }

    @Test public void similarNameIsAnotherApp() {
        assertEquals(Set.of("a.b.c/.S"), Guard.components("a.b.c/.S", Set.of("a.b"), false));
    }

    /** The list is asked again for every app, so a choice made meanwhile counts. */
    @Test public void refusesOnlyWhatIsNotAllowedNow() {
        assertTrue(Guard.refuses(java.util.Map.of(Guard.FILES, Set.of("a.b")), Guard.FILES, "c.d"));
        assertFalse(Guard.refuses(java.util.Map.of(Guard.FILES, Set.of("a.b", "c.d")), Guard.FILES, "c.d"));
        // Switched off meanwhile, or no list for this power yet.
        assertFalse(Guard.refuses(null, Guard.FILES, "c.d"));
        assertFalse(Guard.refuses(java.util.Map.of(), Guard.FILES, "c.d"));
    }

    @Test public void failureIsNotAnEmptyList() {
        assertTrue(Guard.unread(null));
        assertTrue(Guard.unread("ERROR: Cannot run program"));
        for (String s : new String[]{"", "null\n", "No operations.\n"}) assertFalse(Guard.unread(s));
    }
}
