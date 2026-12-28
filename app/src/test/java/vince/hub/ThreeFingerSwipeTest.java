package vince.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ThreeFingerSwipeTest {
    private static final String GETEVENT = "add device 1: /dev/input/event1\n  name:     \"gpio-keys\"\n  events:\n    KEY (0001): 0072 0073\n"
            + "add device 2: /dev/input/event4\n  name:     \"synaptics_dsx_v21\"\n  events:\n    KEY (0001): 008f  014a\n"
            + "    ABS (0003): 002f  : value 0, min 0, max 9, fuzz 0, flat 0, resolution 0\n"
            + "                0035  : value 0, min 0, max 1079, fuzz 0, flat 0, resolution 0\n"
            + "                0036  : value 0, min 0, max 2159, fuzz 0, flat 0, resolution 0\n"
            + "                0039  : value 0, min 0, max 65535, fuzz 0, flat 0, resolution 0\n  input props:\n    INPUT_PROP_DIRECT\n"
            + "add device 3: /dev/input/event5\n  name:     \"other\"\n  events:\n    ABS (0003): 0035  : value 0, min 0, max 9, fuzz 0, flat 0, resolution 0\n";

    /** Fingers as {x0, y0, x1, y1}. */
    private static final int[][] DOWN = {{300, 600, 310, 1200}, {500, 550, 500, 1150}, {700, 600, 690, 1200}};
    private static final int[][] UP = {{300, 1200, 300, 600}, {500, 1200, 500, 600}, {700, 1200, 700, 600}};
    private static final int[][] RIGHT = {{300, 600, 900, 610}, {300, 1000, 900, 1000}, {300, 1400, 900, 1390}};
    private static final int[][] LEFT = {{900, 610, 300, 600}, {900, 1000, 300, 1000}, {900, 1390, 300, 1400}};

    /** Sends events like the kernel: unchanged slots and values are left out. */
    private static class Stream {
        final ThreeFingerSwipe swipe;
        final int[] x = new int[10], y = new int[10];
        long t = 1000;
        int slot = 0, id = 1, fingers, hits;

        Stream(int rotation) { swipe = new ThreeFingerSwipe(ThreeFingerSwipe.Panel.parse(GETEVENT), 1080, 2160, () -> rotation); }

        void send(int type, int code, int value) { if (swipe.event(t, type, code, value)) hits++; }
        void select(int s) { if (s != slot) { send(3, 0x2f, s); slot = s; } }
        void move(int s, int a, int b) {
            select(s);
            if (x[s] != a) send(3, 0x35, x[s] = a);
            if (y[s] != b) send(3, 0x36, y[s] = b);
        }
        void press(int s, int a, int b) {
            select(s);
            send(3, 0x39, id++);
            if (fingers++ == 0) send(1, 0x14a, 1);
            move(s, a, b);
        }
        void lift(int s) {
            select(s);
            send(3, 0x39, -1);
            if (--fingers == 0) send(1, 0x14a, 0);
        }
        void frame(int ms) { send(0, 0, 0); t += ms; }

        /** One step takes 10 ms. */
        void drag(int landGap, int steps, int[]... p) {
            for (int i = 0; i < p.length; i++) { press(i, p[i][0], p[i][1]); frame(landGap); }
            for (int a = 1; a <= steps; a++) {
                for (int i = 0; i < p.length; i++)
                    move(i, p[i][0] + (p[i][2] - p[i][0]) * a / steps, p[i][1] + (p[i][3] - p[i][1]) * a / steps);
                frame(10);
            }
            for (int i = 0; i < p.length; i++) lift(i);
            frame(10);
        }
    }

    private static int count(int rotation, int landGap, int steps, int[]... p) {
        Stream s = new Stream(rotation);
        s.drag(landGap, steps, p);
        return s.hits;
    }

    @Test public void findsPanelByCapability() {
        ThreeFingerSwipe.Panel p = ThreeFingerSwipe.Panel.parse(GETEVENT);
        assertEquals("/dev/input/event4", p.path);
        assertEquals(10, p.slots);
        assertEquals(1079, p.maxX);
        assertEquals(2159, p.maxY);
        assertTrue(p.direct);
    }

    @Test public void noPanel() { assertNull(ThreeFingerSwipe.Panel.parse("add device 1: /dev/input/event1\n  name: \"key\"\n")); }

    @Test public void swipeDownHitsOnce() { assertEquals(1, count(0, 20, 30, DOWN)); }
    @Test public void swipeUp() { assertEquals(0, count(0, 20, 30, UP)); }
    @Test public void twoFingers() { assertEquals(0, count(0, 20, 30, DOWN[0], DOWN[1])); }
    @Test public void fourFingers() { assertEquals(0, count(0, 20, 30, DOWN[0], DOWN[1], DOWN[2], new int[]{900, 600, 900, 1200})); }
    @Test public void pinch() {
        assertEquals(0, count(0, 20, 30, new int[]{300, 400, 480, 900}, new int[]{700, 400, 560, 900}, new int[]{500, 1500, 500, 1000}));
    }
    @Test public void sideways() {
        assertEquals(0, count(0, 20, 30, new int[]{100, 600, 700, 640}, new int[]{100, 800, 700, 840}, new int[]{100, 1000, 700, 1040}));
    }
    @Test public void tooShort() {
        assertEquals(0, count(0, 20, 30, new int[]{300, 600, 300, 800}, new int[]{500, 600, 500, 800}, new int[]{700, 600, 700, 800}));
    }
    @Test public void tooSlow() { assertEquals(0, count(0, 20, 300, DOWN)); }
    @Test public void fingersLandTooLate() { assertEquals(0, count(0, 150, 30, DOWN)); }

    @Test public void rotated90() {
        assertEquals(1, count(1, 20, 30, LEFT));
        assertEquals(0, count(1, 20, 30, RIGHT));
        assertEquals(0, count(1, 20, 30, DOWN));
    }
    @Test public void rotated270() {
        assertEquals(1, count(3, 20, 30, RIGHT));
        assertEquals(0, count(3, 20, 30, LEFT));
    }
    @Test public void rotated180() { assertEquals(1, count(2, 20, 30, UP)); }

    @Test public void positionOnRotatedScreen() {
        Stream s = new Stream(1);
        s.drag(20, 30, LEFT);
        assertTrue(s.swipe.screenX > 1300 && s.swipe.screenX < 1450);
        assertTrue(s.swipe.screenY > 300 && s.swipe.screenY < 780);
    }

    @Test public void cooldown() {
        Stream s = new Stream(0);
        s.drag(20, 30, DOWN);
        s.drag(20, 30, DOWN);
        assertEquals(1, s.hits);
        s.t += 2000;
        s.drag(20, 30, DOWN);
        assertEquals("unchanged values were not sent again", 2, s.hits);
    }

    @Test public void droppedEventsCancelAndRecover() {
        Stream s = new Stream(0);
        for (int i = 0; i < 3; i++) { s.press(i, DOWN[i][0], 600); s.frame(20); }
        s.send(0, 3, 0);
        for (int k = 1; k <= 30; k++) { for (int i = 0; i < 3; i++) s.move(i, DOWN[i][0], 600 + 20 * k); s.frame(10); }
        assertEquals(0, s.hits);
        for (int i = 0; i < 3; i++) s.lift(i);
        s.frame(10);
        s.t += 500;
        s.drag(20, 30, DOWN);
        assertEquals(1, s.hits);
    }
}
