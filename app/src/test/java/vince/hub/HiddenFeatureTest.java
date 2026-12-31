package vince.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class HiddenFeatureTest {
    @Test public void switches() {
        String s = "ONE_HANDED 1\nEXTRA_DIM 0\nNETWORK_SPEED 3\nFLASH null\nHISTORY Error: closed\nSUPPORTED true\n";
        assertEquals(true, HiddenFeature.ONE_HANDED.parse(s));
        assertEquals(false, HiddenFeature.EXTRA_DIM.parse(s));
        assertEquals(true, HiddenFeature.NETWORK_SPEED.parse(s));
        assertEquals(false, HiddenFeature.FLASH.parse(s));
        assertNull(HiddenFeature.HISTORY.parse(s));
        assertNull(HiddenFeature.ONE_HANDED.parse(s.replace("true", "false")));
        assertNull(HiddenFeature.FLASH.parse(null));
    }

    @Test public void commands() {
        assertEquals("settings --lineage put secure network_traffic_mode 3; ", HiddenFeature.NETWORK_SPEED.writeCommand(true));
        assertEquals("settings put system camera_flash_notification 0; ", HiddenFeature.FLASH.writeCommand(false));
        String all = HiddenFeature.readAll();
        for (HiddenFeature f : HiddenFeature.values()) assertEquals(f.name(), f.setting != null, all.contains("echo \"" + f.name() + " "));
        assertTrue(all.contains("settings --lineage get secure network_traffic_mode "));
    }
}
