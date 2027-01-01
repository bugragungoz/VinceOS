package vince.hub;

import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** What the fraud guard watches. Logic without Android; SmsRules has the part for SMS. */
enum Guard {
    SMS("sms_allowed", null, null, null, null, null),
    NOTIFICATIONS("notifications_allowed", "enabled_notification_listeners",
            "android.service.notification.NotificationListenerService", "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE", null, null),
    SCREEN("screen_allowed", "enabled_accessibility_services",
            "android.accessibilityservice.AccessibilityService", "android.permission.BIND_ACCESSIBILITY_SERVICE", null, null),
    /** Draws a fake sign-in form over a bank. */
    OVERLAY("overlay_allowed", null, null, "android.permission.SYSTEM_ALERT_WINDOW", "SYSTEM_ALERT_WINDOW", "deny"),
    /** Sees every key, passwords too. */
    KEYBOARD("keyboard_allowed", "enabled_input_methods", "android.view.InputMethod", "android.permission.BIND_INPUT_METHOD", null, null),
    /** Knows when a bank is opened. */
    USAGE("usage_allowed", null, null, "android.permission.PACKAGE_USAGE_STATS", "GET_USAGE_STATS", "ignore"),
    INSTALL("install_allowed", null, null, "android.permission.REQUEST_INSTALL_PACKAGES", "REQUEST_INSTALL_PACKAGES", "deny"),
    /** Device administrator: cannot be removed. */
    ADMIN("admin_allowed", null, "android.app.action.DEVICE_ADMIN_ENABLED", "android.permission.BIND_DEVICE_ADMIN", null, null),
    /** Default phone, SMS and home app: gets the calls from and to the bank. */
    ROLES("roles_allowed", null, null, null, null, null),
    /** All traffic passes through such an app. */
    VPN("vpn_allowed", null, "android.net.VpnService", "android.permission.BIND_VPN_SERVICE", "ACTIVATE_VPN", "ignore"),
    /** Shizuqu runs commands with the rights of adb. Such an app can switch on all of the above by itself. */
    SHELL("shell_allowed", null, null, "moe.shizuku.manager.permission.API_V23", null, null),
    /** Photos and documents of the user. Last, because reading it takes longest. */
    FILES("files_allowed", null, null, "android.permission.MANAGE_EXTERNAL_STORAGE", "MANAGE_EXTERNAL_STORAGE", "deny");

    /** Android's own VPN, set up by an app that needs no service for it. */
    static final String PLATFORM_VPN = "ACTIVATE_PLATFORM_VPN";

    static final String[] ROLE_NAMES = {"android.app.role.SMS", "android.app.role.DIALER", "android.app.role.HOME", "android.app.role.CALL_REDIRECTION"};


    /** Where Vince stores the allowed packages. */
    final String store;
    /** Secure setting with the enabled components, separated by colons. */
    final String setting;
    final String service, permission;
    /** App op that holds the access, and its mode when refused. */
    final String op, refused;

    Guard(String store, String setting, String service, String permission, String op, String refused) {
        this.store = store; this.setting = setting; this.service = service; this.permission = permission; this.op = op; this.refused = refused;
    }

    /** The first three existed before the others and also cover parts of the ROM. */
    boolean watchesSystem() { return ordinal() <= SCREEN.ordinal(); }

    /**
     * Ends the access of one app to Shizuqu. The server keeps its own list and would go on serving the app without the permission, so
     * it ends first: that cuts the access at once. init.vince.rc starts it again, and then it makes the list from the permissions.
     * A process with shell rights that it started for the app is named PACKAGE:NAME and outlives both. It has that name only after a
     * moment, hence the pause. pkill -f would end its own shell.
     */
    static String revokeShell(String pkg) {
        return "kill -9 $(pidof shizuku_server); pm revoke " + quote(pkg) + " " + SHELL.permission + "; am force-stop " + quote(pkg) + "; sleep 1; "
                + "for f in /proc/[0-9]*/cmdline; do x=; read -r -d '' x <$f; case $x in " + quote(pkg + ":") + "*) f=${f#/proc/}; kill -9 ${f%/cmdline};; esac; done 2>/dev/null; ";
    }

    /** Flags of a permission that nobody but the system (1 << 4) or a device policy (1 << 2) can take back, see PackageManager. */
    static boolean fixed(int flags) { return (flags & (1 << 4 | 1 << 2)) != 0; }

