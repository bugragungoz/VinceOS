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
    private static final String SITE = "https://www.example.com/%s";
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
        assertEquals("491234567890", ComplaintLookup.slug("+491234567890"));
    }

    @Test public void addresses() {
        assertEquals(SITE, ComplaintLookup.site(" www.example.com "));
        assertEquals(SITE, ComplaintLookup.site("https://www.example.com/"));
        assertEquals("https://example.com/n?q=%s", ComplaintLookup.site("https://example.com/n?q="));
        assertEquals("https://example.com/%s/all", ComplaintLookup.site("https://example.com/%s/all"));
        assertEquals("www.example.com", ComplaintLookup.host(SITE));
        for (String bad : new String[]{"", "x", "http://example.com/", "https://a@example.com/", "https://%s.example.com/", "https://example.com/%s/%s", "file:///x", "a b.com"})
            assertNull(bad, ComplaintLookup.site(bad));
    }

    @Test public void webSearch() {
        assertEquals("https://duckduckgo.com/?q=%2208500000002%22", ComplaintLookup.webSearch("+908500000002"));
        assertEquals("https://duckduckgo.com/?q=%22%2B491234567890%22", ComplaintLookup.webSearch("+491234567890"));
    }

    @Test public void numberPage() {
        ComplaintLookup.Result r = ComplaintLookup.interpret(SITE, NUMBER, 200, null, html);
        assertEquals(Status.COMPLAINTS, r.status());
        assertEquals(1204, r.count());
        assertEquals(List.of("Newest \"quoted\" title", "Middle & more", "Older"), r.titles());
        assertEquals(LocalDate.of(2026, 5, 25), r.newest());
        assertEquals("", r.brand());
    }

    @Test public void complaintsAboutACompany() {
        assertEquals("some-bank", ComplaintLookup.parse(SITE, NUMBER, html.replace("href=\"/" + NUMBER + "/", "href=\"/some-bank/")).brand());
    }

    @Test public void fallbacksWhenMarkupChanges() {
        assertEquals("Newest şikayet", ComplaintLookup.parse(SITE, NUMBER, html.replace("Complaint_Card_Title", "x")).titles().get(0));
        assertEquals(LocalDate.of(2026, 5, 28), ComplaintLookup.parse(SITE, NUMBER, html.replace("deliveryTime", "x")).newest());
    }

    /** The answer is dropped after three seconds, but the thread that reads the page would go on for hours. */
    @Test(timeout = 10_000) public void unclosedLinksDoNotKeepItBusy() {
        String page = "<link rel=\"canonical\" href=\"https://www.example.com/" + NUMBER + "\"" + "<a ".repeat(200_000);
        assertEquals(Status.OPEN_IN_BROWSER, ComplaintLookup.parse(SITE, NUMBER, page).status());
    }

    @Test public void longCompanyNameIsCut() {
        String page = html.replace("href=\"/" + NUMBER + "/", "href=\"/" + "x".repeat(100_000) + "/");
        assertEquals("x".repeat(80), ComplaintLookup.parse(SITE, NUMBER, page).brand());
    }

    @Test public void redirects() {
        assertEquals("some-bank", ComplaintLookup.interpret(SITE, "4440333", 308, "/some-bank", "").brand());
        assertEquals("some-bank", ComplaintLookup.interpret(SITE, "4440333", 301, "https://www.example.com/some-bank", "").brand());
        assertEquals(Status.NO_PAGE, ComplaintLookup.interpret(SITE, NUMBER, 308, "/search?k=" + NUMBER, "").status());
        assertEquals(Status.OPEN_IN_BROWSER, ComplaintLookup.interpret(SITE, NUMBER, 302, "https://evil.example/x", "").status());
    }

    @Test public void failuresNeverLookLikeNoComplaints() {
        for (int code : new int[]{403, 429, 500, 503})
            assertEquals("HTTP " + code, Status.OPEN_IN_BROWSER, ComplaintLookup.interpret(SITE, NUMBER, code, null, html).status());
        assertEquals("challenge page", Status.OPEN_IN_BROWSER, ComplaintLookup.parse(SITE, NUMBER, "<html>Just a moment...</html>").status());
        assertEquals("page of an unknown kind", Status.OPEN_IN_BROWSER,
                ComplaintLookup.parse(SITE, NUMBER, "<link rel=\"canonical\" href=\"https://www.example.com/08500000002\"/>").status());
        assertEquals("page of another number", Status.OPEN_IN_BROWSER, ComplaintLookup.parse(SITE, "08500000009", html).status());
    }
}
