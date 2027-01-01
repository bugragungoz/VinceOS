package vince.hub;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class CallerLookupTest {
    @Test public void brandNameFromTheAddress() {
        assertEquals("Some Bank", CallerLookup.brandName("some-bank"));
        assertEquals("7 Shop", CallerLookup.brandName("7--shop-"));
        assertEquals("İnci", CallerLookup.brandName("İnci"));
        assertEquals("", CallerLookup.brandName(""));
    }

    /** The same on a Turkish phone, where i becomes İ for whole words. */
    @Test public void brandNameDoesNotDependOnTheLanguage() {
        java.util.Locale before = java.util.Locale.getDefault();
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("tr"));
            assertEquals("Internet Shop", CallerLookup.brandName("internet-shop"));
        } finally { java.util.Locale.setDefault(before); }
    }
}
