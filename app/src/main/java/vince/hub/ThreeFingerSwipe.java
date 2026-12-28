package vince.hub;

import java.util.Arrays;
import java.util.function.IntSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Detects a three-finger swipe down from raw touch events (multitouch protocol B). No Android dependency. */
final class ThreeFingerSwipe {
    /** Three fingers must land within LAND_MS, then move FRACTION of the screen's long side within SWIPE_MS. */
    static final int LAND_MS = 200, SWIPE_MS = 800, COOLDOWN_MS = 1000;
    static final double FRACTION = 0.15;

    private static final int SYN = 0, KEY = 1, ABS = 3, REPORT = 0, DROPPED = 3, TOUCH = 0x14a,
            SLOT = 0x2f, X = 0x35, Y = 0x36, TRACKING_ID = 0x39, UNSET = Integer.MIN_VALUE;
    private static final int IDLE = 0, COUNTING = 1, SWIPING = 2, DONE = 3;

    /** The touch panel in `getevent -p` output. */
    static final class Panel {
        String path;
        int slots, slot, minX, maxX, minY, maxY;
        boolean direct;

        /** Selects by capability, not by name or number; a direct-input panel wins. */
        static Panel parse(String output) {
            Panel candidate = null;
            for (String b : output.split("add device \\d+: ")) {
                Panel p = new Panel();
                int[] y = axis(b, "002f"), px = axis(b, "0035"), py = axis(b, "0036");
                if (!b.startsWith("/dev/input/") || y == null || px == null || py == null || axis(b, "0039") == null) continue;
                if (px[2] <= px[1] || py[2] <= py[1]) continue;
                p.path = b.split("\\s", 2)[0];
                p.slot = y[0]; p.slots = y[2] + 1;
                p.minX = px[1]; p.maxX = px[2]; p.minY = py[1]; p.maxY = py[2];
                p.direct = b.contains("INPUT_PROP_DIRECT");
                if (candidate == null || p.direct && !candidate.direct) candidate = p;
            }
            return candidate;
        }

        private static int[] axis(String b, String code) {
            Matcher m = Pattern.compile("\\b" + code + "\\s*: value (-?\\d+), min (-?\\d+), max (-?\\d+)").matcher(b);
            return m.find() ? new int[]{Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3))} : null;
        }
    }

    private final Panel p;
    private final int width, height;
    private final IntSupplier rotation;
    private final int[] ids, x, y;
    private final double[] startX, startY;
    private final boolean[] fresh;
    private int slot, state = IDLE, maxFingers, turn;
    private long firstMs, threeMs, lastMs = Long.MIN_VALUE / 2;
    private boolean dropped, replaced;
    /** On-screen position of one finger of the detected swipe. */
    float screenX, screenY;

    /** width and height: portrait pixels. rotation: a Surface.ROTATION_* value. */
    ThreeFingerSwipe(Panel p, int width, int height, IntSupplier rotation) {
        this.p = p; this.width = width; this.height = height; this.rotation = rotation;
        int n = p.slots;
        ids = new int[n]; x = new int[n]; y = new int[n];
        startX = new double[n]; startY = new double[n]; fresh = new boolean[n];
        Arrays.fill(x, UNSET);
        Arrays.fill(y, UNSET);
        reset();
        slot = p.slot;
    }

    /** Handles one event; true once, when the swipe completes. */
    boolean event(long ms, int type, int code, int value) {
        if (type == SYN && code == DROPPED) { dropped = true; return false; }
        if (dropped) {
            // Events were lost, so fingers and slot are unknown: start over at the next touch.
            if (type == SYN && code == REPORT) { reset(); dropped = false; }
            return false;
        }
        if (type == SYN && code == REPORT) return frame(ms);
        if (type == KEY && code == TOUCH && value == 0) Arrays.fill(ids, -1);
        if (type != ABS) return false;
        if (code == SLOT) { slot = value; return false; }
        if (slot < 0 || slot >= ids.length) return false;
        // The kernel omits unchanged values: x and y stay valid in a slot after the finger lifts.
        if (code == X) x[slot] = value;
        else if (code == Y) y[slot] = value;
        else if (code == TRACKING_ID) {
            if (value >= 0) {
                if (ids[slot] >= 0 && ids[slot] != value) replaced = true;
                fresh[slot] = true;
            }
            ids[slot] = value;
        }
        return false;
    }

    private void reset() {
        Arrays.fill(ids, -1);
        slot = -1; state = IDLE; replaced = false;
    }

    private boolean frame(long ms) {
        int n = 0;
        boolean incomplete = false;
        for (int i = 0; i < ids.length; i++) {
            if (ids[i] < 0) { fresh[i] = false; continue; }
            n++;
            incomplete |= x[i] == UNSET || y[i] == UNSET;
            if (fresh[i]) { startX[i] = pixelX(i); startY[i] = pixelY(i); fresh[i] = false; }
        }
        boolean broken = replaced;
        replaced = false;
        if (n == 0) { state = IDLE; maxFingers = 0; return false; }
        if (state == IDLE) { state = COUNTING; firstMs = ms; maxFingers = 0; }
        if (state == DONE) return false;
        if (broken || incomplete || n > 3 || n < maxFingers) { state = DONE; return false; }
        maxFingers = n;
        if (n < 3) return false;
        if (state == COUNTING) {
            if (ms - firstMs > LAND_MS || ms - lastMs < COOLDOWN_MS) { state = DONE; return false; }
            state = SWIPING; threeMs = ms; turn = rotation.getAsInt();
        }
        if (ms - threeMs > SWIPE_MS) { state = DONE; return false; }
        double threshold = FRACTION * Math.max(width, height);
        int finger = -1;
        for (int i = 0; i < ids.length; i++) {
            if (ids[i] < 0) continue;
            double dx = pixelX(i) - startX[i], dy = pixelY(i) - startY[i];
            double down = turn == 0 ? dy : turn == 1 ? -dx : turn == 2 ? -dy : dx;
            if (down < threshold || Math.abs(turn % 2 == 0 ? dx : dy) > down) return false;
            finger = i;
        }
        double a = pixelX(finger), b = pixelY(finger);
        screenX = (float) (turn == 0 ? a : turn == 1 ? b : turn == 2 ? width - 1 - a : height - 1 - b);
        screenY = (float) (turn == 0 ? b : turn == 1 ? width - 1 - a : turn == 2 ? height - 1 - b : a);
        state = DONE; lastMs = ms;
        return true;
    }

    private double pixelX(int i) { return ((double) x[i] - p.minX) * width / (p.maxX - p.minX + 1.0); }
    private double pixelY(int i) { return ((double) y[i] - p.minY) * height / (p.maxY - p.minY + 1.0); }
}
