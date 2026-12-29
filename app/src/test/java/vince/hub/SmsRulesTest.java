package vince.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;
import java.util.Map;

public class SmsRulesTest {
    private static final String READ = "android.permission.READ_SMS", RECEIVE = "android.permission.RECEIVE_SMS";

    @Test public void onlyReadingAppsCount() {
        assertEquals(List.of(), SmsRules.requested(null));
        assertEquals(List.of(), SmsRules.requested(new String[]{"android.permission.CAMERA", SmsRules.SEND}));
        assertEquals(List.of(RECEIVE, SmsRules.SEND), SmsRules.requested(new String[]{SmsRules.SEND, RECEIVE}));
    }

    @Test public void emptyDataIsNotReading() {
        assertTrue(SmsRules.reads(List.of(READ), Map.of()));
        assertFalse(SmsRules.reads(List.of(SmsRules.SEND), Map.of()));
        Map<String, AppAccess.Op> ops = AppAccess.parse("Uid mode: READ_SMS: ignore\nRECEIVE_SMS: allow\n");
        assertFalse(SmsRules.reads(List.of(READ), ops));
        assertTrue(SmsRules.reads(List.of(READ, RECEIVE), ops));
    }

    @Test public void commands() {
        assertEquals("pm revoke a.b " + READ + "; pm set-permission-flags a.b " + READ + " user-set user-fixed; ", SmsRules.block("a.b", List.of(READ)));
        assertEquals("pm clear-permission-flags a.b " + READ + " user-fixed; pm grant a.b " + READ + "; cmd appops set --uid a.b READ_SMS allow; ",
                SmsRules.allow("a.b", List.of(READ)));
        assertThrows(IllegalArgumentException.class, () -> SmsRules.block("a.b; reboot", List.of(READ)));
        assertThrows(IllegalArgumentException.class, () -> SmsRules.allow("a.b", List.of("android.permission.CAMERA")));
    }
}
