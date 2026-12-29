package vince.hub;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Process;
import android.provider.Settings;
import android.provider.Telephony;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Which apps can read SMS, and a guard that takes the permission back from any other app. */
public class SmsActivity extends PageActivity {
    private static final String PLAY_SERVICES = "com.google.android.gms";

    private static final class App { String pkg, label; boolean system, reads, isDefault; List<String> permissions; }
    private static final class State { final List<App> apps = new ArrayList<>(), others = new ArrayList<>(); }

    private Switch guard;
    private TextView problem;
    private LinearLayout installed, system, others;
    private State state;
    private boolean writing;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout content = page(R.string.sms_title);
        Ui.add(content, Ui.muted(this, R.string.sms_info));
        LinearLayout card = Ui.card(content, R.string.sec_protection);
        guard = Ui.toggle(Ui.row(card, getString(R.string.sms_guard), getString(R.string.sms_guard_info)), getString(R.string.sms_guard), this::setGuard);
        problem = Ui.add(card, Ui.muted(this, 0));
        installed = section(content, R.string.sms_installed);
        system = section(content, R.string.sms_system);
        others = section(content, R.string.sms_others);
    }

    private LinearLayout section(LinearLayout content, int title) {
        LinearLayout l = Ui.column(this);
        Ui.card(content, title).addView(l);
        Ui.add(l, Ui.muted(this, R.string.reading));
        return l;
    }

    @Override protected void onResume() { super.onResume(); refresh(); }

    private void refresh() {
        Shell.background(() -> load(this), s -> {
            if (writing || isDestroyed()) return;
            state = s;
            guard.setChecked(WatcherClient.sms(this));
            guard.setEnabled(s != null);
            showProblem();
            installed.removeAllViews();
            system.removeAllViews();
            others.removeAllViews();
            if (s == null) return;
            for (App a : s.apps) {
                String info = a.isDefault ? getString(R.string.sms_default) : a.pkg.equals(PLAY_SERVICES) ? getString(R.string.sms_play) : null;
                Switch w = Ui.toggle(Ui.row(a.system ? system : installed, a.label, info), a.label, on -> change(a, on));
                w.setChecked(a.reads);
                // Without it no SMS would arrive at all.
                w.setEnabled(!a.isDefault || !a.reads);
            }
            if (installed.getChildCount() == 0) Ui.add(installed, Ui.muted(this, R.string.sms_none));
            if (system.getChildCount() == 0) Ui.add(system, Ui.muted(this, R.string.sms_none));
            Ui.add(others, Ui.muted(this, s.others.isEmpty() ? R.string.sms_others_none : R.string.sms_others_info));
            for (App a : s.others) Ui.link(others, a.label, getString(a.system ? R.string.power_notifications : R.string.power_accessibility),
                    () -> open(new Intent(a.system ? Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS : Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        });
    }

    private void showProblem() {
        boolean on = WatcherClient.sms(this), silent = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED;
        String s = state == null ? getString(R.string.shizuku_no_access) : on && silent ? getString(R.string.sms_silent) : "";
        problem.setText(s);
        problem.setVisibility(s.isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE);
    }

    private void setGuard(boolean on) {
        if (state == null) return;
        if (on) {
            Set<String> allowed = new HashSet<>();
            for (App a : state.apps) if (a.reads) allowed.add(a.pkg);
            WatcherClient.setSmsAllowed(this, allowed);
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        WatcherClient.setSms(this, on);
        showProblem();
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) { showProblem(); }

    private void change(App a, boolean on) {
        writing = true;
        allow(this, a.pkg, on);
        List<String> l = new ArrayList<>(a.permissions);
        // A system app keeps sending, such as the dialer's quick replies.
        if (a.system) l.remove(SmsRules.SEND);
        Shell.run(on ? SmsRules.allow(a.pkg, l) : SmsRules.block(a.pkg, l), output -> {
            writing = false;
            if (isDestroyed()) return;
            if (output == null) toast(R.string.shizuku_not_running);
            refresh();
        });
    }

    /** The guard must know the choice before the permission changes. */
    static void allow(Context c, String pkg, boolean on) {
        Set<String> s = WatcherClient.smsAllowed(c);
        if (on ? s.add(pkg) : s.remove(pkg)) WatcherClient.setSmsAllowed(c, s);
    }

    /** Null without shell access. */
    private static State load(Context c) {
        SecurityRules.Table t = SecurityRules.parse(Shell.runNow(SecurityRules.READ));
        if (t == null) return null;
        PackageManager m = c.getPackageManager();
        String smsApp = Telephony.Sms.getDefaultSmsPackage(c);
        State s = new State();
        for (PackageInfo p : m.getInstalledPackages(PackageManager.GET_PERMISSIONS)) {
            // Below the first app id live the parts that deliver the messages.
            if (p.applicationInfo == null || p.applicationInfo.uid < Process.FIRST_APPLICATION_UID || !p.applicationInfo.enabled
                    || p.packageName.equals(c.getPackageName())) continue;
            boolean system = (p.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            for (Set<String> k : List.of(t.notifications, t.accessibility)) if (k.contains(p.packageName)) {
                App a = new App();
                a.label = p.applicationInfo.loadLabel(m).toString();
                a.system = k == t.notifications;
                s.others.add(a);
            }
            App a = new App();
            a.permissions = SmsRules.requested(p.requestedPermissions);
            if (a.permissions.isEmpty()) continue;
            List<String> granted = granted(p);
            a.pkg = p.packageName;
            a.isDefault = a.pkg.equals(smsApp);
            a.system = system && !a.isDefault;
            // Hidden system parts without a screen only confuse; Play services is the exception.
            if (a.system && !a.pkg.equals(PLAY_SERVICES) && m.getLaunchIntentForPackage(a.pkg) == null) continue;
            a.label = p.applicationInfo.loadLabel(m).toString();
            if (!granted.isEmpty()) {
                String ops = Shell.runNow("cmd appops get " + a.pkg);
                a.reads = SmsRules.reads(granted, AppAccess.parse(ops == null ? "" : ops));
            }
            s.apps.add(a);
        }
        Collator names = Collator.getInstance();
        s.apps.sort((x, y) -> x.reads != y.reads ? (x.reads ? -1 : 1) : names.compare(x.label, y.label));
        s.others.sort((x, y) -> names.compare(x.label, y.label));
        return s;
    }

    static List<String> granted(PackageInfo p) {
        List<String> l = new ArrayList<>();
        for (int i = 0; p.requestedPermissions != null && i < p.requestedPermissions.length; i++)
            if ((p.requestedPermissionsFlags[i] & PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
                    && SmsRules.READING.contains(p.requestedPermissions[i])) l.add(p.requestedPermissions[i]);
        return l;
    }
}
