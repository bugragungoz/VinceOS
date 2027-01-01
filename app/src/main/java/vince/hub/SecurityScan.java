package vince.hub;

import android.Manifest;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.ProxyInfo;
import android.net.Uri;
import android.net.http.SslCertificate;
import android.provider.Telephony;

import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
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
    /** Root certificates added by a user or app, SHA-256 to name; null if unreadable. */
    final Map<String, String> certificates;

    /** Proxy of the connected network only, host:port or script; null for none. */
    String networkProxy;

    private SecurityScan(SecurityRules.Table table, Map<String, String> certificates) { this.table = table; this.certificates = certificates; }

    /** Null without shell access. */
    static SecurityScan run(Context c) {
        SecurityRules.Table t = SecurityRules.parse(Shell.runNow(SecurityRules.READ));
        if (t == null) return null;
        SecurityScan s = new SecurityScan(t, certificates("user:"));
        if (t.proxy == null) {
            ProxyInfo p = c.getSystemService(ConnectivityManager.class).getDefaultProxy();
            if (p != null && !Uri.EMPTY.equals(p.getPacFileUrl())) s.networkProxy = SecurityRules.plain(p.getPacFileUrl().toString());
            else if (p != null && p.getHost() != null && !p.getHost().isEmpty()) s.networkProxy = SecurityRules.plain(p.getHost() + ":" + p.getPort());
        }
        PackageManager m = c.getPackageManager();
        Set<String> admins = new HashSet<>();
        List<ComponentName> active = c.getSystemService(DevicePolicyManager.class).getActiveAdmins();
        if (active != null) for (ComponentName a : active) admins.add(a.getPackageName());
        String smsApp = Telephony.Sms.getDefaultSmsPackage(c);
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

    /** prefix: "user:" or "system:". */
    static Map<String, String> certificates(String prefix) {
        try {
            KeyStore k = KeyStore.getInstance("AndroidCAStore");
            k.load(null);
            Map<String, String> m = new HashMap<>();
            for (String alias : Collections.list(k.aliases())) {
                if (!alias.startsWith(prefix)) continue;
                // One broken file must not hide the others.
                try {
                    Certificate x = k.getCertificate(alias);
                    m.put(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(x.getEncoded())), name(x, alias));
                } catch (Exception e) { m.put(alias, SecurityRules.plain(alias)); }
            }
            return m;
        } catch (Exception e) { return null; }
    }

    private static String name(Certificate x, String alias) {
        if (!(x instanceof X509Certificate)) return SecurityRules.plain(alias);
        SslCertificate.DName d = new SslCertificate((X509Certificate) x).getIssuedTo();
        for (String n : new String[]{d.getCName(), d.getOName(), d.getDName()})
            if (n != null && !SecurityRules.plain(n).isEmpty()) return SecurityRules.plain(n);
        return SecurityRules.plain(alias);
    }

    /** What the job compares between two scans. The fraud guard watches everything else. */
    Set<String> fingerprint() {
        Set<String> k = new HashSet<>();
        for (App a : apps) if (a.powers.contains(SecurityRules.Power.SYSTEM_KEY)) k.add(a.pkg + "|" + SecurityRules.Power.SYSTEM_KEY.name());
        if (certificates == null) k.add(SecurityRules.UNREADABLE);
        else for (String x : certificates.keySet()) k.add(SecurityRules.CERTIFICATE + x);
        // Not the proxy of the network: it changes with every network.
        if (table.proxy != null) k.add("proxy|" + table.proxy);
        if (table.dns != null) k.add("dns|" + table.dns);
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
