package vince.hub;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class BackupStoreTest {
    @Test public void certificateSurvivesTheBackup() {
        byte[] b = new byte[32];
        for (int i = 0; i < 32; i++) b[i] = (byte) (i * 8 + 7);
        assertEquals(64, BackupStore.hex(b).length());
        assertArrayEquals(b, BackupStore.digest(BackupStore.hex(b)));
    }

    /** An app must never count as the same one because its certificate could not be read. */
    @Test public void refusesAnythingElse() {
        for (String s : new String[]{"", "none", "a".repeat(63), "a".repeat(65), "A".repeat(64), "g".repeat(64), "a".repeat(64) + "\n", "-1".repeat(32)})
            assertNull(s, BackupStore.digest(s));
    }
}
