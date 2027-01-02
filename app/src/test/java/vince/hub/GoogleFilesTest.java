package vince.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public class GoogleFilesTest {
    private static final String STORE = "/product/priv-app/Phonesky/Phonesky.apk", HASH = "a".repeat(64);

    private static String added(Iterable<String> paths) {
        StringBuilder s = new StringBuilder();
        for (String p : paths) s.append('\t').append(HASH).append("  ").append(p).append('\n');
        return s.toString();
    }

    private static Set<String> google(String output, boolean signed, boolean noCode) {
        Map<String, FileCheck.Kind> m = FileCheck.parse(output + "@end 9 0\n", 9);
        return GoogleFiles.of(m, FileCheck.plain(output), p -> signed, p -> noCode);
    }

    /** What NikGapps Core for Android 16 wrote to the phone, from its own record. */
    private static List<String> core() throws IOException {
        try (InputStream in = GoogleFilesTest.class.getResourceAsStream("/nikgapps-core.txt")) { return new String(in.readAllBytes()).lines().toList(); }
    }

    @Test public void knowsTheWholePackage() throws IOException {
        assertTrue(core().size() > 40);
        assertEquals(new TreeSet<>(core()), google(added(core()), true, true));
    }

    @Test public void namesAloneProveNothing() throws IOException {
        assertEquals(Set.of(), google(added(core()), false, true));
        Set<String> withoutOverlay = new TreeSet<>(core());
        withoutOverlay.remove("/product/overlay/GmsCoreOverlay.apk");
        assertEquals(withoutOverlay, google(added(core()), true, false));
    }

    @Test public void foreignFilesStay() {
        for (String p : List.of("/system/bin/google", "/product/etc/init/google.rc", "/vendor/etc/permissions/com.google.x.xml", "/product/etc/permissions/other.xml",
                "/product/etc/permissions/google/x.xml", "/system/framework/com.google.android.x.jar", "/product/lib64/libother.so", "/system/addon.d/99-root.sh",
                "/product/priv-app/Phonesky/other.apk", "/product/priv-app/Phonesky/lib/arm64/libx.so", "/product/overlay/Other.apk", "/system/priv-app/Store/Store.apk"))
            assertEquals(p, Set.of(STORE), google(added(List.of(STORE, p)), true, true));
    }

    /** The command stops printing after that many lines; what comes later could be anything. */
    @Test public void nothingCountsInACutOutput() {
        Set<String> many = new TreeSet<>(Set.of(STORE));
        while (many.size() < FileCheck.MOST - 1) many.add("/product/etc/permissions/google" + many.size() + ".xml");
        assertEquals(many, google(added(many), true, true));
        many.add("/product/etc/permissions/google.xml");
        assertEquals(Set.of(), google(added(many), true, true));
    }

    @Test public void noLineIsDropped() {
        Map<String, FileCheck.Kind> m = FileCheck.parse("\t\\" + HASH + "  /system/bin/a\n\tsomething\n" + "new  /system/b\n\n@end 9 0\n", 9);
        assertEquals(Map.of("/system/bin/a", FileCheck.Kind.ADDED, "/? something", FileCheck.Kind.ADDED, "/system/b", FileCheck.Kind.MISSING), m);
    }

    @Test public void onlyNewFilesWithoutRights() {
        String xml = "/product/etc/permissions/com.google.android.gms.xml", script = "/system/addon.d/05-04-GmsCore.sh";
        assertEquals(Set.of(STORE), google(added(List.of(STORE, script)) + "\tsetuid  " + script + "\n", true, true));
        // Was in the ROM with another content.
        assertEquals(Set.of(STORE), google(added(List.of(STORE, xml)) + HASH + "  " + xml + "\n", true, true));
        assertEquals(Set.of(STORE), google(added(List.of(STORE)) + "\tlink  " + xml + " -> /data/x\n\tclosed  /system/addon.d/05-04-GmsCore.sh\n", true, true));
    }
}
