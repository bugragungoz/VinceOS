package vince.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import org.junit.Test;

/** The apps are named in three places: here, in the script that downloads them, and in the manifest that lets Vince see them. */
public class BundledAppTest {
    private static String read(String file) throws Exception {
        return new String(Files.readAllBytes(Path.of(file)), StandardCharsets.UTF_8);
    }

    @Test public void sameAppsAsTheRom() throws Exception {
        String script = read("../rom/apps.sh");
        long carried = Pattern.compile("(?m)^\\w+ [0-9a-f]{64} \\S+$").matcher(script).results().count();
        assertEquals(carried, BundledApp.values().length);
        for (BundledApp a : BundledApp.values()) {
            String source = a.source.startsWith("https://github.com/") ? a.source.substring(19) + "/download/" : "https://get.videolan.org/vlc-android/";
            assertTrue(a + " does not come from " + source, Pattern.compile("(?m)^\\w+ [0-9a-f]{64} " + Pattern.quote(source)).matcher(script).find());
        }
    }

    @Test public void visibleToVince() throws Exception {
        String manifest = read("src/main/AndroidManifest.xml");
        for (BundledApp a : BundledApp.values()) assertTrue(a.pkg, manifest.contains("<package android:name=\"" + a.pkg + "\" />"));
    }
}
