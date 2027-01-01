package vince.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public class ReportTest {
    private static final String LINE = "========================================\n";
    private static final String DUMP = "Drop box contents: 2 entries\nSearching for: data_app_crash\n\n" + LINE
            + "2026-12-01 10:00:00 data_app_crash (text, 10 bytes)\nProcess: old.app\n\n" + LINE
            + "2026-12-30 10:00:00 data_app_crash (text, 2200 bytes)\nProcess: com.example.app\nPID: 12\n\n"
            + "java.lang.RuntimeException: outer\n\tat a.B.c(B.java:4496)\nCaused by: java.lang.IllegalStateException: no view 0x7f0902ed\n\n"
            + "Drop box contents: 2 entries\nSearching for: SYSTEM_TOMBSTONE\n\n" + LINE
            + "2026-12-31 22:40:23 SYSTEM_TOMBSTONE (compressed text, 5199 bytes)\nCmdline: ss -lntup\npid: 6034, tid: 6034, name: ss  >>> ss <<<\n"
            + "signal 11 (SIGSEGV), code 1 (SEGV_MAPERR)\n    x0  00000061b2080995\n      #00 pc 0000000000069c50  /apex/libc.so (strlen+16)\n"
            + "memory near x1:\n    0000007fcebd01f0 7465726365730000  ..secret\n\n@end\n";

    @Test public void readsTheNewestFirst() {
        List<Report.Crash> l = Report.parse(DUMP, "2026-12-17 00:00:00");
        assertEquals(2, l.size());
        assertEquals("ss", l.get(0).process());
        assertEquals("signal 11 (SIGSEGV), code 1 (SEGV_MAPERR)", l.get(0).cause());
        assertTrue(l.get(0).text().contains("#00 pc 0000000000069c50"));
        assertFalse(l.get(0).text().contains("secret"));
        assertEquals("com.example.app", l.get(1).process());
        assertEquals("java.lang.IllegalStateException: no view 0x7f0902ed", l.get(1).cause());
        assertFalse(l.get(1).text().contains("Searching for"));
        assertNull(Report.parse(DUMP.replace("@end", ""), ""));
        assertNull(Report.parse(null, ""));
    }

    /** Android ends an app that keeps or shares too much text at once. */
    @Test public void reportStaysShort() {
        List<Report.Crash> l = java.util.Collections.nCopies(30, new Report.Crash("2026-12-31 22:40:23", "data_app_crash", "a.b", "", "x".repeat(25_000)));
        String s = Report.text("head\n", l);
        assertTrue(s.startsWith("head\n\n===== 2026-12-31 22:40:23 data_app_crash =====\n"));
        assertTrue(s.length() < 120_000 && s.endsWith("…\n"));
    }

    private static void clean(String expected, String s) { assertEquals(expected, Report.clean(s)); }

    @Test public void takesPersonalDataOut() {
        clean("dat=tel:… flg=1", "dat=tel:+905551112233 flg=1");
        clean("open failed: /data/user/0/com.example.app/…", "open failed: /data/user/0/com.example.app/files/CV of Some One.pdf: ENOENT");
        clean("/storage/…", "/mnt/user/0/emulated/0/Download/letter to some one.pdf");
        clean("mail <e-mail>.", "mail some.one@example.com.tr.");
        clean("open content://com.android.contacts/… failed", "open content://com.android.contacts/data/phones/filter/0555 failed");
        clean("GET https://…", "GET https://bank.example/a?token=1");
        clean("/storage/…", "/storage/emulated/0/My Tax 2026.pdf: open failed");
        clean("from <ip> and <ip>", "from 192.168.1.20 and fe80:0:0:0:1a2b:3cff:fe4d:5e6f");
        clean("ap <mac>", "ap a4:50:46:01:02:03");
        clean("number <number>, <number>", "number 05551112233, +90 555 111 22 33");
        clean("call <number>, <number>, <number>", "call 0532 123 45 67, 0 (532) 123-45-67, 532 123 4567");
        clean("card <number>", "card 4543 1234 5678 9012");
        clean("from <ip>, <ip>", "from fe80::a1b2, 2001:db8::1");
        clean("Authorization: …", "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.e30.abc_-");
        clean("sent Bearer …", "sent Bearer eyJhbGciOiJIUzI1NiJ9.e30.abc_-");
        clean("SSID: …", "SSID: MyHome");
        clean("For input string: \"…\"", "For input string: \"şifrem 123\"");
    }

    @Test public void keepsWhatExplainsTheCrash() {
        for (String s : new String[]{"2026-12-31 17:41:29.233", "at a.B.c(B.java:4496)", "WebView 159.0.8154.80", "\"com.example.app\"",
                "#00 pc 0000000000069050  /apex/libc.so", "Theme.AppCompat theme (or descendant)", "4.19.325-cip135-st19",
                "android::base::LogMessage", "Attempt to invoke virtual method 'void a.B.c(int)' on a null object",
                "Timestamp: 2026-12-31 22:40:23.553630630+0300", "code -6 (SI_TKILL), pid: 6034, tid: 6034"}) clean(s, s);
    }

    @Test public void secretsWithSpaces() {
        assertEquals("ssid=…, rssi=-50", Report.clean("ssid=\"My Home WiFi\", rssi=-50"));
        assertEquals("SSID: …, rssi: -50", Report.clean("SSID: My Home WiFi, rssi: -50"));
        assertEquals("password=… next", Report.clean("password=\"iki kelime\" next"));
        assertEquals("password=… next", Report.clean("password='iki kelime' next"));
        assertEquals("{\"token\":…}", Report.clean("{\"token\":\"a b\"}"));
        assertEquals("secret=…", Report.clean("secret=\"cut off here"));
        assertEquals("cookie: …", Report.clean("cookie: a=1; session=xyz"));
        assertEquals("Authorization: …", Report.clean("Authorization: Digest username=\"me\", x=1"));
        assertEquals("token=… next", Report.clean("token=abc next"));
    }

    @Test public void endMarkIsNotPartOfTheReport() {
        for (Report.Crash c : Report.parse(DUMP, "")) assertFalse(c.text(), c.text().contains("@end"));
        List<Report.Crash> l = Report.parse("=====\n2026-12-31 10:00:00 system_app_crash (text, 9 bytes)\nProcess: a.b\nlast line\n\n@end\n", "");
        assertEquals("Process: a.b\nlast line", l.get(0).text());
    }
}
