package vince.hub;

/** System settings with a one-tap switch. The value is always read from the phone. */
enum QuickSetting {
    USB_DEBUGGING(R.string.qs_usb, R.string.qs_usb_info, "global", "adb_enabled", "1", "0"),
    WIRELESS_DEBUGGING(R.string.qs_wireless, R.string.qs_wireless_info, "global", "adb_wifi_enabled", "1", "0"),
    DEVELOPER_OPTIONS(R.string.qs_developer, R.string.qs_developer_info, "global", "development_settings_enabled", "1", "0"),
    STAY_AWAKE(R.string.qs_awake, R.string.qs_awake_info, "global", "stay_on_while_plugged_in", "7", "0"),
    FAST_ANIMATIONS(R.string.qs_animations, R.string.qs_animations_info, "global", "window_animation_scale", "0.5", "1"),
    AD_BLOCKING_DNS(R.string.qs_dns, R.string.qs_dns_info, "global", "private_dns_mode", "hostname", "opportunistic"),
    AUTO_ROTATE(R.string.qs_rotate, R.string.qs_rotate_info, "system", "accelerometer_rotation", "1", "0");

    private static final String DNS_SERVER = "dns.adguard-dns.com", PREVIOUS_DNS = "vince_previous_dns";

    final int label, info;
    private final String table, key, onValue, offValue;

    QuickSetting(int label, int info, String table, String key, String onValue, String offValue) {
        this.label = label; this.info = info; this.table = table; this.key = key;
        this.onValue = onValue; this.offValue = offValue;
    }

    /** Reads all settings in one command, one line each. */
    static String readAll() {
        StringBuilder s = new StringBuilder();
        for (QuickSetting q : values()) s.append(q.readCommand()).append("; ");
        return s.toString();
    }

    /** On/off states from the readAll() output; null if it is incomplete. */
    static boolean[] parse(String output) {
        String[] p = output == null ? new String[0] : output.trim().split("\n");
        if (p.length != values().length) return null;
        boolean[] on = new boolean[p.length];
        for (QuickSetting q : values()) on[q.ordinal()] = q.isOn(p[q.ordinal()].trim());
        return on;
    }

    String writeCommand(boolean on) {
        String v = on ? onValue : offValue;
        return switch (this) {
            case FAST_ANIMATIONS -> "for k in window_animation_scale transition_animation_scale animator_duration_scale; do settings put global $k " + v + "; done; ";
            // Remembers what the user had: a server name, "off" or "opportunistic".
            case AD_BLOCKING_DNS -> on
                    ? "m=$(settings get global private_dns_mode); h=$(settings get global private_dns_specifier); "
                    + "if [ \"$m\" = hostname ]; then m=$h; fi; "
                    + "if [ \"$m\" != " + DNS_SERVER + " ]; then settings put global " + PREVIOUS_DNS + " \"$m\"; fi; "
                    + "settings put global private_dns_specifier " + DNS_SERVER + "; settings put global private_dns_mode " + v + "; "
                    : "h=$(settings get global " + PREVIOUS_DNS + "); case \"$h\" in ''|null) h=" + v + ";; esac; "
                    + "case \"$h\" in off|opportunistic) settings put global private_dns_mode \"$h\";; "
                    + "*) settings put global private_dns_specifier \"$h\";; esac; settings delete global " + PREVIOUS_DNS + " >/dev/null; ";
            default -> "settings put " + table + " " + key + " " + v + "; ";
        };
    }

    private String readCommand() {
        return this == AD_BLOCKING_DNS ? "echo $(settings get global private_dns_mode) $(settings get global private_dns_specifier)"
                : "settings get " + table + " " + key;
    }

    private boolean isOn(String v) {
        switch (this) {
            case STAY_AWAKE: return !v.equals("0") && !v.equals("null");
            case FAST_ANIMATIONS: try { return Float.parseFloat(v) < 1; } catch (NumberFormatException e) { return false; }
            case AD_BLOCKING_DNS: return v.equals(onValue + " " + DNS_SERVER);
            default: return v.equals(onValue);
        }
    }
}
