package vince.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.charset.StandardCharsets;

public class SystemFilesTest {
    @Test public void countsEntries() {
        assertEquals(0, SystemFiles.entries(new byte[0]));
        assertEquals(2, SystemFiles.entries("a  /x\nclosed  /y\n".getBytes(StandardCharsets.UTF_8)));
    }

    @Test public void countsDifferencesWithoutTitles() {
        assertEquals(0, SystemFiles.differences(""));
        assertEquals(3, SystemFiles.differences("Changed\n/system/a\n/system/b c\n\nAdded\n/product/d"));
    }

    @Test public void whatCountsAsBad() {
        assertFalse(new SystemFiles.State(true, true, 9, "1", 1, 0, "").bad());
        assertTrue(new SystemFiles.State(true, true, 9, "1", 1, 0, "Changed\n/a").bad());
        assertTrue(new SystemFiles.State(true, false, 9, "1", 0, 0, "").bad());
        assertTrue(new SystemFiles.State(false, false, 0, "", 0, 0, "").bad());
    }

    @Test public void findingIsToldOnce() {
        SystemFiles.State s = new SystemFiles.State(true, true, 9, "1", 1, 0, "Changed\n/a");
        // Checked, but nobody has seen it.
        assertTrue(s.toTell(""));
        assertFalse(s.toTell(s.key()));
        assertTrue(new SystemFiles.State(true, true, 9, "2", 1, 0, "Changed\n/a").toTell(s.key()));
        assertTrue(new SystemFiles.State(true, true, 9, "1", 1, 0, "Changed\n/a\n/b").toTell(s.key()));
        assertFalse(new SystemFiles.State(true, true, 9, "1", 1, 0, "").toTell(""));
        SystemFiles.State unsigned = new SystemFiles.State(true, false, 9, "1", 0, 0, "");
        assertTrue(unsigned.toTell(unsigned.key()));
    }
}
