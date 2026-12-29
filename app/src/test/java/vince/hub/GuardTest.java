package vince.hub;

import static org.junit.Assert.assertEquals;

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

    @Test public void emptySetting() {
        for (String s : new String[]{null, "", "null", ":", "/x"}) assertEquals(Set.of(), Guard.packages(s));
    }

    @Test public void similarNameIsAnotherApp() {
        assertEquals(Set.of("a.b.c/.S"), Guard.components("a.b.c/.S", Set.of("a.b"), false));
    }
}
