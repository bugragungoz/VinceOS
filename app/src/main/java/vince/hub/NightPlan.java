package vince.hub;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/** The hours of the sleep mode. from and to are minutes of the day; the same value twice is no night at all. */
final class NightPlan {
    static final int DEFAULT_FROM = 23 * 60 + 30, DEFAULT_TO = 7 * 60;

    private NightPlan() {}

    static boolean inside(long now, int from, int to, ZoneId zone) {
        int m = ZonedDateTime.ofInstant(Instant.ofEpochMilli(now), zone).toLocalTime().toSecondOfDay() / 60;
        // The second part only matters in the hour that comes twice in autumn: a night that has ended does not begin again.
        return (from <= to ? m >= from && m < to : m >= from || m < to) && began(now, from, zone) > began(now, to, zone);
    }

    /** The last time the clock showed this minute of the day, such as the beginning of the night that runs now. */
    static long began(long now, int minute, ZoneId zone) {
        LocalDate day = Instant.ofEpochMilli(now).atZone(zone).toLocalDate();
        long today = at(day, minute, zone);
        return today <= now ? today : at(day.minusDays(1), minute, zone);
    }

    /** The next beginning or end. */
    static long next(long now, int from, int to, ZoneId zone) { return Math.min(after(now, from, zone), after(now, to, zone)); }

    private static long after(long now, int minute, ZoneId zone) {
        LocalDate day = Instant.ofEpochMilli(now).atZone(zone).toLocalDate();
        long today = at(day, minute, zone);
        return today > now ? today : at(day.plusDays(1), minute, zone);
    }

    private static long at(LocalDate day, int minute, ZoneId zone) {
        return day.atTime(LocalTime.of(minute / 60, minute % 60)).atZone(zone).toInstant().toEpochMilli();
    }
}
