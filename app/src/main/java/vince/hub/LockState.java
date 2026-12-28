package vince.hub;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Tracks which locked apps are currently open. No Android dependency; times in ms. */
final class LockState {
    private static final long FOREGROUND = Long.MAX_VALUE;
    private final Set<String> locked = new HashSet<>();
    /** Unlocked package: FOREGROUND, or the time it was left. */
    private final Map<String, Long> open = new HashMap<>();
    private long relockMs;

    /** relockMs 0: open until the screen turns off. Otherwise open that long after leaving the app. */
    void configure(Set<String> packages, long relockMs) {
        locked.clear();
        locked.addAll(packages);
        open.keySet().retainAll(locked);
        this.relockMs = relockMs;
    }

    void unlocked(String pkg, long now) { if (locked.contains(pkg)) open.put(pkg, now); }

    void screenOff(long now) {
        if (relockMs == 0) open.clear();
        else foreground(new HashSet<>(), now);
    }

    void expire(long now) {
        open.entrySet().removeIf(e -> relockMs > 0 && e.getValue() != FOREGROUND && now - e.getValue() > relockMs);
    }

    /** Reports the visible packages; call expire first. */
    void foreground(Set<String> packages, long now) {
        for (Map.Entry<String, Long> e : open.entrySet()) {
            if (packages.contains(e.getKey())) e.setValue(FOREGROUND);
            else if (e.getValue() == FOREGROUND) e.setValue(now);
        }
    }

    boolean mustAsk(String pkg) { return locked.contains(pkg) && !open.containsKey(pkg); }
}
