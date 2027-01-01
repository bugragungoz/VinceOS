package vince.hub;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Set;

public class LockStateTest {
    private final LockState s = new LockState();

    @Test public void asksOnlyForLockedApps() {
        s.configure(Set.of("a", "b"), 0);
        assertTrue(s.mustAsk("a"));
        assertFalse(s.mustAsk("c"));
    }

    @Test public void openUntilScreenOff() {
        s.configure(Set.of("a", "b"), 0);
        s.unlocked("a", 0);
        s.foreground(Set.of("a"), 1);
        s.foreground(Set.of("home"), 2);
        s.expire(9_999_999);
        assertFalse(s.mustAsk("a"));
        assertTrue(s.mustAsk("b"));
        s.screenOff(10);
        assertTrue(s.mustAsk("a"));
    }

    @Test public void timerStartsWhenTheAppIsLeft() {
        s.configure(Set.of("a"), 60_000);
        s.unlocked("a", 0);
        s.foreground(Set.of("a"), 1);
        s.expire(500_000);
        assertFalse("no timer in the foreground", s.mustAsk("a"));
        s.foreground(Set.of("home"), 500_000);
        s.expire(559_000);
        assertFalse(s.mustAsk("a"));
        s.expire(560_001);
        assertTrue(s.mustAsk("a"));
    }

    @Test public void screenOffCountsAsLeaving() {
        s.configure(Set.of("a"), 60_000);
        s.unlocked("a", 0);
        s.foreground(Set.of("a"), 1);
        s.screenOff(100);
        s.expire(60_101);
        assertTrue(s.mustAsk("a"));
    }

    /** The keyguard and the screen both report the same moment, one after the other. */
    @Test public void screenOffTwiceIsTheSameAsOnce() {
        s.configure(Set.of("a"), 60_000);
        s.unlocked("a", 0);
        s.foreground(Set.of("a"), 1);
        s.screenOff(100);
        s.screenOff(50_000);
        s.expire(60_101);
        assertTrue("the second report must not start the time again", s.mustAsk("a"));
        s.configure(Set.of("a"), 0);
        s.screenOff(70_000);
        s.screenOff(70_001);
        s.unlocked("a", 70_002);
        assertFalse(s.mustAsk("a"));
    }

    @Test public void removedFromListDoesNotStayOpen() {
        s.configure(Set.of("a"), 60_000);
        s.unlocked("a", 0);
        s.configure(Set.of("b"), 60_000);
        s.configure(Set.of("a"), 60_000);
        assertTrue(s.mustAsk("a"));
    }

    @Test public void givesUpPerAppAndTriesAgainLater() {
        s.failed("a");
        s.failed("a");
        assertFalse(s.givenUp("a"));
        s.failed("a");
        assertTrue(s.givenUp("a"));
        assertFalse("another app is still locked", s.givenUp("b"));
        s.retry();
        assertFalse(s.givenUp("a"));
        s.failed("a");
        assertFalse(s.givenUp("a"));
    }

    @Test public void unlistedAppCannotBeUnlocked() {
        s.configure(Set.of("a"), 60_000);
        s.unlocked("stranger", 0);
        assertFalse(s.mustAsk("stranger"));
    }
}
