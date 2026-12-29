package vince.hub;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.os.Process;
import android.provider.Settings;
import android.provider.Telephony;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Which apps can read SMS, notifications and the screen, and a guard that takes this back from any other app. */
public class GuardActivity extends PageActivity {
    private static final String PLAY_SERVICES = "com.google.android.gms";

    /** on: has the access now. permissions: for SMS only. */
    private static final class App { String pkg, label; boolean system, on, isDefault; List<String> permissions; }

    private final Map<Guard, LinearLayout> lists = new EnumMap<>(Guard.class);
    private Switch guard;
    private TextView problem;
    /** Null without shell access. */
    private Map<Guard, List<App>> state;
    private boolean writing;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout content = page(R.string.guard_title);
        Ui.add(content, Ui.muted(this, R.string.guard_info));
        LinearLayout card = Ui.panel(content);
        guard = Ui.toggle(Ui.row(card, getString(R.string.guard_switch), getString(R.string.guard_switch_info)), getString(R.string.guard_switch), this::setGuard);
        problem = Ui.add(card, Ui.muted(this, 0));
        section(content, Guard.SMS, R.string.guard_sms, R.string.guard_sms_info);
        section(content, Guard.NOTIFICATIONS, R.string.guard_notifications, R.string.guard_notifications_info);
        section(content, Guard.SCREEN, R.string.guard_screen, R.string.guard_screen_info);
    }

    private void section(LinearLayout content, Guard g, int title, int info) {
        LinearLayout card = Ui.card(content, title), l = Ui.column(this);
        Ui.add(card, Ui.muted(this, info));
        card.addView(l);
        Ui.add(l, Ui.muted(this, R.string.reading));
        lists.put(g, l);
    }

    @Override protected void onResume() { super.onResume(); refresh(); }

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
        });
    }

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
        // The guard must know the choice before the access changes.
        WatcherClient.allow(this, g, a.pkg, on);
        if (g != Guard.SMS && on) {
            // Android explains what such an app can do, so the user switches it on there.
            open(new Intent(g == Guard.SCREEN ? Settings.ACTION_ACCESSIBILITY_SETTINGS : Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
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
            String now = Shell.runNow("settings get secure " + g.setting);
            if (now == null) return null;
            Set<String> keep = Guard.packages(now.trim());
            return keep.remove(a.pkg) ? Shell.runNow(g.off(now.trim(), keep)) : "";
        }, output -> {
            writing = false;
            if (isDestroyed()) return;
            if (output == null) toast(R.string.shizuku_not_running);
            refresh();
        });
    }

    private static Map<Guard, List<App>> load(Context c) {
        PackageManager m = c.getPackageManager();
        Map<Guard, List<App>> s = new EnumMap<>(Guard.class);
        Collator names = Collator.getInstance();
        for (Guard g : Guard.values()) {
            List<App> l;
            if (g == Guard.SMS) l = smsApps(c, m);
            else {
                String now = Shell.runNow("settings get secure " + g.setting);
                if (now == null) return null;
                l = readers(c, m, g, Guard.packages(now.trim()));
            }
            l.sort((x, y) -> x.on != y.on ? (x.on ? -1 : 1) : x.system != y.system ? (y.system ? -1 : 1) : names.compare(x.label, y.label));
            s.put(g, l);
        }
        return s;
    }

    /** Every app with such a service, switched on or not. */
    private static List<App> readers(Context c, PackageManager m, Guard g, Set<String> on) {
        Map<String, App> k = new TreeMap<>();
        for (ResolveInfo r : m.queryIntentServices(new Intent(g.service), PackageManager.MATCH_DIRECT_BOOT_AWARE | PackageManager.MATCH_DIRECT_BOOT_UNAWARE)) {
            if (r.serviceInfo == null || !g.permission.equals(r.serviceInfo.permission) || r.serviceInfo.packageName.equals(c.getPackageName())) continue;
            App a = new App();
            a.pkg = r.serviceInfo.packageName;
            a.label = r.serviceInfo.applicationInfo.loadLabel(m).toString();
            if (a.label.equals(a.pkg)) a.label = r.loadLabel(m).toString();
            a.system = (r.serviceInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            a.on = on.contains(a.pkg);
            k.put(a.pkg, a);
        }
        return new ArrayList<>(k.values());
    }

    private static List<App> smsApps(Context c, PackageManager m) {
        String smsApp = Telephony.Sms.getDefaultSmsPackage(c);
        List<App> l = new ArrayList<>();
        for (PackageInfo p : m.getInstalledPackages(PackageManager.GET_PERMISSIONS)) {
            // Below the first app id live the parts that deliver the messages.
            if (p.applicationInfo == null || p.applicationInfo.uid < Process.FIRST_APPLICATION_UID || !p.applicationInfo.enabled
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
