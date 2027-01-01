package vince.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.List;

public class AppListsTest {
    private static final String CERTIFICATE = "31a6ececd97cf39bc4126b8745cd94a7c30bf81c", APK = "b21a2162c5bc9340671840618f236d2655d1107bdc2a203a2ad6f2a00df0081e";

    @Test public void readsNamedFamilies() {
        AppLists.Table t = new AppLists.Table();
        t.read("# list\n- name: TheTruthSpy\n  names:\n  - Other name\n  packages:\n  - com.apspy.app\n    - com.fone # old\n  certificates:\n  - "
                + CERTIFICATE.toUpperCase() + " \n  websites:\n  - thetruthspy.com\n  c2:\n    ips:\n    - 1.2.3.4\n    domains:\n    - a.example.com\n"
                + "- name: 'Second'\n  packages:\n  - com.second\n", AppLists.Kind.PACKAGE);
        assertEquals(4, t.size());
        assertEquals("TheTruthSpy", t.app("com.apspy.app", false, List.of()));
        assertEquals("TheTruthSpy", t.app("com.fone", false, List.of()));
        assertEquals("Second", t.app("com.second", false, List.of()));
        assertEquals("TheTruthSpy", t.app("com.renamed", false, List.of("00", CERTIFICATE)));
        assertNull(t.app("com.other", false, List.of("00")));
    }

    @Test public void copiedNamesDoNotAccuseTheRom() {
        AppLists.Table t = new AppLists.Table();
        t.read("- indicator: com.android.sso\n  family: X\n", AppLists.Kind.PACKAGE);
        assertNull(t.app("com.android.sso", true, List.of()));
        assertEquals("X", t.app("com.android.sso", false, List.of()));
    }

    @Test public void readsIndicators() {
        AppLists.Table t = new AppLists.Table();
        t.read("version: \"2026\"\nsources:\n  - threat_research\nentries:\n  # comment\n  - indicator: \"" + APK
                + "\"\n    family: \"ClayRat\"\n    reference: feed:x#ClayRat\n", AppLists.Kind.APK);
        t.read("entries:\n- indicator: " + APK.replace('b', 'c') + "\n  category: X\n  family: Nov\n", AppLists.Kind.CERTIFICATE);
        assertEquals(2, t.size());
        assertEquals("ClayRat", t.file(APK));
        assertEquals("Nov", t.app("a.b", true, List.of(APK.replace('b', 'c'))));
    }

    @Test public void ignoresOtherPages() {
        AppLists.Table t = new AppLists.Table();
        t.read("<html><head><title>404: Not Found</title></head>\n<body>- a.b</body></html>", AppLists.Kind.PACKAGE);
        assertEquals(0, t.size());
    }

    @Test public void certificateWithColons() {
        String colons = CERTIFICATE.toUpperCase().replaceAll("..(?!$)", "$0:");
        AppLists.Table t = new AppLists.Table();
        t.read("- name: A\n  certificates:\n  - " + colons + "\n  - \"" + "11:".repeat(19) + "11\"\n  - " + "2".repeat(40) + "\n  websites:\n  - " + "33:".repeat(19) + "33\n", AppLists.Kind.PACKAGE);
        for (String c : List.of(CERTIFICATE, "1".repeat(40), "2".repeat(40))) assertEquals("A", t.app("com.x", false, List.of(c)));
        assertEquals(3, t.size());
    }
}
