package vince.hub;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

/** Security page logic without Android: commands, output parsing, decisions. */
final class SecurityRules {
    /** Switches; the value is always read from the phone. */
    enum Toggle {
        USB(R.string.sec_usb, R.string.sec_usb_info),
        CAMERA(R.string.sec_camera, R.string.sec_camera_info),
        MICROPHONE(R.string.sec_mic, R.string.sec_mic_info),
        LOCK_SCREEN(R.string.sec_lockscreen, R.string.sec_lockscreen_info),
        ADB_EXPIRY(R.string.sec_adb_expiry, R.string.sec_adb_expiry_info);

        final int label, info;
        Toggle(int label, int info) { this.label = label; this.info = info; }

        String writeCommand(boolean on) {
            return switch (this) {
                case USB -> "settings --lineage put global trust_restrict_usb " + (on ? 1 : 0) + "; ";
                case CAMERA -> "cmd sensor_privacy " + (on ? "enable" : "disable") + " 0 camera; ";
                case MICROPHONE -> "cmd sensor_privacy " + (on ? "enable" : "disable") + " 0 microphone; ";
                case LOCK_SCREEN -> "settings put secure lock_screen_allow_private_notifications " + (on ? 0 : 1) + "; ";
                // 0 means that an approved computer is never forgotten; Android's default is 7 days.
                case ADB_EXPIRY -> "settings put global adb_allowed_connection_time " + (on ? 604800000 : 0) + "; ";
            };
        }
    }

    /** What an app may do that banking trojans abuse. SYSTEM_KEY: signed with the ROM's key, which is public, so it can get system rights. */
    enum Power { SYSTEM_KEY, ACCESSIBILITY, ADMIN, NOTIFICATIONS, SMS, OVERLAY, INSTALL }

    static final int CALM = 0, CHECK = 1, DANGER = 2;

    static final class Table {
        final Set<Toggle> on = EnumSet.noneOf(Toggle.class);
        final Set<String> accessibility = new HashSet<>(), notifications = new HashSet<>(),
                overlay = new HashSet<>(), install = new HashSet<>();
        boolean adb, adbWifi, playProtect = true, enforcing;
        /** Proxy for the whole phone, as host:port or the address of its script; null for none. */
        String proxy;
        /** Private DNS: "off", the server someone chose, or null for the automatic one and the one Vince can choose. */
        String dns;
    }

    static final String READ = "echo \"@selinux $(getenforce)\"; echo \"@adb $(settings get global adb_enabled)\"; "
            + "echo \"@adbwifi $(settings get global adb_wifi_enabled)\"; "
            + "echo \"@verify $(settings get global package_verifier_enable) $(settings get global package_verifier_user_consent)\"; "
            + "echo \"@usb $(settings --lineage get global trust_restrict_usb)\"; "
            + "echo \"@private $(settings get secure lock_screen_allow_private_notifications)\"; "
            + "echo \"@expiry $(settings get global adb_allowed_connection_time)\"; "
            + "echo \"@proxy $(settings get global global_proxy_pac_url) $(settings get global global_http_proxy_host):$(settings get global global_http_proxy_port) $(settings get global http_proxy)\"; "
            + "echo \"@dns $(settings get global private_dns_mode) $(settings get global private_dns_specifier)\"; "
            + "echo \"@accessibility $(settings get secure enabled_accessibility_services)\"; "
            + "echo \"@listeners $(settings get secure enabled_notification_listeners)\"; "
            + "echo @overlay; cmd appops query-op SYSTEM_ALERT_WINDOW allow; "
            + "echo @install; cmd appops query-op REQUEST_INSTALL_PACKAGES allow; "
            + "echo @sensors; dumpsys sensor_privacy; echo @end";

    private SecurityRules() {}

    /** Null if the output is incomplete, so a failed read never looks safe. */
    static Table parse(String output) {
        if (output == null) return null;
        Table t = new Table();
        String section = "", sensor = "";
        boolean owner = true;
        for (String line : output.split("\n")) {
            String s = line.trim();
            if (s.startsWith("@")) {
                int i = s.indexOf(' ');
                section = i < 0 ? s : s.substring(0, i);
                String v = i < 0 ? "" : s.substring(i + 1).trim();
                switch (section) {
                    case "@selinux": t.enforcing = v.equals("Enforcing"); break;
                    case "@adb": t.adb = v.equals("1"); break;
                    case "@adbwifi": t.adbWifi = v.equals("1"); break;
                    // Consent -1 means that the user refused; an unset switch is on.
                    case "@verify": t.playProtect = !v.startsWith("0") && !v.endsWith("-1"); break;
                    case "@usb": if (v.equals("1") || v.equals("2")) t.on.add(Toggle.USB); break;
                    case "@private": if (v.equals("0")) t.on.add(Toggle.LOCK_SCREEN); break;
                    case "@expiry": if (!v.equals("0")) t.on.add(Toggle.ADB_EXPIRY); break;
                    case "@proxy": t.proxy = proxy(v); break;
                    case "@dns": t.dns = dns(v); break;
                    case "@accessibility": components(v, t.accessibility); break;
                    case "@listeners": components(v, t.notifications); break;
                    default:
                }
                continue;
            }
            switch (section) {
                case "@overlay": if (BatteryRules.valid(s)) t.overlay.add(s); break;
                case "@install": if (BatteryRules.valid(s)) t.install.add(s); break;
                case "@sensors":
                    // A private space has switches of its own.
                    if (s.startsWith("user_id=")) owner = s.equals("user_id=0");
                    else if (s.startsWith("sensor=")) sensor = s.substring(7);
                    else if (owner && s.equals("state_type=1")) {
                        if (sensor.equals("1")) t.on.add(Toggle.MICROPHONE);
                        if (sensor.equals("2")) t.on.add(Toggle.CAMERA);
                    }
                    break;
                default:
            }
        }
        return section.equals("@end") ? t : null;
    }

