package vince.hub;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class PowerModeTest {
    @Test public void recognizesTheLimits() {
        for (PowerMode m : PowerMode.values()) assertEquals(m, PowerMode.parse(m.min + "\n" + m.max + "\n1036800\n"));
        assertNull(PowerMode.parse("652800\n1036800\n652800\n"));
    }

    @Test public void unreadable() {
        assertArrayEquals(new int[]{1, 2, 3}, PowerMode.frequencies(" 1\n2\n3 "));
        for (String s : new String[]{null, "", "1\n2", "cat: a: Permission denied"}) assertNull(PowerMode.frequencies(s));
    }
}