    /** Asked right before an access is taken back: the user may have allowed the app while the list was read. */
    static boolean refuses(Map<Guard, Set<String>> allowed, Guard g, String pkg) {
        Set<String> keep = allowed == null ? null : allowed.get(g);
        return keep != null && !keep.contains(pkg);
    }

    /** The command did not start. That is not the same as an empty list. */
    static boolean unread(String output) { return output == null || output.startsWith("ERROR: "); }

    static Guard ofOp(String op) {
        for (Guard g : values()) if (op.equals(g.op)) return g;
        if (op.equals(PLATFORM_VPN)) return VPN;
        return null;
    }

    String set(String pkg, boolean on) {
        String s = quote(pkg) + " " + op + " " + (on ? "allow" : refused) + "; ";
        // The permission manager writes both places.
        return (this == FILES ? "cmd appops set --uid " + s : "") + "cmd appops set " + s
            + (this == VPN ? "cmd appops set " + quote(pkg) + " " + PLATFORM_VPN + " " + (on ? "allow" : refused) + "; " : "")
            // A running VPN stays up without its permission.
            + (this == VPN && !on ? "am force-stop " + quote(pkg) + "; " : "");
    }

    /** asking: the installed apps that have the permission in their manifest; others cannot have the access. */
    String readHolders(Collection<String> asking) {
        // Android keeps this one per uid, and query-op does not show those.
        if (this == FILES) return "for p in " + asking.stream().filter(BatteryRules::valid).collect(Collectors.joining(" "))
                + "; do case \"$(cmd appops get $p " + op + ")\" in *\"" + op + ": allow\"*) echo $p;; esac; done";
        return "cmd appops query-op " + op + " allow" + (this == VPN ? "; cmd appops query-op " + PLATFORM_VPN + " allow" : "");
    }

    static Set<String> holders(String output) {
        Set<String> k = new java.util.LinkedHashSet<>();
        for (String s : output.split("\n")) if (BatteryRules.valid(s.trim())) k.add(s.trim());
        return k;
    }

    String off(String value, Set<String> keep) { return off(value, keep, Set.of()); }

    /** Switches off every component whose package is not in keep. installed: such components; a colon in a name makes the value ambiguous. */
    String off(String value, Set<String> keep, Collection<String> installed) {
        StringBuilder s = new StringBuilder();
        Set<String> refused = components(value, keep, false);
        if (this == NOTIFICATIONS) for (String c : installed)
            if (!keep.contains(pkg(c)) && (":" + line(value) + ":").contains(":" + c + ":")) refused.add(c);
        if (this == NOTIFICATIONS) for (String c : refused) s.append("cmd notification disallow_listener ").append(quote(c)).append("; ");
        if (this == KEYBOARD) for (String c : refused) s.append("ime disable ")
                // A keyboard is followed by its chosen languages: a.b/.Keyboard;123;456
                .append(quote(c.replaceAll("(;-?[0-9]+)+$", ""))).append("; ");
        if (this == SCREEN) {
            Set<String> k = components(value, keep, true);
            if (k.isEmpty()) s.append("settings delete secure ").append(setting).append("; settings put secure accessibility_enabled 0; ");
            else s.append("settings put secure ").append(setting).append(' ').append(quote(String.join(":", k))).append("; ");
        }
        return s.toString();
    }

    /** The class name comes from the app, so it must never reach the shell as a command. */
    static String quote(String s) { return "'" + s.replace("'", "'\\''") + "'"; }

    /** Enabled components of the packages for which allowed is or is not true, in their order. */
    static Set<String> components(String value, Set<String> packages, boolean contained) {
        Set<String> k = new java.util.LinkedHashSet<>();
        if (value == null) return k;
        for (String c : line(value).split(":")) if (c.indexOf('/') > 0 && packages.contains(pkg(c)) == contained) k.add(c);
        return k;
    }

    /** Output of "settings get" without its line end. Not trimmed: a class name may end in a space. */
    private static String line(String s) { return s.endsWith("\n") ? s.substring(0, s.length() - 1) : s; }

    static Set<String> packages(String value) {
        Set<String> k = new HashSet<>();
        for (String c : components(value, Set.of(), false)) k.add(pkg(c));
        return k;
    }

    static String pkg(String component) { return component.substring(0, component.indexOf('/')); }
}
