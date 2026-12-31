package vince.hub;

import android.Manifest;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.provider.Telephony;

import java.security.KeyStore;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Reads the phone's security state and the powers of installed apps. Call from a background thread. */
final class SecurityScan {
    static final class App {
        String pkg, label;
        boolean fromStore;
        final Set<SecurityRules.Power> powers = EnumSet.noneOf(SecurityRules.Power.class);
        int risk() { return SecurityRules.risk(powers, fromStore); }
    }

    final SecurityRules.Table table;
    /** Installed apps with at least one power, riskiest first. */
    final List<App> apps = new ArrayList<>();
    /** Root certificates added by a user or app; -1 if unreadable. */
    final int userCertificates;
    /** Default SMS app; it reads every code. */
    private String smsApp;

    private SecurityScan(SecurityRules.Table table, int userCertificates) { this.table = table; this.userCertificates = userCertificates; }

    /** Null without shell access. */
    static SecurityScan run(Context c) {
        SecurityRules.Table t = SecurityRules.parse(Shell.runNow(SecurityRules.READ));
        if (t == null) return null;
        SecurityScan s = new SecurityScan(t, userCertificates());
        PackageManager m = c.getPackageManager();
        Set<String> admins = new HashSet<>();
        List<ComponentName> active = c.getSystemService(DevicePolicyManager.class).getActiveAdmins();
        if (active != null) for (ComponentName a : active) admins.add(a.getPackageName());
        String smsApp = s.smsApp = Telephony.Sms.getDefaultSmsPackage(c);
        for (PackageInfo p : m.getInstalledPackages(PackageManager.GET_PERMISSIONS)) {
            if (p.applicationInfo == null || p.packageName.equals(c.getPackageName())) continue;
            boolean system = (p.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            // An update of a system part, or an app that carries the ROM's signature, can only come from outside.
            boolean systemKey = (!system || (p.applicationInfo.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0)
                    && m.checkSignatures(p.packageName, "android") == PackageManager.SIGNATURE_MATCH;
            if (system && !systemKey) continue;
            App a = new App();
            a.pkg = p.packageName;
            if (systemKey) a.powers.add(SecurityRules.Power.SYSTEM_KEY);
            if (t.accessibility.contains(a.pkg)) a.powers.add(SecurityRules.Power.ACCESSIBILITY);
            if (admins.contains(a.pkg)) a.powers.add(SecurityRules.Power.ADMIN);
            if (t.notifications.contains(a.pkg)) a.powers.add(SecurityRules.Power.NOTIFICATIONS);
            if (t.overlay.contains(a.pkg)) a.powers.add(SecurityRules.Power.OVERLAY);
            if (t.install.contains(a.pkg)) a.powers.add(SecurityRules.Power.INSTALL);
            if (!a.pkg.equals(smsApp) && readsSms(p)) a.powers.add(SecurityRules.Power.SMS);
            if (a.powers.isEmpty()) continue;
            a.label = p.applicationInfo.loadLabel(m).toString();
            try { a.fromStore = "com.android.vending".equals(m.getInstallSourceInfo(a.pkg).getInstallingPackageName()); }
            catch (PackageManager.NameNotFoundException e) { continue; }
            s.apps.add(a);
        }
        Collator names = Collator.getInstance();
        s.apps.sort((a, b) -> a.risk() != b.risk() ? b.risk() - a.risk() : names.compare(a.label, b.label));
        return s;
    }

    private static boolean readsSms(PackageInfo p) {
        if (p.requestedPermissions == null || p.requestedPermissionsFlags == null) return false;
        for (int i = 0; i < p.requestedPermissions.length; i++) {
            String n = p.requestedPermissions[i];
            if ((n.equals(Manifest.permission.READ_SMS) || n.equals(Manifest.permission.RECEIVE_SMS))
                    && (p.requestedPermissionsFlags[i] & PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0) return true;
        }
        return false;
    }

    private static int userCertificates() {
        try {
            KeyStore k = KeyStore.getInstance("AndroidCAStore");
            k.load(null);
            int n = 0;
            for (String alias : Collections.list(k.aliases())) if (alias.startsWith("user:")) n++;
            return n;
        } catch (Exception e) { return -1; }
    }

    /** What the watch compares between two scans. Powers that honest apps gain often are left out; SMS counts only outside the Play Store. */
    Set<String> fingerprint() {
        Set<String> k = new HashSet<>();
        for (App a : apps) for (SecurityRules.Power p : a.powers)
            if (p == SecurityRules.Power.SYSTEM_KEY || p == SecurityRules.Power.ACCESSIBILITY || p == SecurityRules.Power.ADMIN || p == SecurityRules.Power.NOTIFICATIONS
                    || p == SecurityRules.Power.SMS && !a.fromStore)
                k.add(a.pkg + "|" + p.name());
        k.add("smsapp|" + smsApp);
        if (userCertificates != 0) k.add("certificates|" + userCertificates);
        return k;
    }

    static int label(SecurityRules.Power p) {
        return switch (p) {
            case SYSTEM_KEY -> R.string.power_system_key;
            case ACCESSIBILITY -> R.string.power_accessibility;
            case ADMIN -> R.string.power_admin;
            case NOTIFICATIONS -> R.string.power_notifications;
            case SMS -> R.string.power_sms;
            case OVERLAY -> R.string.power_overlay;
            case INSTALL -> R.string.power_install;
        };
    }
}
