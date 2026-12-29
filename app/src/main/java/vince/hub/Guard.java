package vince.hub;

import java.util.HashSet;
import java.util.Set;

/** What the fraud guard watches. Logic without Android; SmsRules has the part for SMS. */
enum Guard {
    SMS("sms_allowed", null, null, null),
    NOTIFICATIONS("notifications_allowed", "enabled_notification_listeners",
            "android.service.notification.NotificationListenerService", "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"),
    SCREEN("screen_allowed", "enabled_accessibility_services",
            "android.accessibilityservice.AccessibilityService", "android.permission.BIND_ACCESSIBILITY_SERVICE");

    /** Where Vince stores the allowed packages. */
    final String store;
    /** Secure setting with the enabled components, separated by colons. */
    final String setting;
    final String service, permission;

    Guard(String store, String setting, String service, String permission) {
        this.store = store; this.setting = setting; this.service = service; this.permission = permission;
    }

    /** Switches off every component whose package is not in keep. */
    String off(String value, Set<String> keep) {
        StringBuilder s = new StringBuilder();
        if (this == NOTIFICATIONS) for (String c : components(value, keep, false)) s.append("cmd notification disallow_listener ").append(quote(c)).append("; ");
        if (this == SCREEN) {
            Set<String> k = components(value, keep, true);
            if (k.isEmpty()) s.append("settings delete secure ").append(setting).append("; settings put secure accessibility_enabled 0; ");
            else s.append("settings put secure ").append(setting).append(' ').append(quote(String.join(":", k))).append("; ");
        }
        return s.toString();
    }

    /** The class name comes from the app, so it must never reach the shell as a command. */
    private static String quote(String s) { return "'" + s.replace("'", "'\\''") + "'"; }

    /** Enabled components of the packages for which allowed is or is not true, in their order. */
    static Set<String> components(String value, Set<String> packages, boolean contained) {
        Set<String> k = new java.util.LinkedHashSet<>();
        if (value == null) return k;
        for (String c : value.split(":")) if (c.indexOf('/') > 0 && packages.contains(pkg(c)) == contained) k.add(c);
        return k;
    }

    static Set<String> packages(String value) {
        Set<String> k = new HashSet<>();
        for (String c : components(value, Set.of(), false)) k.add(pkg(c));
        return k;
    }

    static String pkg(String component) { return component.substring(0, component.indexOf('/')); }
}
