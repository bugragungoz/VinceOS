package vince.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static vince.hub.BatteryRules.FULL;
import static vince.hub.BatteryRules.NONE;
import static vince.hub.BatteryRules.PARTIAL;

import org.junit.Test;

import java.util.Map;
import java.util.Set;

import vince.hub.BatteryRules.Saved;
import vince.hub.BatteryRules.State;

public class BatteryRulesTest {
    private static final String OUTPUT = "@bucket\ncom.a.b: 40\ncom.c.d: 45\ncom.e.f: 5\n@restricted\ncom.c.d\n"
            + "@exempt\nsystem-excidle,com.gms.x,10100\nsystem,com.sys.x,10101\nuser,com.e.f,10102\n"
            + "@roles\nNo operations.\ncom.kb.x/.Ime\ncom.er.x/com.er.x.S:com.er.y/.T\nnull\n@listeners\ncom.w.x/.L\n@end\n";
    private static final Saved STRICT = new Saved(BatteryRules.STRICT, 10102, new State(20, false, true), false);

    @Test public void packageNames() {
        for (String p : new String[]{"com.a", "com.a_b.C9", "com.a.", "com..a", ".com.a"}) assertTrue(p, BatteryRules.valid(p));
        for (String p : new String[]{"", null, "a", "com.a;reboot", "com.a b", "com.a\nx", "com.a\n", "-r.a", "com.$(id)", "com.9a"})
            assertFalse(p, BatteryRules.valid(p));
        assertThrows(IllegalArgumentException.class, () -> BatteryRules.applyCommand("a;b", STRICT));
    }

    @Test public void parsesState() {
        BatteryRules.Table t = BatteryRules.parse(OUTPUT);
        assertEquals(40, t.state("com.a.b").bucket);
        assertTrue(t.state("com.c.d").restricted);
        assertTrue(t.state("com.e.f").exempt);
        assertEquals(2, t.systemExempt.size());
        assertEquals(3, t.roleHolders.size());
        assertEquals(Set.of("com.w.x"), t.listeners);
    }

    @Test public void incompleteOutput() {
        assertNull(BatteryRules.parse(OUTPUT.replace("@end\n", "")));
        assertNull(BatteryRules.parse("ERROR: x"));
        assertNull(BatteryRules.parse(null));
    }

    /** The parser and the command must use the same section names. */
    @Test public void commandPrintsEverySection() {
        for (String s : new String[]{"@bucket", "@restricted", "@exempt", "@roles", "@listeners", "@end"})
            assertTrue(s, BatteryRules.readCommand().contains("echo " + s));
    }

    @Test public void savedState() {
        assertEquals(STRICT.encode(), Saved.decode(STRICT.encode()).encode());
        for (String s : new String[]{"", "x", "9|1|1|1|1|1", "1|2|3"}) assertNull(s, Saved.decode(s));
    }

    @Test public void matching() {
        assertEquals(FULL, BatteryRules.match(STRICT, new State(45, true, false)));
        assertEquals("used meanwhile", PARTIAL, BatteryRules.match(STRICT, new State(10, true, false)));
        assertEquals("not restricted", NONE, BatteryRules.match(STRICT, new State(45, false, false)));
        Saved save = STRICT.withLevel(BatteryRules.SAVE), normal = STRICT.withLevel(BatteryRules.NORMAL);
        assertEquals(FULL, BatteryRules.match(save, new State(40, false, false)));
        assertEquals("still restricted", NONE, BatteryRules.match(save, new State(40, true, false)));
        assertEquals(FULL, BatteryRules.match(normal, new State(5, false, true)));
        assertEquals("exemption missing", NONE, BatteryRules.match(normal, new State(20, false, false)));
    }

    @Test public void warnings() {
        assertEquals(R.string.warn_bank, BatteryRules.warning("com.garanti.cepsubesi", "Garanti BBVA", false, false));
        for (String p : new String[] {"com.pozitron.iscep", "com.kuveytturk.mobil", "com.teb"})
            assertEquals(p, R.string.warn_bank, BatteryRules.warning(p, "", false, false));
        assertEquals(R.string.warn_chat, BatteryRules.warning("com.whatsapp", "WhatsApp", true, false));
        assertEquals(R.string.warn_auth, BatteryRules.warning("com.google.android.apps.authenticator2", "Authenticator", false, false));
        assertEquals(R.string.warn_alarm, BatteryRules.warning("com.x.y", "Uyandır", true, false));
        assertEquals(0, BatteryRules.warning("com.king.candy", "Candy", false, false));
    }

    @Test public void backgroundUsage() {
        assertEquals(Map.of(10123, 1.5), BatteryRules.usage(
                "    UID u0a123: 4.10 fg: 1.20 (3m 2s 1ms) bg: 0.900 (1h 2m) fgs: 0.5 cached: 0.1\n    UID u0a7: 3.0 fg: 3.0 (1s)\n    UID 1000: 9 bg: 9\n"));
    }
}
