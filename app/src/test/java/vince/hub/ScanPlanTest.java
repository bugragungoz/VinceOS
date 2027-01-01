package vince.hub;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.time.LocalDateTime;
import java.time.ZoneId;

public class ScanPlanTest {
    private static final ZoneId ZONE = ZoneId.of("Europe/Berlin");

    private static long at(String t) { return LocalDateTime.parse(t).atZone(ZONE).toInstant().toEpochMilli(); }
    private static void next(String expected, long last, String now, int days, int minute) { assertEquals(at(expected), ScanPlan.next(last, at(now), days, minute, ZONE)); }

    @Test public void firstScanIsTheNextNight() {
        next("2026-12-31T03:00", 0, "2026-12-30T20:00", 7, 180);
        next("2026-12-31T03:00", 0, "2026-12-31T02:59", 1, 180);
        next("2027-01-01T03:00", 0, "2026-12-31T03:00", 1, 180);
    }

    @Test public void repeatsOnTheChosenDay() {
        next("2027-01-01T03:00", at("2026-12-31T03:04"), "2026-12-31T03:04", 1, 180);
        next("2027-01-07T23:30", at("2026-12-31T03:04"), "2027-01-02T10:00", 7, 23 * 60 + 30);
    }

    @Test public void makesUpForAMissedScan() { next("2027-01-02T10:30", at("2026-12-31T03:00"), "2027-01-02T10:00", 1, 180); }

    @Test public void clockSetBackDoesNotHideNewApps() {
        assertEquals(100, ScanPlan.since(100, 100));
        assertEquals(0, ScanPlan.since(101, 100));
    }

    @Test public void survivesClockChanges() {
        next("2026-12-31T03:00", at("2030-01-01T03:00"), "2026-12-30T10:00", 1, 180);
        // 02:30 does not exist on the day summer time starts.
        next("2027-03-28T03:30", at("2027-03-27T02:30"), "2027-03-27T12:00", 1, 150);
    }

    @Test public void onlyAFullScanIsClean() {
        assertEquals(ScanPlan.Result.NEVER, ScanPlan.result(0, 0, false));
        assertEquals(ScanPlan.Result.APPS_ONLY, ScanPlan.result(5, 0, true));
        assertEquals(ScanPlan.Result.CLEAN, ScanPlan.result(5, 0, false));
        // Also from a look at new apps, before any full scan.
        for (long last : new long[]{0, 5}) for (boolean apps : new boolean[]{true, false}) assertEquals(ScanPlan.Result.FOUND, ScanPlan.result(last, 1, apps));
    }
}
