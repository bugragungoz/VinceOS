package vince.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import vince.hub.ComplaintLookup.Status;

public class ComplaintLookupTest {
    private static final String NUMBER = "08500000002";
    private final String html = read();

    private static String read() {
        try (InputStream i = ComplaintLookupTest.class.getResourceAsStream("/number_page.html")) {
            return new String(i.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) { throw new AssertionError(e); }
    }

    @Test public void slugs() {
        assertEquals("08502220444", ComplaintLookup.slug("+908502220444"));
        assertEquals("4440333", ComplaintLookup.slug("+904440333"));
        for (String bad : new String[]{"", "112", "+491234567890", "+9085", "+908502220444/../x"}) assertNull(bad, ComplaintLookup.slug(bad));
    }

    @Test public void foreignNumberIsNotSent() { assertEquals(Status.OPEN_IN_BROWSER, ComplaintLookup.lookup("+491234567890").status()); }

    @Test public void numberPage() {
        ComplaintLookup.Result r = ComplaintLookup.interpret(NUMBER, 200, null, html);
        assertEquals(Status.COMPLAINTS, r.status());
        assertEquals(1204, r.count());
        assertEquals(List.of("Newest \"quoted\" title", "Middle & more", "Older"), r.titles());
        assertEquals(LocalDate.of(2026, 5, 25), r.newest());
        assertEquals("", r.brand());
    }

    @Test public void complaintsAboutACompany() {
        assertEquals("some-bank", ComplaintLookup.parse(NUMBER, html.replace("href=\"/" + NUMBER + "/", "href=\"/some-bank/")).brand());
    }

    @Test public void fallbacksWhenMarkupChanges() {
        assertEquals("Newest şikayet", ComplaintLookup.parse(NUMBER, html.replace("Complaint_Card_Title", "x")).titles().get(0));
        assertEquals(LocalDate.of(2026, 5, 28), ComplaintLookup.parse(NUMBER, html.replace("deliveryTime", "x")).newest());
    }

    @Test public void redirects() {
        assertEquals("garanti-bbva", ComplaintLookup.interpret("4440333", 308, "/garanti-bbva", "").brand());
        assertEquals(Status.NO_PAGE, ComplaintLookup.interpret(NUMBER, 308, "/sikayetler?k=" + NUMBER, "").status());
        assertEquals(Status.OPEN_IN_BROWSER, ComplaintLookup.interpret(NUMBER, 302, "https://evil.example/x", "").status());
    }

    @Test public void failuresNeverLookLikeNoComplaints() {
        for (int code : new int[]{403, 429, 500, 503})
            assertEquals("HTTP " + code, Status.OPEN_IN_BROWSER, ComplaintLookup.interpret(NUMBER, code, null, html).status());
        assertEquals("challenge page", Status.OPEN_IN_BROWSER, ComplaintLookup.parse(NUMBER, "<html>Just a moment...</html>").status());
        assertEquals("page of another number", Status.OPEN_IN_BROWSER, ComplaintLookup.parse("08500000009", html).status());
    }
}
