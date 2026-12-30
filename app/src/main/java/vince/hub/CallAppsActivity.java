package vince.hub;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.LinearLayout;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Shows what is missing for calls in chat apps and gives it in one step. */
public class CallAppsActivity extends PageActivity {
    /** asked: what the app can have at all. */
    private static final class App { String pkg, label; boolean saving; Set<CallNeed> asked = EnumSet.noneOf(CallNeed.class), met = EnumSet.noneOf(CallNeed.class); }

    private LinearLayout list;
    private boolean writing;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout content = page(R.string.cn_title);
        Ui.add(content, Ui.muted(this, R.string.cn_info));
        list = Ui.card(content, R.string.apps);
        Ui.add(list, Ui.muted(this, R.string.reading));
    }

    @Override protected void onResume() { super.onResume(); refresh(); }

    private void refresh() {
        Shell.background(this::load, apps -> {
            if (isDestroyed() || writing) return;
            list.removeViews(1, list.getChildCount() - 1);
            if (apps == null) { Ui.add(list, Ui.muted(this, R.string.shizuku_no_access)); return; }
            if (apps.isEmpty()) Ui.add(list, Ui.muted(this, R.string.cn_none));
            for (App a : apps) Ui.link(list, a.label, summary(a), () -> choose(a));
        });
    }

    private String summary(App a) {
        StringBuilder missing = new StringBuilder();
        for (CallNeed n : a.asked) if (n.required && !a.met.contains(n)) missing.append(missing.length() == 0 ? "" : ", ").append(getString(n.label));
        String s = missing.length() == 0 ? getString(R.string.cn_ready) : getString(R.string.cn_missing, missing);
        return a.saving ? s + "\n" + getString(R.string.cn_saving) : s;
    }

    /** Null without shell access. */
    private List<App> load() {
        PackageManager m = getPackageManager();
        List<App> l = new ArrayList<>();
        Set<String> saving = BatteryGuard.savedApps(this).keySet();
        for (PackageInfo p : m.getInstalledPackages(PackageManager.GET_PERMISSIONS)) {
            if (p.applicationInfo == null || (p.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0 || p.requestedPermissions == null) continue;
            List<String> asked = Arrays.asList(p.requestedPermissions);
            if (!asked.contains(Manifest.permission.MANAGE_OWN_CALLS)) continue;
            String ops = Shell.runNow("cmd appops get " + p.packageName);
            if (ops == null) return null;
            Set<String> granted = new HashSet<>();
            for (int i = 0; i < p.requestedPermissions.length; i++)
                if ((p.requestedPermissionsFlags[i] & PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0) granted.add(p.requestedPermissions[i]);
            App a = new App();
            a.pkg = p.packageName;
            a.label = p.applicationInfo.loadLabel(m).toString();
            a.saving = saving.contains(a.pkg);
            for (CallNeed n : CallNeed.values()) if (asked.contains(n.permission)) {
                a.asked.add(n);
                if (n.met(granted, AppAccess.parse(ops))) a.met.add(n);
            }
            l.add(a);
        }
        Collator names = Collator.getInstance();
        l.sort((x, y) -> names.compare(x.label, y.label));
        return l;
    }

    private void choose(App a) {
        if (writing) return;
        CallNeed[] needs = a.asked.toArray(new CallNeed[0]);
        CharSequence[] items = new CharSequence[needs.length];
        boolean[] on = new boolean[needs.length];
        for (int i = 0; i < needs.length; i++) {
            items[i] = getString(needs[i].label);
            on[i] = needs[i].required || a.met.contains(needs[i]);
        }
        new AlertDialog.Builder(this).setTitle(a.label)
                .setMultiChoiceItems(items, on, (d, i, checked) -> on[i] = checked)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.apply, (d, w) -> apply(a, needs, on)).show();
    }

    private void apply(App a, CallNeed[] needs, boolean[] on) {
        StringBuilder s = new StringBuilder();
        Context c = getApplicationContext();
        boolean before = WatcherClient.allowed(c, Guard.OVERLAY).contains(a.pkg);
        for (int i = 0; i < needs.length; i++) {
            if (on[i] == a.met.contains(needs[i])) continue;
            // The guard must know the choice before the access changes.
            if (needs[i] == CallNeed.OVERLAY) WatcherClient.allow(c, Guard.OVERLAY, a.pkg, on[i]);
            s.append(needs[i].command(a.pkg, on[i]));
        }
        if (s.length() == 0) return;
        writing = true;
        Shell.run(s + "echo @done", output -> {
            writing = false;
            // Nothing changed, so the guard must not leave the app a way in.
            if (output == null && !before) WatcherClient.allow(c, Guard.OVERLAY, a.pkg, false);
            if (isDestroyed()) return;
            if (output == null) toast(R.string.shizuku_not_running);
            else if (output.contains("Exception") || output.contains("Error")) toast(R.string.change_failed);
            refresh();
        });
    }
}