    /**
     * Android takes http_proxy over into the other settings. An empty host ends the proxy and its script, also when the value
     * was ":0" before.
     */
    static final String REMOVE_PROXY = "settings put global http_proxy :0; sleep 1; ";

    private static String proxy(String values) {
        for (String v : values.split("\\s+")) if (!v.isEmpty() && !v.startsWith(":") && !v.equals("null") && !v.startsWith("null:")) return plain(v);
        return null;
    }

    private static String dns(String values) {
        String[] v = values.split("\\s+");
        if (v[0].equals("off")) return "off";
        return v[0].equals("hostname") && v.length > 1 && !v[1].equals("null") && !v[1].equals(QuickSetting.DNS_SERVER) ? plain(v[1]) : null;
    }

    private static void components(String s, Set<String> k) {
        for (String c : s.split(":")) {
            String p = c.split("/")[0];
            if (BatteryRules.valid(p)) k.add(p);
        }
    }

    /**
     * Fake bank and parcel apps are installed from outside the store, read the screen through accessibility
     * and cover other apps, read SMS or stop their own removal. One power alone is common in honest apps.
     */
    static int risk(Set<Power> p, boolean fromStore) {
        if (p.contains(Power.SYSTEM_KEY)) return DANGER;
        if (p.contains(Power.ACCESSIBILITY) && p.size() > 1) return fromStore ? CHECK : DANGER;
        if (p.contains(Power.ACCESSIBILITY) || p.contains(Power.ADMIN)) return CHECK;
        return !fromStore && p.contains(Power.SMS) && p.contains(Power.OVERLAY) ? CHECK : CALM;
    }

    /** Start of the entry of one root certificate; the SHA-256 of the certificate follows. */
    static final String CERTIFICATE = "certificate|";
    /** Up to Vince 6.8.3 a scan held only the number of certificates. Now only -1 is written: they could not be read. */
    private static final String COUNT = "certificates|";
    static final String UNREADABLE = COUNT + -1;

    /** Entries of a scan that are worth a warning, compared with the last one. A certificate that is gone is good news. */
    static Set<String> added(Set<String> known, Set<String> now) {
        Set<String> k = new HashSet<>(now);
        k.removeAll(known);
        k.remove(UNREADABLE);
        int old = count(known);
        // Only the number is known: as many as before, or fewer, are taken for the same ones.
        if (old < 0 || old > 0 && now.stream().filter(x -> x.startsWith(CERTIFICATE)).count() <= old) k.removeIf(x -> x.startsWith(CERTIFICATE));
        return k;
    }

    /** What to keep of a scan for the next one. Certificates that could not be read stay as they were known. */
    static Set<String> remember(Set<String> known, Set<String> now) {
        Set<String> k = new HashSet<>(now);
        if (known == null || !k.remove(UNREADABLE)) return k;
        for (String x : known) if (x.startsWith(CERTIFICATE) || x.startsWith(COUNT)) k.add(x);
        return k;
    }

    private static int count(Set<String> scan) {
        for (String s : scan) if (s.startsWith(COUNT)) return Integer.parseInt(s.substring(COUNT.length()));
        return 0;
    }

    /** A name that whoever made the certificate chose, for a warning: one short line that cannot turn the text around it. */
    static String plain(String name) {
        String s = name.replaceAll("[\\p{C}\\p{Z}\\s]+", " ").trim();
        return s.codePointCount(0, s.length()) <= 60 ? s : s.substring(0, s.offsetByCodePoints(0, 60)) + "\u2026";
    }

    /** The first five names; the page of Android shows them all. */
    static String names(Collection<String> names) {
        return String.join(", ", names.stream().sorted().limit(5).toList()) + (names.size() > 5 ? "\u2026" : "");
    }

    /** Days since the patch level; -1 if unreadable. */
    static long patchAge(String patch, LocalDate today) {
        try { return Math.max(0, ChronoUnit.DAYS.between(LocalDate.parse(patch), today)); }
        catch (DateTimeParseException | NullPointerException e) { return -1; }
    }

    /** Chromium 160 came out on this day; since 153 there is a new one every two weeks. */
    private static final LocalDate CHROMIUM_160 = LocalDate.of(2027, 1, 5);

    /** Weeks of security fixes the WebView lacks, 0 for none, -1 if its version cannot be read. A break in the releases makes it a little too high. */
    static long webViewAge(String version, LocalDate today) {
        int dot = version == null ? -1 : version.indexOf('.');
        try {
            long newest = 160 + Math.floorDiv(ChronoUnit.DAYS.between(CHROMIUM_160, today), 14);
            return dot < 1 ? -1 : Math.max(0, 2 * (newest - Integer.parseInt(version.substring(0, dot))));
        } catch (NumberFormatException e) { return -1; }
    }

    static final String READ_RADIOS = "echo @wifi; cmd wifi status; echo @bt; dumpsys bluetooth_manager | grep -E '^ *(enabled|ConnectionState):'; echo @end";

    /** {Wi-Fi idle, Bluetooth idle}: switched on but not connected. Null if unreadable. */
    static boolean[] idleRadios(String output) {
        if (output == null) return null;
        int b = output.indexOf("@bt"), e = output.indexOf("@end");
        if (b < 0 || e < b) return null;
        String wifi = output.substring(0, b), bt = output.substring(b, e);
        return new boolean[]{wifi.contains("Wifi is enabled") && wifi.contains("Wifi is not connected") && !wifi.contains("Wifi is connected"),
                bt.contains("enabled: true") && bt.contains("ConnectionState: STATE_DISCONNECTED")};
    }
}
