package vince.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import vince.hub.NumberReputation.Level;
import vince.hub.NumberReputation.Result;

public class NumberReputationTest {
    private static final long NOW = 1_800_000_000_000L, DAY = 86_400_000L;
    private static final String LIST = "{\"numbers\":[{\"phone\":\"+908500000001\",\"rating\":\"G_FRAUD\",\"votes\":20},"
            + "{\"phone\":\"+908500000002\",\"rating\":\"E_ADVERTISING\",\"votes\":4},{\"phone\":\"+908500000003\",\"votes\":2},"
            + "{\"phone\":\"+908500000004\",\"rating\":\"A_LEGITIMATE\",\"votes\":50}],\"version\":42}";

    @Rule public final TemporaryFolder folder = new TemporaryFolder();
    private Path dir;
    private NumberReputation r;

    @Before public void open() throws IOException {
        dir = folder.getRoot().toPath();
        r = new NumberReputation(dir);
    }

    private static ComplaintLookup.Result found(int count, String brand, long at) {
        return new ComplaintLookup.Result(ComplaintLookup.Status.COMPLAINTS, count, List.of("t"), LocalDate.ofEpochDay(at / DAY), brand, "");
    }

    @Test public void noRequestWithoutKey() throws IOException {
        assertTrue(r.updateDue(NOW));
        assertFalse(r.update("", NOW));
    }

    @Test public void levels() throws IOException {
        r.apply(LIST, NOW);
        assertEquals(new Result(Level.SPAM, 20, "PhoneBlock", "suspected scam"), r.check("+908500000001", NOW));
        assertEquals(Level.SUSPECT, r.check("+908500000002", NOW).level());
        assertEquals("too few votes", Level.NONE, r.check("+908500000003", NOW).level());
        assertEquals("legitimate", Level.NONE, r.check("+908500000004", NOW).level());
        assertEquals("hidden number", Result.UNKNOWN, r.check("", NOW));
    }

    @Test public void dailyDelta() throws IOException {
        r.apply(LIST, NOW);
        assertFalse(r.updateDue(NOW + DAY - 1));
        r.apply("{\"numbers\":[{\"phone\":\"+908500000001\",\"votes\":0}],\"version\":43}", NOW + DAY);
        assertEquals(3, r.size());
        assertThrows(IOException.class, () -> r.apply("<html>", NOW));
        assertEquals("a bad reply keeps the list", 3, r.size());
        NumberReputation again = new NumberReputation(dir);
        assertEquals(3, again.size());
        assertFalse(again.updateDue(NOW + DAY));
    }

    @Test public void remembersLookups() throws IOException {
        r.remember("+908500000005", found(7, "", NOW - 30 * DAY));
        r.remember("+908500000006", found(1, "", NOW));
        r.remember("+908500000007", found(9, "", NOW - 800 * DAY));
        r.remember("+908500000008", found(9, "some-bank", NOW));
        // A failed request changes nothing.
        r.remember("+908500000005", ComplaintLookup.interpret("https://example.com/%s", "08500000005", 503, null, ""));
        r = new NumberReputation(dir);
        assertEquals(new Result(Level.SUSPECT, 7, "complaints", "complaints"), r.check("+908500000005", NOW));
        assertEquals("single complaint", Level.NONE, r.check("+908500000006", NOW).level());
        assertEquals("old complaints", Level.NONE, r.check("+908500000007", NOW).level());
        assertEquals("about a company", Level.NONE, r.check("+908500000008", NOW).level());
        r.remember("+908500000005", ComplaintLookup.interpret("https://example.com/%s", "08500000005", 308, "/search?k=08500000005", ""));
        assertEquals("page is gone", Level.NONE, r.check("+908500000005", NOW).level());
    }

    /** The lookup screen and check() must agree. */
    @Test public void suspiciousMatchesCheck() throws IOException {
        for (ComplaintLookup.Result c : List.of(found(7, "", NOW - 30 * DAY), found(1, "", NOW), found(9, "", NOW - 800 * DAY), found(9, "some-bank", NOW))) {
            r.remember("+908500000005", c);
            assertEquals(r.check("+908500000005", NOW).level() == Level.SUSPECT, NumberReputation.suspicious(c, NOW));
        }
    }

    @Test public void clearForgetsTheListOnly() throws IOException {
        r.apply(LIST, NOW);
        r.remember("+908500000005", found(7, "", NOW));
        r.clear();
        assertEquals(0, r.size());
        assertTrue(r.updateDue(NOW));
        r = new NumberReputation(dir);
        assertEquals(0, r.size());
        assertEquals(Level.SUSPECT, r.check("+908500000005", NOW).level());
    }

    @Test public void damagedFile() throws IOException {
        Files.write(dir.resolve("phoneblock.tsv"), "#\t1\nbroken\n+908500000001\t20\tG_FRAUD\t1\n".getBytes(StandardCharsets.UTF_8));
        assertEquals(1, new NumberReputation(dir).size());
    }
}
