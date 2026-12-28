package vince.hub;

/** Validates numbers that come from other apps. */
final class PhoneNumber {
    static final int MAX_LENGTH = 32;

    private PhoneNumber() {}

    /** Normalized number, or null if the input is not a plain phone number. */
    static String parse(String raw, String country) {
        if (raw == null || raw.length() > MAX_LENGTH || !raw.matches("\\+?[0-9 ()./-]+")) return null;
        String n = CallRules.normalize(raw, country);
        return n.matches("\\+?\\d{3,15}") ? n : null;
    }
}
