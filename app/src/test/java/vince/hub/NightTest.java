package vince.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Set;

public class NightTest {
    private static final ZoneId ZONE = ZoneId.of("Europe/Berlin");
    private static final int FROM = NightPlan.DEFAULT_FROM, TO = NightPlan.DEFAULT_TO;

    private static long at(String t) { return LocalDateTime.parse(t).atZone(ZONE).toInstant().toEpochMilli(); }
    private static boolean inside(String t, int from, int to) { return NightPlan.inside(at(t), from, to, ZONE); }

    @Test public void overMidnight() {
        assertFalse(inside("2027-01-02T23:29:59", FROM, TO));
        assertTrue(inside("2027-01-02T23:30", FROM, TO));
        assertTrue(inside("2027-01-03T06:59:59", FROM, TO));
        assertFalse(inside("2027-01-03T07:00", FROM, TO));
    }

    @Test public void withinOneDay() {
        assertTrue(inside("2027-01-02T13:00", 13 * 60, 15 * 60));
        assertFalse(inside("2027-01-02T15:00", 13 * 60, 15 * 60));
        assertFalse(inside("2027-01-02T01:00", 13 * 60, 15 * 60));
    }

    @Test public void sameTimesAreNoNight() { for (String t : new String[]{"T06:59", "T07:00", "T07:01"}) assertFalse(inside("2027-01-02" + t, TO, TO)); }

    /** On 31 October 2027 the hour from two to three comes twice. */
    @Test public void endedNightStaysEnded() {
        long end = at("2027-10-31T02:30"), hour = 3_600_000;
        assertTrue(NightPlan.inside(end - 60_000, FROM, 2 * 60 + 30, ZONE));
        for (long now = end; now < end + 3 * hour; now += 60_000) assertFalse(NightPlan.inside(now, FROM, 2 * 60 + 30, ZONE));
    }

    /** All year round, with hours inside both clock changes: the alarm at the next end finds the night over. */
    @Test public void everyEndEndsTheNight() {
        long now = at("2027-01-01T12:00");
        for (int i = 0; i < 740; i++) {
            long next = NightPlan.next(now, FROM, 2 * 60 + 30, ZONE);
            assertTrue(next > now);
            assertEquals(NightPlan.inside(next, FROM, 2 * 60 + 30, ZONE), !NightPlan.inside(now, FROM, 2 * 60 + 30, ZONE));
            now = next;
        }
    }

    /** One night has one beginning, before and after midnight. */
    @Test public void beginning() {
        assertEquals(at("2027-01-02T23:30"), NightPlan.began(at("2027-01-02T23:30"), FROM, ZONE));
        assertEquals(at("2027-01-02T23:30"), NightPlan.began(at("2027-01-03T06:00"), FROM, ZONE));
    }

    @Test public void nextChange() {
        assertEquals(at("2027-01-02T23:30"), NightPlan.next(at("2027-01-02T12:00"), FROM, TO, ZONE));
        assertEquals(at("2027-01-03T07:00"), NightPlan.next(at("2027-01-02T23:30"), FROM, TO, ZONE));
        assertEquals(at("2027-01-03T23:30"), NightPlan.next(at("2027-01-03T07:00"), FROM, TO, ZONE));
    }

    /** The hour that is skipped in spring and the one that comes twice in autumn: always a change that lies ahead. */
    @Test public void clockChange() {
        for (String day : new String[]{"2027-03-28", "2027-10-31"}) for (int h = 0; h < 24; h++) {
            long now = at(day + String.format(java.util.Locale.ROOT, "T%02d:15", h));
            assertTrue(NightPlan.next(now, 2 * 60 + 30, 3 * 60, ZONE) > now);
        }
    }

    @Test public void onlyWhatIsOn() {
        assertEquals(Set.of("WIFI", "LOCATION"), Night.on("WIFI 2\nBLUETOOTH 0\nLOCATION true\nDATA null\n@end\n"));
        assertEquals(Set.of(), Night.on("WIFI 0\nBLUETOOTH 0\nLOCATION false\nDATA 0\n@end"));
        assertNull(Night.on(null));
        assertNull(Night.on("WIFI 1\n"));
    }

    @Test public void commands() {
        assertEquals("", Night.command(Set.of(), false));
        assertEquals("cmd wifi set-wifi-enabled disabled && echo \"@done WIFI\"; ", Night.command(Set.of("WIFI"), false));
    }

    /** Right after a start a service can be missing. Its radio is not done, and the others still are. */
    @Test public void failedCommand() throws Exception {
        String phone = "cmd() { echo \"$1: answer\"; [ $1 != bluetooth_manager ]; }; svc() { return 0; }; ";
        Set<String> all = Set.of("WIFI", "BLUETOOTH", "LOCATION", "DATA");
        for (boolean on : new boolean[]{true, false}) assertEquals(Set.of("WIFI", "LOCATION", "DATA"), Night.done(RealShell.run(phone + Night.command(all, on))));
        assertEquals(Set.of(), Night.done(null));
    }
}
