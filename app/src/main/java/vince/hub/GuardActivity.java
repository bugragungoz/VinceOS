package vince.hub;

import android.Manifest;
import android.app.AlertDialog;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.ComponentInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Bundle;
import android.os.Process;
import android.provider.Settings;
import android.provider.Telephony;
import android.telecom.CallRedirectionService;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Which apps have a power that banking trojans use, and a guard that takes it back from any other app. */
public class GuardActivity extends PageActivity {
    private static final String PLAY_SERVICES = "com.google.android.gms", ASK = "ask";

    /** on: has the access now. permissions: for SMS only. */
    private static final class App { String pkg, label; boolean system, on, isDefault; List<String> permissions; }

    private final Map<Guard, LinearLayout> lists = new EnumMap<>(Guard.class);
    private Switch guard;
    private TextView problem;
    /** From a notice: the power and the package to ask about. */
    private Uri ask;
    private AlertDialog question;
    /** Null without shell access. */
    private Map<Guard, List<App>> state;
    private boolean writing;

    /** Opens this page with a question about one app. The data keeps the notices apart; Android ignores extras there. */
    static Intent ask(Context c, Guard g, String pkg) {
        Intent i = new Intent(c, GuardActivity.class);
        // These take over the phone, so a tap on a notice must not be enough: the user reads the page.
        return g == Guard.SCREEN || g == Guard.ADMIN || g == Guard.SHELL ? i : i.setData(Uri.fromParts("guard", g.name(), pkg));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ask = b == null ? getIntent().getData() : b.getParcelable(ASK, Uri.class);
        LinearLayout content = page(R.string.guard_title);
        Ui.add(content, Ui.muted(this, R.string.guard_info));
        LinearLayout card = Ui.panel(content);
        guard = Ui.toggle(Ui.row(card, getString(R.string.guard_switch), getString(R.string.guard_switch_info)), getString(R.string.guard_switch), this::setGuard);
        // Right from the start: a guard that shows as off while the page loads is alarming.
        guard.setChecked(WatcherClient.guard(this));
        guard.setEnabled(false);
        problem = Ui.add(card, Ui.muted(this, 0));
        Ui.link(Ui.panel(content), getString(R.string.guard_space), getString(R.string.guard_space_info),
                () -> open(new Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)));
        section(content, Guard.SMS, R.string.guard_sms, R.string.guard_sms_info);
        section(content, Guard.NOTIFICATIONS, R.string.guard_notifications, R.string.guard_notifications_info);
        section(content, Guard.SCREEN, R.string.guard_screen, R.string.guard_screen_info);
        section(content, Guard.SHELL, R.string.guard_shell, R.string.guard_shell_info);
        section(content, Guard.OVERLAY, R.string.guard_overlay, R.string.guard_overlay_info);
        section(content, Guard.KEYBOARD, R.string.guard_keyboard, R.string.guard_keyboard_info);
        section(content, Guard.USAGE, R.string.guard_usage, R.string.guard_usage_info);
        section(content, Guard.INSTALL, R.string.guard_install, R.string.guard_install_info);
        section(content, Guard.ADMIN, R.string.guard_admin, R.string.guard_admin_info);
        section(content, Guard.ROLES, R.string.guard_roles, R.string.guard_roles_info);
        section(content, Guard.VPN, R.string.guard_vpn, R.string.guard_vpn_info);
        section(content, Guard.FILES, R.string.guard_files, R.string.guard_files_info);
    }

    private void section(LinearLayout content, Guard g, int title, int info) {
        LinearLayout card = Ui.card(content, title), l = Ui.column(this);
        Ui.add(card, Ui.muted(this, info));
        card.addView(l);
        Ui.add(l, Ui.muted(this, R.string.reading));
        lists.put(g, l);
    }

    @Override protected void onResume() { super.onResume(); refresh(); }

    /** The question stays when the phone is turned before it was answered. */
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putParcelable(ASK, ask); }

    @Override protected void onDestroy() { if (question != null) question.dismiss(); super.onDestroy(); }

    private void refresh() {
        Shell.background(() -> load(this), s -> {
            if (writing || isDestroyed()) return;
            state = s;
            boolean on = WatcherClient.guard(this);
            guard.setChecked(on);
            guard.setEnabled(s != null);
            showProblem();
            for (Guard g : Guard.values()) {
                LinearLayout l = lists.get(g);
                l.removeAllViews();
                if (s == null) continue;
                Set<String> allowed = WatcherClient.allowed(this, g);
                for (App a : s.get(g)) {
                    // Allowed here but not switched on in Android is worth showing: it could be switched on unnoticed.
                    boolean may = a.on || on && g != Guard.SMS && allowed.contains(a.pkg);
                    String info = a.isDefault ? getString(R.string.guard_default) : g == Guard.SMS && a.pkg.equals(PLAY_SERVICES) ? getString(R.string.guard_play)
                            : may && !a.on ? getString(R.string.guard_not_on) : a.system ? getString(R.string.guard_system) : null;
                    Switch w = Ui.toggle(Ui.row(l, a.label, info), a.label, x -> change(g, a, x));
                    w.setChecked(may);
                    // Without it no SMS would arrive at all.
                    w.setEnabled(!a.isDefault || !a.on);
                }
                if (l.getChildCount() == 0) Ui.add(l, Ui.muted(this, R.string.guard_none));
            }
            if (s != null && ask != null && !isFinishing()) showQuestion(ask);
        });
    }

    private void showQuestion(Uri u) {
        if (question != null && question.isShowing()) return;
        for (Guard g : Guard.values()) if (g.name().equals(u.getSchemeSpecificPart()))
            for (App a : state.get(g)) if (a.pkg.equals(u.getFragment()) && !a.on) {
                question = new AlertDialog.Builder(this).setTitle(getString(R.string.guard_ask, a.label))
                        // The card of the power: title, then what it can do.
                        .setMessage(getString(R.string.guard_ask_info, text(g, 0), text(g, 1)))
                        .setNegativeButton(R.string.guard_keep_off, (d, i) -> ask = null)
                        .setOnCancelListener(d -> ask = null)
                        .setPositiveButton(R.string.pm_allow, (d, i) -> { ask = null; change(g, a, true); }).show();
                return;
            }
        ask = null; // Allowed or removed meanwhile.
    }

    private CharSequence text(Guard g, int i) { return ((TextView) ((LinearLayout) lists.get(g).getParent()).getChildAt(i)).getText(); }

    private boolean silent() { return checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED; }

    private void showProblem() {
        String s = state == null ? getString(R.string.shizuku_no_access) : WatcherClient.guard(this) && silent() ? getString(R.string.guard_silent) : "";
        problem.setText(s);
        problem.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE);
    }

    /** Whatever has access when the guard is switched on keeps it; the lists below show it. */
    private void setGuard(boolean on) {
        if (state == null) return;
        if (on) {
            for (Guard g : Guard.values()) {
                Set<String> allowed = new HashSet<>();
                for (App a : state.get(g)) if (a.on) allowed.add(a.pkg);
                WatcherClient.setAllowed(this, g, allowed);
            }
            if (silent()) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        WatcherClient.setGuard(this, on);
        showProblem();
        refresh();
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) { showProblem(); }

    private void change(Guard g, App a, boolean on) {
        // Only another app can take over, so the user chooses it in Android.
        if (g == Guard.ROLES && a.on && !on) { open(new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)); return; }
        boolean before = WatcherClient.allowed(this, g).contains(a.pkg);
        // The guard must know the choice before the access changes.
        WatcherClient.allow(this, g, a.pkg, on);
        // Android explains what such an app can do, so the user switches it on there. Only the guard can remove an administrator.
        if (g == Guard.ADMIN && (on || !WatcherClient.guard(this))) {
            open(new Intent().setClassName("com.android.settings", "com.android.settings.Settings$DeviceAdminSettingsActivity"));
            return;
        }
        if (g == Guard.ROLES) { if (on) open(new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)); else refresh(); return; }
        if (g == Guard.ADMIN) { guard.postDelayed(this::refresh, 1500); return; }
        // Shizuqu asks the user itself. The guard takes the access back and starts the server anew, about half a minute without shell access.
        if (g == Guard.SHELL && on) { BundledApp.SHIZUKU.open(this); return; }
        if (g == Guard.SHELL) {
            // Only on the list, not allowed in Shizuqu.
            if (!a.on) { refresh(); return; }
            toast(R.string.guard_shell_restart);
            // The shell process ends with the server, so no answer comes back and the page has to look again later.
            if (a.system || !WatcherClient.guard(this)) Shell.run(Guard.revokeShell(a.pkg), output -> { });
            for (int s : new int[]{2, 35}) guard.postDelayed(this::refresh, s * 1000L);
            return;
        }
        // Only the guard can end a VPN that Android runs for the app.
        if (g == Guard.VPN && !on && !a.system && WatcherClient.guard(this)) { guard.postDelayed(this::refresh, 2500); return; }
        if (g.setting != null && on) {
            open(new Intent(switch (g) {
                case SCREEN -> Settings.ACTION_ACCESSIBILITY_SETTINGS;
                case KEYBOARD -> Settings.ACTION_INPUT_METHOD_SETTINGS;
                default -> Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS;
            }));
            return;
        }
        writing = true;
        Shell.background(() -> {
            if (g == Guard.SMS) {
                List<String> l = new ArrayList<>(a.permissions);
                // A system app keeps sending, such as the dialer's quick replies.
                if (a.system) l.remove(SmsRules.SEND);
                return Shell.runNow(on ? SmsRules.allow(a.pkg, l) : SmsRules.block(a.pkg, l));
            }
            if (g.op != null) return Shell.runNow(g.set(a.pkg, on));
            String now = Shell.runNow("settings get secure " + g.setting);
            if (Guard.unread(now)) return now;
            Set<String> keep = Guard.packages(now);
            return keep.remove(a.pkg) ? Shell.runNow(g.off(now, keep, components(this, g, Set.of(a.pkg)))) : "";
        }, output -> {
            writing = false;
            // Nothing changed, so the guard must not leave the app a way in.
            if (AppAccess.failed(output) && on) WatcherClient.allow(this, g, a.pkg, before);
            if (isDestroyed()) return;
            if (output == null) toast(R.string.shizuku_not_running);
            else if (AppAccess.failed(output)) toast(R.string.change_failed);
            refresh();
        });
    }

    private static Map<Guard, List<App>> load(Context c) {
        PackageManager m = c.getPackageManager();
        Map<Guard, List<App>> s = new EnumMap<>(Guard.class);
        Collator names = Collator.getInstance();
        for (Guard g : Guard.values()) {
            List<App> l;
            Set<String> on = new HashSet<>();
            if (g == Guard.SMS) l = smsApps(c, m);
            else if (g.op != null) {
                String now = Shell.runNow(g.readHolders(g == Guard.FILES ? asking(c, g) : List.of()));
                if (Guard.unread(now)) return null;
                on = Guard.holders(now);
                l = g.service != null ? readers(c, m, g, on) : powerApps(c, m, g, on);
            } else if (g == Guard.ROLES) {
                StringBuilder read = new StringBuilder();
                for (String r : Guard.ROLE_NAMES) read.append("cmd role get-role-holders ").append(r).append("; ");
                String now = Shell.runNow(read.toString());
                if (Guard.unread(now)) return null;
                l = roleApps(c, m, Guard.holders(now.replace(';', '\n')));
            } else if (g == Guard.SHELL) {
                on.addAll(shellApps(c));
                l = powerApps(c, m, g, on);
            } else if (g == Guard.ADMIN) {
                List<ComponentName> active = c.getSystemService(DevicePolicyManager.class).getActiveAdmins();
                if (active != null) for (ComponentName a : active) on.add(a.getPackageName());
                l = readers(c, m, g, on);
            } else {
                String now = Shell.runNow("settings get secure " + g.setting);
                if (Guard.unread(now)) return null;
                on = Guard.packages(now);
                l = readers(c, m, g, on);
            }
            addMissing(c, m, l, on);
            // The guard leaves parts of the ROM alone, but the user must see who can control the phone.
            if (!g.watchesSystem() && g != Guard.SHELL) l.removeIf(a -> a.system);
            l.sort((x, y) -> x.on != y.on ? (x.on ? -1 : 1) : x.system != y.system ? (y.system ? -1 : 1) : names.compare(x.label, y.label));
            s.put(g, l);
        }
        return s;
    }

    /** Apps that may use Shizuqu, except Vince. */
    static Set<String> shellApps(Context c) {
        Set<String> k = new HashSet<>();
        for (PackageInfo p : c.getPackageManager().getPackagesHoldingPermissions(new String[]{Guard.SHELL.permission}, 0)) k.add(p.packageName);
        k.remove("vince.hub");
        return k;
    }

    /** Apps of the user that have the permission of this power in their manifest. */
    static List<String> asking(Context c, Guard g) {
        List<String> l = new ArrayList<>();
        for (PackageInfo p : c.getPackageManager().getInstalledPackages(PackageManager.GET_PERMISSIONS))
            if (p.applicationInfo != null && (p.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) == 0 && p.requestedPermissions != null
                    && Arrays.asList(p.requestedPermissions).contains(g.permission)) l.add(p.packageName);
        return l;
    }

    /**
     * Android does not list the services of a frozen app, but it still has the access. Left out here, the guard would take it
     * back as soon as it is switched on.
     */
    private static void addMissing(Context c, PackageManager m, List<App> l, Set<String> on) {
        Set<String> missing = new HashSet<>(on);
        missing.remove(c.getPackageName());
        for (App a : l) missing.remove(a.pkg);
        for (String p : missing) try {
            ApplicationInfo i = m.getApplicationInfo(p, 0);
            App a = new App();
            a.pkg = p;
            a.on = true;
            a.system = (i.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            a.label = i.loadLabel(m).toString();
            l.add(a);
        } catch (PackageManager.NameNotFoundException ignored) { }
    }

    /** Exact names of the notification listeners of these packages, as the setting has them. */
    static List<String> components(Context c, Guard g, Set<String> packages) {
        List<String> l = new ArrayList<>();
        if (g != Guard.NOTIFICATIONS) return l;
        for (String p : packages) for (ResolveInfo r : c.getPackageManager().queryIntentServices(new Intent(g.service).setPackage(p),
                PackageManager.MATCH_DIRECT_BOOT_AWARE | PackageManager.MATCH_DIRECT_BOOT_UNAWARE)) {
            ComponentName n = new ComponentName(r.serviceInfo.packageName, r.serviceInfo.name);
            l.add(n.flattenToString());
            l.add(n.flattenToShortString());
        }
        return l;
    }

    /** Every app with such a service, switched on or not. */
    private static List<App> readers(Context c, PackageManager m, Guard g, Set<String> on) {
        Map<String, App> k = new TreeMap<>();
        Intent i = new Intent(g.service);
        int flags = PackageManager.MATCH_DIRECT_BOOT_AWARE | PackageManager.MATCH_DIRECT_BOOT_UNAWARE;
        for (ResolveInfo r : g == Guard.ADMIN ? m.queryBroadcastReceivers(i, flags) : m.queryIntentServices(i, flags)) {
            ComponentInfo s = r.serviceInfo != null ? r.serviceInfo : r.activityInfo;
            if (s == null || !g.permission.equals(r.serviceInfo != null ? r.serviceInfo.permission : r.activityInfo.permission)
                    || s.packageName.equals(c.getPackageName())) continue;
            App a = new App();
            a.pkg = s.packageName;
            a.label = s.applicationInfo.loadLabel(m).toString();
            if (a.label.equals(a.pkg)) a.label = r.loadLabel(m).toString();
            a.system = (s.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            a.on = on.contains(a.pkg);
            k.put(a.pkg, a);
        }
        return new ArrayList<>(k.values());
    }

    /** Every app that could become a default app. */
    private static List<App> roleApps(Context c, PackageManager m, Set<String> on) {
        Set<String> able = new HashSet<>(on);
        for (ResolveInfo r : m.queryBroadcastReceivers(new Intent(Telephony.Sms.Intents.SMS_DELIVER_ACTION), 0)) able.add(r.activityInfo.packageName);
        for (Intent i : new Intent[]{new Intent(Intent.ACTION_DIAL), new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)})
            for (ResolveInfo r : m.queryIntentActivities(i, PackageManager.MATCH_ALL)) able.add(r.activityInfo.packageName);
        for (ResolveInfo r : m.queryIntentServices(new Intent(CallRedirectionService.SERVICE_INTERFACE), 0)) able.add(r.serviceInfo.packageName);
        List<App> l = new ArrayList<>();
        for (String p : able) try {
            ApplicationInfo i = m.getApplicationInfo(p, 0);
            if ((i.flags & ApplicationInfo.FLAG_SYSTEM) != 0 || p.equals(c.getPackageName())) continue;
            App a = new App();
            a.pkg = p;
            a.on = on.contains(p);
            a.label = i.loadLabel(m).toString();
            l.add(a);
        } catch (PackageManager.NameNotFoundException ignored) { }
        return l;
    }

    /** Every app that asks for the power in its manifest. */
    private static List<App> powerApps(Context c, PackageManager m, Guard g, Set<String> on) {
        List<App> l = new ArrayList<>();
        for (PackageInfo p : m.getInstalledPackages(PackageManager.GET_PERMISSIONS)) {
            if (p.applicationInfo == null || p.requestedPermissions == null || p.packageName.equals(c.getPackageName())
                    || !Arrays.asList(p.requestedPermissions).contains(g.permission)) continue;
            App a = new App();
            a.pkg = p.packageName;
            a.system = (p.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            a.on = on.contains(a.pkg);
            if (a.system) continue; // Loading a label is slow.
            a.label = p.applicationInfo.loadLabel(m).toString();
            l.add(a);
        }
        return l;
    }

    /** Packages that have each power now; null without shell access. Call from a background thread. */
    static Map<Guard, Set<String>> holders(Context c) {
        Map<Guard, List<App>> now = load(c);
        if (now == null) return null;
        Map<Guard, Set<String>> k = new EnumMap<>(Guard.class);
        now.forEach((g, l) -> {
            Set<String> s = new HashSet<>();
            for (App a : l) if (a.on) s.add(a.pkg);
            k.put(g, s);
        });
        return k;
    }

    private static List<App> smsApps(Context c, PackageManager m) {
        String smsApp = Telephony.Sms.getDefaultSmsPackage(c);
        List<App> l = new ArrayList<>();
        for (PackageInfo p : m.getInstalledPackages(PackageManager.GET_PERMISSIONS)) {
            // Below the first app id live the parts that deliver the messages.
            if (p.applicationInfo == null || p.applicationInfo.uid < Process.FIRST_APPLICATION_UID || !p.applicationInfo.enabled && (p.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                    || p.packageName.equals(c.getPackageName())) continue;
            App a = new App();
            a.permissions = SmsRules.requested(p.requestedPermissions);
            if (a.permissions.isEmpty()) continue;
            a.pkg = p.packageName;
            a.isDefault = a.pkg.equals(smsApp);
            a.system = (p.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0 && !a.isDefault;
            // Hidden system parts without a screen only confuse; Play services is the exception.
            if (a.system && !a.pkg.equals(PLAY_SERVICES) && m.getLaunchIntentForPackage(a.pkg) == null) continue;
            a.label = p.applicationInfo.loadLabel(m).toString();
            List<String> granted = granted(p);
            if (!granted.isEmpty()) {
                String ops = Shell.runNow("cmd appops get " + a.pkg);
                a.on = SmsRules.reads(granted, AppAccess.parse(ops == null ? "" : ops));
            }
            l.add(a);
        }
        return l;
    }

    static List<String> granted(PackageInfo p) {
        List<String> l = new ArrayList<>();
        for (int i = 0; p.requestedPermissions != null && i < p.requestedPermissions.length; i++)
            if ((p.requestedPermissionsFlags[i] & PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
                    && SmsRules.READING.contains(p.requestedPermissions[i])) l.add(p.requestedPermissions[i]);
        return l;
    }
}
