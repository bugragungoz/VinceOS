package vince.hub;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/** Call filter decisions. No Android dependency. */
final class CallRules {
    enum Action { ALLOW, SILENCE, REJECT }

    enum Rule {
        BLOCKLIST(R.string.rule_blocklist, R.string.rule_blocklist_info, true),
        HIDDEN(R.string.rule_hidden, R.string.rule_hidden_info, false),
        BUSINESS(R.string.rule_business, R.string.rule_business_info, false),
        FOREIGN(R.string.rule_foreign, R.string.rule_foreign_info, false),
        UNKNOWN(R.string.rule_unknown, R.string.rule_unknown_info, false),
        SPOOFED(R.string.rule_spoofed, R.string.rule_spoofed_info, false);

        final int label, description;
        final boolean defaultOn;
        Rule(int label, int description, boolean defaultOn) { this.label = label; this.description = description; this.defaultOn = defaultOn; }
    }

    /** Rule reasons share the name of their rule. The name is stored in the call log. */
    enum Reason {
        EMERGENCY(R.string.reason_emergency), ALLOWED(R.string.reason_allowed), CONTACT(R.string.reason_contact),
        REPEAT(R.string.reason_repeat), NO_MATCH(R.string.reason_no_match),
        BLOCKLIST(Rule.BLOCKLIST.label), HIDDEN(Rule.HIDDEN.label), BUSINESS(Rule.BUSINESS.label),
        FOREIGN(Rule.FOREIGN.label), UNKNOWN(Rule.UNKNOWN.label), SPOOFED(Rule.SPOOFED.label);

        final int label;
        Reason(int label) { this.label = label; }
    }

    record Verdict(Action action, Reason reason) { }

    /** number: output of normalize(), empty if missing. lastCall: previous call from this number, else 0. */
    record Incoming(String number, boolean hidden, boolean inContacts, boolean emergency, boolean spoofed, long now, long lastCall) { }

    static final long REPEAT_WINDOW = 3 * 60_000L;
    static final long EMERGENCY_WINDOW = 48 * 3_600_000L;
    private static final String TR = "90";
    private static final String[] BUSINESS = {"+90850", "+90444"};
    private static final Set<String> EMERGENCY = Set.of("112", "110", "122", "155", "156", "158", "177", "911");

    private CallRules() { }

    /** country: calling code of the SIM ("90"). If null, the foreign rule is skipped. */
    static Verdict decide(Incoming a, Map<Rule, Action> rules, Collection<String> blocked, Collection<String> allowed, String country) {
        if (a.emergency || isEmergency(a.number)) return allow(Reason.EMERGENCY);
        if (!a.number.isEmpty() && allowed.contains(a.number)) return allow(Reason.ALLOWED);
        if (a.inContacts) return allow(Reason.CONTACT);
        long elapsed = a.now - a.lastCall;
        // A number blocked by hand does not get through by calling again.
        boolean onBlocklist = rules.getOrDefault(Rule.BLOCKLIST, Action.ALLOW) != Action.ALLOW && !a.hidden && hits(Rule.BLOCKLIST, a, blocked, country);
        if (!onBlocklist && !a.number.isEmpty() && a.lastCall > 0 && elapsed >= 0 && elapsed <= REPEAT_WINDOW) return allow(Reason.REPEAT);
        // The strictest action wins if several rules match.
        Verdict k = allow(Reason.NO_MATCH);
        for (Rule r : Rule.values()) {
            Action e = rules.getOrDefault(r, Action.ALLOW);
            if (e.compareTo(k.action) > 0 && hits(r, a, blocked, country)) k = new Verdict(e, Reason.valueOf(r.name()));
        }
        return k;
    }

    private static Verdict allow(Reason reason) { return new Verdict(Action.ALLOW, reason); }

    private static boolean hits(Rule r, Incoming a, Collection<String> blocked, String country) {
        boolean hidden = a.hidden || a.number.isEmpty();
        if (r == Rule.HIDDEN) return hidden;
        if (r == Rule.SPOOFED) return a.spoofed;
        if (hidden) return false;
        return switch (r) {
            case BLOCKLIST -> blocked.stream().anyMatch(k -> matchesPattern(k, a.number));
            case BUSINESS -> isBusiness(a.number);
            case FOREIGN -> country != null && isForeign(a.number, country);
            default -> true; // UNKNOWN: contacts were allowed above
        };
    }

