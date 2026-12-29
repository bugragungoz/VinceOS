package vince.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class OtpParserTest {
    @Test public void emptyText() {
        assertNull(OtpParser.parse(null));
        assertNull(OtpParser.parse(""));
    }

    @Test(timeout = 1500) public void hostileTextIsFast() {
        OtpParser.parse("kod ".repeat(200) + "1-".repeat(300));
        for (String s : new String[]{"1 ", "*.", "1."}) OtpParser.parse(s.repeat(700));
        OtpParser.parse("a".repeat(1500));
        OtpParser.parse("kod " + "x".repeat(1500));
    }

    /** The app's own sample messages (otp_sample, otp_sample_payment). */
    @Test public void sampleMessages() {
        for (String s : new String[]{"Your verification code: 123456", "Doğrulama kodunuz: 123456"}) {
            assertEquals("123456", OtpParser.parse(s).code);
            assertEquals(OtpParser.Purpose.OTHER, OtpParser.parse(s).purpose);
        }
        for (String s : new String[]{"Your confirmation code for the 1,250.00 TL payment: 123456", "1.250,00 TL ödeme için onay kodunuz: 123456"}) {
            assertEquals("123456", OtpParser.parse(s).code);
            assertEquals(OtpParser.Purpose.MONEY, OtpParser.parse(s).purpose);
        }
    }

    @Test public void transactionCodesNeedATap() {
        for (String m : new String[] {"İşlem şifreniz: 482913", "İşlem onay kodunuz 482913", "İşleminizi onaylamak için kodunuz: 482913"})
            assertEquals(m, OtpParser.Purpose.MONEY, OtpParser.parse(m).purpose);
        assertEquals(OtpParser.Purpose.OTHER, OtpParser.parse("Doğrulama kodunuz: 482913").purpose);
    }
}
