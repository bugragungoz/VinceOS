package vince.hub;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/** When the next automatic scan is due. */
final class ScanPlan {
    static final int[] DAYS = {1, 2, 3, 7, 14, 30};
    static final int DEFAULT_DAYS = 1, DEFAULT_MINUTE = 3 * 60;

    private ScanPlan() {}

    enum Result { NEVER, FOUND, APPS_ONLY, CLEAN }

    /** What may be said about the last scan. appsOnly: the files could not be read, so it is not clean. */
    static Result result(long last, int hits, boolean appsOnly) {
        return hits > 0 ? Result.FOUND : last == 0 ? Result.NEVER : appsOnly ? Result.APPS_ONLY : Result.CLEAN;
    }

    /** False also for a time that lies ahead: the clock was set back. */
    static boolean recent(long then, long now, long age) { return then > 0 && then <= now && now - then <= age; }

    /** Start of the look at new apps. An end of the last look that lies ahead says nothing: the clock was set back. */
    static long since(long until, long now) { return until > now ? 0 : until; }

    /**
     * last: day of the last automatic scan in milliseconds, 0 for none; minute: of the day. A scan missed while the phone was
     * off is made up for half an hour from now, when the phone has settled.
     */
    static long next(long last, long now, int days, int minute, ZoneId zone) {
        ZonedDateTime n = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(now), zone);
        LocalTime at = LocalTime.of(minute / 60, minute % 60);
        // A clock that was set back must not stop the scans.
        if (last <= 0 || last > now) {
            ZonedDateTime t = LocalDateTime.of(n.toLocalDate(), at).atZone(zone);
            return (t.isAfter(n) ? t : LocalDateTime.of(n.toLocalDate().plusDays(1), at).atZone(zone)).toInstant().toEpochMilli();
        }
        long due = LocalDateTime.of(java.time.Instant.ofEpochMilli(last).atZone(zone).toLocalDate().plusDays(days), at).atZone(zone).toInstant().toEpochMilli();
        return Math.max(due, due < now ? now + 30 * 60_000L : due);
    }
}
