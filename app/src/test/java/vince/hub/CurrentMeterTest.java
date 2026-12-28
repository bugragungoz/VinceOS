package vince.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CurrentMeterTest {
    private static CurrentMeter feed(int times, boolean charging, int level, long... raw) {
        CurrentMeter m = new CurrentMeter("");
        for (int i = 0; i < times; i++) for (long x : raw) m.add(x, charging, level);
        return m;
    }

    private static void assertCurrent(Integer expected, CurrentMeter m, long raw) { assertEquals(expected, m.current(raw)); }

    @Test public void microampsNegativeWhileCharging() {
        CurrentMeter q = feed(5, true, 40, -1_450_000, -1_380_000);
        assertCurrent(1450, q, -1_450_000);
        assertCurrent(-300, q, 300_000);
        assertCurrent(0, q, -152);
        assertCurrent(1450, new CurrentMeter(q.encode()), -1_450_000);
        assertCurrent(null, q, Long.MIN_VALUE);
    }

    @Test public void microampsPositiveWhileCharging() { assertCurrent(900, feed(5, true, 40, 900_000), 900_000); }

    @Test public void milliamps() {
        assertCurrent(1500, feed(6, true, 40, 1500), 1500);
        assertCurrent(1500, feed(6, true, 40, -1500), -1500);
    }

    @Test public void smallValuesNearFullProveNothing() {
        assertCurrent(null, feed(50, false, 100, -152), -152);
        assertCurrent(null, feed(50, true, 95, -152), -152);
    }

    @Test public void largeValueCorrectsUnit() {
        CurrentMeter m = feed(6, true, 40, -152);
        assertCurrent(152, m, -152);
        for (int i = 0; i < 3; i++) m.add(-1_000_000, true, 40);
        assertCurrent(1000, m, -1_000_000);
    }

    @Test public void risingLevelCorrectsDirection() {
        CurrentMeter m = feed(2, true, 40, 500_000);
        assertFalse(m.directionKnown());
        for (int i = 41; i < 46; i++) m.add(-500_000, true, i);
        assertCurrent(500, m, -500_000);
    }

    @Test public void damagedSavedState() { assertFalse(new CurrentMeter("x").directionKnown()); }

    @Test public void voltageUnits() {
        assertEquals(4200, CurrentMeter.millivolts(4200));
        assertEquals(4200, CurrentMeter.millivolts(4_200_000));
        assertEquals(0, CurrentMeter.millivolts(4));
        assertEquals(0, CurrentMeter.millivolts(0));
    }

    @Test public void timeLeft() {
        assertEquals(90, CurrentMeter.minutesLeft(5_400_000, 0, 50, null));
        assertEquals(80, CurrentMeter.minutesLeft(-1, 2_000_000, 50, 1500));
        assertEquals(-1, CurrentMeter.minutesLeft(-1, 2_000_000, 50, -200));
    }

    @Test public void levelAlertOnce() {
        CurrentMeter.Alert a = new CurrentMeter.Alert("");
        assertFalse(a.levelReached(79, 80));
        assertTrue(a.levelReached(80, 80));
        assertFalse(a.levelReached(81, 80));
        assertFalse("after a service restart", new CurrentMeter.Alert(a.encode()).levelReached(82, 80));
    }

    @Test public void heatAlertRearmsAfterCooling() {
        CurrentMeter.Alert a = new CurrentMeter.Alert("");
        assertFalse(a.heatReached(449, 450));
        assertTrue(a.heatReached(450, 450));
        assertFalse(a.heatReached(440, 450));
        assertFalse(a.heatReached(455, 450));
        a.heatReached(420, 450);
        assertTrue(a.heatReached(450, 450));
    }
}
