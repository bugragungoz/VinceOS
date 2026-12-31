package vince.hub;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** The commands run in a real shell with a stand-in for Android's "settings", which keeps each value in a file. */
public class QuickSettingTest {
    private static final String ADGUARD = "dns.adguard-dns.com";
    @Rule public final TemporaryFolder folder = new TemporaryFolder();

    private String sh(String command) throws Exception {
        String settings = "settings() { f='" + folder.getRoot() + "/'$2.$3; case $1 in get) if [ -f $f ]; then cat $f; else echo null; fi;; "
                + "put) echo \"$4\" > $f;; delete) rm -f $f; echo 'Deleted 1 rows';; esac; }; ";
        return RealShell.run(settings + command);
    }

    private String dns() throws Exception { return sh("echo $(settings get global private_dns_mode) $(settings get global private_dns_specifier)").trim(); }

    @Test public void readsEverySetting() throws Exception {
        assertArrayEquals(new boolean[QuickSetting.values().length], QuickSetting.parse(sh(QuickSetting.readAll())));
        for (QuickSetting q : QuickSetting.values()) {
            assertEquals(q.name(), true, QuickSetting.parse(sh(q.writeCommand(true) + QuickSetting.readAll()))[q.ordinal()]);
            assertEquals(q.name(), false, QuickSetting.parse(sh(q.writeCommand(false) + QuickSetting.readAll()))[q.ordinal()]);
        }
    }

    /** A backup in which the ad-blocking DNS is off says nothing about the server the user has now. */
    @Test public void restoreKeepsWhatIsOffAlready() throws Exception {
        sh("settings put global private_dns_mode hostname; settings put global private_dns_specifier dns.example.org");
        for (boolean on : new boolean[]{false, true, false}) for (QuickSetting q : QuickSetting.values())
            sh(q.restoreCommand(QuickSetting.parse(sh(QuickSetting.readAll()))[q.ordinal()], on));
        assertEquals("hostname dns.example.org", dns());
    }

    @Test public void incompleteOutput() throws Exception {
        assertNull(QuickSetting.parse(null));
        assertNull(QuickSetting.parse("1\n0"));
    }

    @Test public void dnsReturnsToWhatWasThere() throws Exception {
        for (String mode : new String[]{"off", "opportunistic"}) {
            sh("settings put global private_dns_mode " + mode);
            sh(QuickSetting.AD_BLOCKING_DNS.writeCommand(true));
            assertEquals("hostname " + ADGUARD, dns());
            sh(QuickSetting.AD_BLOCKING_DNS.writeCommand(false));
            assertEquals(mode + " " + ADGUARD, dns());
        }
        sh("settings put global private_dns_mode hostname; settings put global private_dns_specifier dns.example.org");
        sh(QuickSetting.AD_BLOCKING_DNS.writeCommand(true));
        // Turned on twice must not forget the server.
        sh(QuickSetting.AD_BLOCKING_DNS.writeCommand(true));
        sh(QuickSetting.AD_BLOCKING_DNS.writeCommand(false));
        assertEquals("hostname dns.example.org", dns());
    }
}
