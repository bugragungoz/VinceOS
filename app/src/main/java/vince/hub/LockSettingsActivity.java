package vince.hub;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.text.Collator;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Apps to lock. While the lock is on, this screen asks for verification too. */
public class LockSettingsActivity extends PageActivity {
    private Switch main;
    private TextView status;
    private Button relock;
    private CancellationSignal prompt;
    private boolean verified;
    private AlertDialog dialog;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout content = page(R.string.app_lock);

        LinearLayout card = Ui.card(content, R.string.lock);
        main = Ui.toggle(Ui.row(card, getString(R.string.lock_apps), getString(R.string.lock_apps_info)), getString(R.string.lock_apps), this::change);
        status = Ui.add(card, Ui.muted(this, 0));
        relock = Ui.add(card, Ui.button(this, 0, this::chooseRelock));

        card = Ui.card(content, R.string.lock_notes_title);
        Ui.add(card, Ui.muted(this, R.string.lock_notes));

        LinearLayout list = Ui.card(content, R.string.apps);
        scroll.setVisibility(View.INVISIBLE);
        Shell.background(this::launchableApps, apps -> {
            Set<String> selected = WatcherClient.packages(this);
            apps.forEach((key, pkg) -> {
                String label = key.substring(0, key.indexOf('\n'));
                Ui.toggle(Ui.row(list, label, null), label, on -> {
                    Set<String> s = WatcherClient.packages(this);
                    if (on) s.add(pkg); else s.remove(pkg);
                    WatcherClient.setPackages(this, s);
                }).setChecked(selected.contains(pkg));
            });
        });
    }

    /** Sorted by name. The key is "label\npackage" so apps with the same name do not replace each other. */
    private Map<String, String> launchableApps() {
        PackageManager m = getPackageManager();
        Map<String, String> apps = new TreeMap<>(Collator.getInstance()::compare);
        Set<String> exempt = Watcher.exemptPackages(this);
        for (ResolveInfo r : m.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            String p = r.activityInfo.packageName;
            if (!exempt.contains(p)) apps.put(String.valueOf(r.activityInfo.applicationInfo.loadLabel(m)).replace('\n', ' ') + "\n" + p, p);
        }
        return apps;
    }

    @Override protected void onResume() {
        super.onResume();
        if (verified || !WatcherClient.lock(this) || !DeviceAuth.available(this)) { show(); return; }
        if (prompt == null) prompt = DeviceAuth.ask(this, getString(R.string.lock_settings), () -> { prompt = null; show(); }, this::finish);
    }

    @Override protected void onStop() {
        super.onStop();
        verified = false;
        // It would stay usable over the hidden page.
        if (dialog != null) dialog.dismiss();
        if (WatcherClient.lock(this)) scroll.setVisibility(View.INVISIBLE);
    }

    private void show() {
        verified = true;
        scroll.setVisibility(View.VISIBLE);
        refresh();
    }

    private void refresh() {
        boolean on = WatcherClient.lock(this);
        main.setChecked(on);
        relock.setText(getString(R.string.relock, getString(WatcherClient.RELOCK_LABELS[relockIndex()])));
        if (!on) { status.setText(R.string.off); return; }
        Shell.background(() -> WatcherClient.problem(this), s -> status.setText(s == null ? getString(R.string.running) : s));
    }

    private void change(boolean on) {
        main.setChecked(!on);
        if (!on) { WatcherClient.setLock(this, false); refresh(); return; }
        if (!DeviceAuth.available(this)) { toast(R.string.lock_needs_credential); return; }
        if (!Shell.shizukuGranted()) { toast(R.string.shizuku_no_access); return; }
        // Turned on only if verification really works on this phone, so nobody is locked out.
        DeviceAuth.ask(this, getString(R.string.lock_turn_on), () -> {
            WatcherClient.setLock(this, true);
            refresh();
            main.postDelayed(this::refresh, 2500);
        }, () -> toast(R.string.lock_not_verified));
    }

    private int relockIndex() {
        for (int i = 0; i < WatcherClient.RELOCK_MS.length; i++) if (WatcherClient.RELOCK_MS[i] == WatcherClient.relockMs(this)) return i;
        return 0;
    }

    private void chooseRelock() {
        String[] labels = new String[WatcherClient.RELOCK_LABELS.length];
        for (int i = 0; i < labels.length; i++) labels[i] = getString(WatcherClient.RELOCK_LABELS[i]);
        dialog = new AlertDialog.Builder(this).setTitle(R.string.relock_title)
                .setSingleChoiceItems(labels, relockIndex(), (d, i) -> {
                    WatcherClient.setRelockMs(this, WatcherClient.RELOCK_MS[i]);
                    refresh();
                    d.dismiss();
                }).show();
    }
}
