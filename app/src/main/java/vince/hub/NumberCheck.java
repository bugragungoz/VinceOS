package vince.hub;

import android.content.Context;

import java.io.IOException;
import java.util.Map;

/** What the phone already knows about a number: PhoneBlock list, earlier lookups and the user's rules. Never uses the network. */
final class NumberCheck {
    static final int NONE = 0, SUSPECT = 1, SPAM = 2;
    private static final int MAX_LABEL = 40;

    /** label: short localized text for the incoming call screen. */
    record Result(int level, String label, String source) {
        static final Result UNKNOWN = new Result(NONE, "", "");
    }

    private NumberCheck() {}

    /** number: output of PhoneNumber.parse. */
    static Result check(Context c, String number) {
        if (CallRules.isEmergency(number) || CallStore.allowed(c).contains(number)) return Result.UNKNOWN;
        NumberReputation.Result r = NumberReputation.Result.UNKNOWN;
        try { r = Reputation.get(c).check(number, System.currentTimeMillis()); } catch (IOException e) { /* rules still apply */ }
        if (r.level() != NumberReputation.Level.NONE)
            return new Result(r.level() == NumberReputation.Level.SPAM ? SPAM : SUSPECT, shorten(label(c, r)), r.source());
        CallRules.Verdict v = rules(c, number);
        return v.action() == CallRules.Action.ALLOW ? Result.UNKNOWN
                : new Result(SUSPECT, shorten(c.getString(R.string.check_rule, c.getString(v.reason().label))), "rules");
    }

    private static CallRules.Verdict rules(Context c, String number) {
        Map<CallRules.Rule, CallRules.Action> rules = CallStore.rules(c);
        // Without READ_CONTACTS every number looks unknown, so that rule cannot be judged here.
        if (!CallFilterService.canReadContacts(c)) rules.put(CallRules.Rule.UNKNOWN, CallRules.Action.ALLOW);
        long now = System.currentTimeMillis();
        // lastCall stays 0: the filter has just logged this very call.
        return CallRules.decide(new CallRules.Incoming(number, false, CallFilterService.inContacts(c, number),
                CallStore.inEmergencyWindow(c, now), false, now, 0), rules, CallStore.blocked(c), CallStore.allowed(c), CallStore.country(c));
    }

    private static String label(Context c, NumberReputation.Result r) {
        int category = switch (r.category()) {
            case "complaints" -> 0;
            case "ping call" -> R.string.category_ping;
            case "survey" -> R.string.category_survey;
            case "advertising" -> R.string.category_advertising;
            case "gambling" -> R.string.category_gambling;
            case "suspected scam" -> R.string.category_scam;
            default -> R.string.category_unwanted;
        };
        return category == 0 ? c.getResources().getQuantityString(R.plurals.check_complaints, r.reports(), r.reports())
                : c.getResources().getQuantityString(R.plurals.check_reports, r.reports(), c.getString(category), r.reports());
    }

    private static String shorten(String s) { return s.length() <= MAX_LABEL ? s : s.substring(0, MAX_LABEL - 1) + "…"; }
}
