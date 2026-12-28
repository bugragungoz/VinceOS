package vince.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class PhoneNumberTest {
    @Test public void accepts() {
        assertEquals("+905321234567", PhoneNumber.parse("0532 123 45 67", "90"));
        assertEquals("+905321234567", PhoneNumber.parse("+90 (532) 123-45-67", "90"));
        assertEquals("112", PhoneNumber.parse("112", "90"));
    }

    @Test public void rejects() {
        for (String s : new String[]{null, "", "+", "12", "abc", "0850*", "05321234567,,1", "0532\n1234567", "0532' OR 1=1",
                "٠٥٣٢١٢٣٤٥٦٧", "+1234567890123456", "1".repeat(33), "1".repeat(100_000)})
            assertNull(s, PhoneNumber.parse(s, "90"));
    }
}