    static boolean isEmergency(String number) {
        return EMERGENCY.contains(number.startsWith("+90") ? number.substring(3) : number);
    }

    static boolean isBusiness(String number) {
        for (String t : BUSINESS) if (number.startsWith(t)) return true;
        return false;
    }

    static boolean isForeign(String number, String country) {
        return number.startsWith("+") && !number.startsWith("+" + TR) && !number.startsWith("+" + country);
    }

    /** One form for every spelling: +90532..., 0090532..., 90532..., 0532..., 532... -> +90532... */
    static String normalize(String raw, String country) {
        String s = digits(raw);
        if (s.startsWith("+")) return s.length() == 1 ? "" : dropTrunkZero(s);
        if (s.startsWith("00")) return s.length() == 2 ? "" : dropTrunkZero("+" + s.substring(2));
        String u = country == null ? TR : country;
        if (s.startsWith("0")) return s.length() == 1 ? "" : "+" + u + s.substring(1);
        if (s.length() < 7) return s; // short number such as 112
        if (u.equals(TR)) {
            if (s.length() == 12 && s.startsWith(TR) || s.length() == 9 && s.startsWith("90444")) return "+" + s;
            if (s.length() == 10 || s.length() == 7 && s.startsWith("444")) return "+90" + s;
            // Some networks deliver foreign numbers without the leading +.
            return s.length() > 10 ? "+" + s : s;
        }
        return "+" + (s.length() > 10 && s.startsWith(u) ? s : u + s);
    }

    /** Drops the extra zero of +90 (0) 532 ... */
    private static String dropTrunkZero(String s) { return s.startsWith("+900") ? "+90" + s.substring(4) : s; }

    private static String digits(String raw) {
        StringBuilder b = new StringBuilder();
        if (raw != null) for (char c : raw.toCharArray()) {
            if (c == ',' || c == ';') break; // digits dialled after connecting
            int r = Character.digit(c, 10);
            if (r >= 0) b.append(r); else if (c == '+' && b.length() == 0) b.append('+');
        }
        return b.toString();
    }

    /** Turns user input into a list entry; null if invalid or too broad. */
    static String pattern(String typed, String country) {
        String y = typed == null ? "" : typed.trim();
        if (!y.matches("[+0-9 ()./-]+\\*?")) return null;
        if (!y.endsWith("*")) {
            String number = normalize(y, country);
            return number.length() < 3 || isEmergency(number) ? null : number;
        }
        String s = digits(y), u = country == null ? TR : country;
        if (s.startsWith("00")) s = "+" + s.substring(2);
        else if (s.startsWith("0")) s = "+" + u + s.substring(1);
        else if (!s.startsWith("+")) s = "+" + (s.startsWith(u) && s.length() >= u.length() + 3 ? "" : u) + s;
        s = dropTrunkZero(s);
        // "0*", "05*" or "+9*" would block almost everyone.
        for (String home : new String[]{"+" + TR, "+" + u})
            if (home.startsWith(s) || s.startsWith(home) && s.length() < home.length() + 3) return null;
        return s + "*";
    }

    static boolean matchesPattern(String pattern, String number) {
        if (number.isEmpty()) return false;
        return pattern.endsWith("*") ? number.startsWith(pattern.substring(0, pattern.length() - 1)) : pattern.equals(number);
    }

    /** Readable form: +90532... -> 0532..., +90444xxxx -> 444xxxx */
    static String display(String number) {
        if (!number.startsWith("+90")) return number;
        String s = number.substring(3);
        return s.startsWith("444") ? s : "0" + s;
    }

    static Map<Rule, Action> defaults() {
        Map<Rule, Action> m = new EnumMap<>(Rule.class);
        for (Rule k : Rule.values()) m.put(k, k.defaultOn ? Action.SILENCE : Action.ALLOW);
        return m;
    }
}
