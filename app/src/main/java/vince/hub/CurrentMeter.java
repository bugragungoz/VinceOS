package vince.hub;

/**
 * Learns the unit and sign of CURRENT_NOW from the readings.
 * Android specifies µA with positive meaning charging; some kernels report mA or the opposite sign.
 */
final class CurrentMeter {
    static final int UNKNOWN = 0, MA = 1, UA = 2;
    /** Would be 20 A in mA, so it can only be µA. */
    private static final int UA_MIN = 20000;
    private static final int VOTES_MIN = 3, VOTES_MAX = 20;

    private int unit, votes, smallCount, lastLevel = -1;

    CurrentMeter(String saved) {
        try {
            String[] p = saved.split(",");
            unit = Math.max(UNKNOWN, Math.min(UA, Integer.parseInt(p[0])));
            votes = clamp(Integer.parseInt(p[1]));
        } catch (RuntimeException e) { unit = UNKNOWN; votes = 0; }
    }

    String encode() { return unit + "," + votes; }

    /** charging: Android reports "charging", not full or paused. */
    void add(long raw, boolean charging, int level) {
        long b = Math.abs(raw);
        if (invalid(raw)) return;
        if (b >= UA_MIN) unit = UA;
        else if (unit == UNKNOWN && charging && level < 90) {
            // Steadily small numbers while the battery should fill fast: mA. One large value corrects this later.
            smallCount = b >= 50 ? smallCount + 1 : 0;
            if (smallCount >= 6) unit = MA;
        }
        Integer m = magnitude(raw);
        if (charging && m != null && m >= 50) {
            int direction = raw > 0 ? 1 : -1;
            // A rising level proves current flows into the battery; stronger evidence than the status.
            votes = clamp(votes + direction * (lastLevel >= 0 && level > lastLevel ? 5 : 1));
        }
        lastLevel = level;
    }

    /** Unsigned mA, or null while the unit is unknown. */
    Integer magnitude(long raw) {
        if (invalid(raw) || unit == UNKNOWN) return null;
        return (int) Math.round(Math.abs(raw) / (unit == UA ? 1000.0 : 1.0));
    }

    boolean directionKnown() { return Math.abs(votes) >= VOTES_MIN; }

    /** mA, positive into the battery. Positive while the direction is unknown, see directionKnown. */
    Integer current(long raw) {
        Integer m = magnitude(raw);
        return m == null ? null : directionKnown() && Long.signum(raw) != Integer.signum(votes) ? -m : m;
    }

    private static boolean invalid(long raw) { return raw == Long.MIN_VALUE || raw == Integer.MIN_VALUE || Math.abs(raw) > 20_000_000L; }

    private static int clamp(int x) { return Math.max(-VOTES_MAX, Math.min(VOTES_MAX, x)); }

    /** Some kernels report V or µV. Converts to mV, 0 if implausible. */
    static int millivolts(int v) {
        if (v >= 2_500_000 && v <= 20_000_000) v /= 1000;
        else if (v >= 3 && v <= 20) return 0;
        return v >= 2500 && v <= 20000 ? v : 0;
    }

    /**
     * Minutes until full, or -1. Uses Android's estimate (ms) first, else remaining charge / current.
     * counter: charge in the battery (µAh).
     */
    static int minutesLeft(long systemMs, long counter, int level, Integer current) {
        if (level >= 100) return 0;
        if (systemMs > 0) return (int) Math.min(Integer.MAX_VALUE, Math.round(systemMs / 60000.0));
        if (current == null || current < 100 || level < 5 || counter < 50_000 || counter > 20_000_000) return -1;
        double remaining = counter / 1000.0 * (100 - level) / level;
        return (int) Math.round(remaining / current * 60);
    }

    /** One alert per limit while plugged in. */
    static final class Alert {
        private boolean levelDone, heatDone;

        Alert(String saved) { levelDone = saved.contains("l"); heatDone = saved.contains("h"); }

        String encode() { return (levelDone ? "l" : "") + (heatDone ? "h" : ""); }

        boolean levelReached(int now, int target) {
            if (now < target) { levelDone = false; return false; }
            boolean u = !levelDone;
            levelDone = true;
            return u;
        }

        /** Tenths of a degree. Re-arms after cooling by 3 degrees. */
        boolean heatReached(int now, int limit) {
            if (now <= limit - 30) heatDone = false;
            if (now < limit || heatDone) return false;
            heatDone = true;
            return true;
        }
    }
}
