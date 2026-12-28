package vince.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static vince.hub.CallRules.Action.ALLOW;
import static vince.hub.CallRules.Action.REJECT;
import static vince.hub.CallRules.Action.SILENCE;

import org.junit.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import vince.hub.CallRules.Action;
import vince.hub.CallRules.Incoming;
import vince.hub.CallRules.Rule;

public class CallRulesTest {
    private static final long T = 1_800_000_000_000L;
    private static final String NUMBER = "+905321234567";
    private static final List<String> NOBODY = List.of();

    private static Action decide(String raw, Map<Rule, Action> rules, List<String> blocked, List<String> allowed) {
        String n = CallRules.normalize(raw, "90");
        return CallRules.decide(new Incoming(n, n.isEmpty(), false, false, false, T, 0), rules, blocked, allowed, "90").action();
    }

    private static Action decide(Incoming a, Map<Rule, Action> rules) {
        return CallRules.decide(a, rules, List.of(NUMBER), NOBODY, "90").action();
    }

    private static Incoming call(String number, long lastCall) { return new Incoming(number, false, false, false, false, T, lastCall); }

    private static final Incoming HIDDEN = new Incoming("", true, false, false, false, T, 0);

    private static Map<Rule, Action> rejectAll() {
        Map<Rule, Action> m = new EnumMap<>(Rule.class);
        for (Rule r : Rule.values()) m.put(r, REJECT);
        return m;
    }

    @Test public void normalizesSpellings() {
        for (String s : new String[]{"+905321234567", "00905321234567", "905321234567", "05321234567", "5321234567",
                "+90 (0) 532 123 45 67", "0532-123-45-67", "05321234567,,12"})
            assertEquals(s, NUMBER, CallRules.normalize(s, "90"));
        for (String s : new String[]{"4441234", "04441234", "+904441234", "904441234", "00904441234"})
            assertEquals(s, "+904441234", CallRules.normalize(s, "90"));
        assertEquals("112", CallRules.normalize("112", "90"));
        assertEquals("+491701234567", CallRules.normalize("00491701234567", "90"));
        assertEquals("+491701234567", CallRules.normalize("491701234567", "90"));
        assertEquals("+491701234567", CallRules.normalize("01701234567", "49"));
        for (String s : new String[]{null, "", "+", "0", "00", "abc"}) assertEquals(s, "", CallRules.normalize(s, "90"));
    }

    @Test public void patterns() {
        for (String s : new String[]{"0850*", "850*", "+90850*", "90850*", "0090850*", " 0850 * "})
            assertEquals(s, "+90850*", CallRules.pattern(s, "90"));
        assertEquals("+90444*", CallRules.pattern("444*", "90"));
        assertEquals("+49*", CallRules.pattern("+49*", "90"));
        assertEquals(NUMBER, CallRules.pattern("0532 123 45 67", "90"));
        for (String s : new String[]{null, "", "*", "0*", "05*", "+*", "+9*", "+90*", "9*", "08*50", "abc", "112", "0850*|x"})
            assertNull(s, CallRules.pattern(s, "90"));
    }

    @Test public void blocklist() {
        Map<Rule, Action> on = Map.of(Rule.BLOCKLIST, REJECT);
        assertEquals(REJECT, decide("05321234567", on, List.of(NUMBER), NOBODY));
        assertEquals(ALLOW, decide("05321234568", on, List.of(NUMBER), NOBODY));
        assertEquals(REJECT, decide("+908501112233", on, List.of("+90850*"), NOBODY));
        assertEquals(ALLOW, decide("02121112233", on, List.of("+90850*"), NOBODY));
        assertEquals("allowed number beats prefix", ALLOW, decide("08501112233", on, List.of("+90850*"), List.of("+908501112233")));
        assertEquals("rule off", ALLOW, decide("05321234567", Map.of(), List.of(NUMBER), NOBODY));
    }

    @Test public void businessLines() {
        Map<Rule, Action> on = Map.of(Rule.BUSINESS, SILENCE);
        assertEquals(SILENCE, decide("08501112233", on, NOBODY, NOBODY));
        assertEquals(SILENCE, decide("4441234", on, NOBODY, NOBODY));
        assertEquals("0212 444", ALLOW, decide("02124441234", on, NOBODY, NOBODY));
    }

    @Test public void foreignNumbers() {
        Map<Rule, Action> on = Map.of(Rule.FOREIGN, SILENCE);
        assertEquals(SILENCE, decide("+491701234567", on, NOBODY, NOBODY));
        assertEquals(ALLOW, decide("05321234567", on, NOBODY, NOBODY));
        assertEquals("short number", ALLOW, decide("5555", on, NOBODY, NOBODY));
        assertFalse(CallRules.isForeign("+491701234567", "49"));
        assertFalse(CallRules.isForeign(NUMBER, "49"));
        assertEquals("country unknown", ALLOW, CallRules.decide(call("+491701234567", 0), on, NOBODY, NOBODY, null).action());
    }

    @Test public void neverBlocked() {
        Map<Rule, Action> all = rejectAll();
        assertEquals(REJECT, decide(call(NUMBER, 0), all));
        assertEquals("contact", ALLOW, decide(new Incoming(NUMBER, false, true, false, true, T, 0), all));
        assertEquals("emergency window", ALLOW, decide(new Incoming(NUMBER, false, false, true, false, T, 0), all));
        assertEquals("emergency window, hidden", ALLOW, decide(new Incoming("", true, false, true, false, T, 0), all));
        assertEquals(ALLOW, decide(call("112", 0), all));
        assertEquals(ALLOW, decide(call("+90112", 0), all));
    }

    @Test public void repeatedCall() {
        Map<Rule, Action> rules = rejectAll();
        assertEquals("on the blocklist", REJECT, decide(call(NUMBER, T - 60_000), rules));
        rules.put(Rule.BLOCKLIST, ALLOW);
        assertEquals(ALLOW, decide(call(NUMBER, T - 60_000), rules));
        assertEquals(ALLOW, decide(call(NUMBER, T - 180_000), rules));
        assertEquals(REJECT, decide(call(NUMBER, T - 180_001), rules));
        assertEquals("clock set back", REJECT, decide(call(NUMBER, T + 5_000), rules));
    }

    @Test public void otherRules() {
        Map<Rule, Action> unknown = Map.of(Rule.UNKNOWN, SILENCE);
        assertEquals(SILENCE, decide(HIDDEN, Map.of(Rule.HIDDEN, SILENCE)));
        assertEquals(ALLOW, decide(HIDDEN, unknown));
        assertEquals(SILENCE, decide(call(NUMBER, 0), unknown));
        assertEquals(SILENCE, decide(new Incoming(NUMBER, false, false, false, true, T, 0), Map.of(Rule.SPOOFED, SILENCE)));
        assertEquals("strictest wins", REJECT, decide(call(NUMBER, 0), Map.of(Rule.BLOCKLIST, SILENCE, Rule.UNKNOWN, REJECT)));
    }

    @Test public void defaults() {
        assertEquals(ALLOW, decide("+491701234567", CallRules.defaults(), NOBODY, NOBODY));
        assertEquals(ALLOW, decide("08501112233", CallRules.defaults(), NOBODY, NOBODY));
        assertEquals(SILENCE, decide(NUMBER, CallRules.defaults(), List.of(NUMBER), NOBODY));
    }

    @Test public void everyRuleHasAReason() {
        for (Rule r : Rule.values()) assertEquals(r.label, CallRules.Reason.valueOf(r.name()).label);
    }
}
