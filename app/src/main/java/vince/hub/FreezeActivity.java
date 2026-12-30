package vince.hub;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Turns apps off and on again. Hail works on the same state, so an app frozen in one is frozen in the other. */
public class FreezeActivity extends PageActivity {
    private LinearLayout frozen, others;
    private TextView note;
    private boolean writing;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout content = page(R.string.fz_title);
        note = Ui.add(content, Ui.muted(this, R.string.reading));
        frozen = Ui.card(content, R.string.fz_frozen);
        others = Ui.card(content, R.string.apps);
        Ui.link(Ui.panel(content), getString(R.string.fz_hail), getString(R.string.fz_hail_info),
                () -> ToolsActivity.openApp(this, BundledApp.HAIL));
    }

    @Override protected void onResume() { super.onResume(); refresh(); }

    private void refresh() {
        if (writing) return;
        // The battery page already leaves out apps the phone needs: keyboard, SMS app, VPN, device admins.
        BatteryGuard.list(this, usable -> Shell.background(this::frozenApps, off -> {
            if (isDestroyed() || writing) return;
            note.setText(usable == null ? R.string.battery_unreadable : R.string.fz_info);
            clear(frozen);
            clear(others);
            if (usable == null) return;
            Set<String> names = new HashSet<>();
            for (App a : off) {
                String label = a.label;
                names.add(a.pkg);
                LinearLayout row = Ui.row(frozen, label, null);
                Ui.rowButton(row, label, R.string.fz_thaw, () -> set(a.pkg, label, false, false));
                Ui.rowButton(row, label, R.string.open, () -> set(a.pkg, label, false, true));
            }
            if (frozen.getChildCount() == 1) Ui.add(frozen, Ui.muted(this, R.string.fz_none));
            for (BatteryGuard.App x : usable)
                // The two lists are read one after the other, so an app can be on both.
                if (!x.critical && !names.contains(x.pkg)) Ui.rowButton(Ui.row(others, x.label, null), x.label, R.string.fz_freeze, () -> confirm(x));
        }));
    }

    /** The title stays. */
    private static void clear(LinearLayout card) { card.removeViews(1, card.getChildCount() - 1); }

    private record App(String pkg, String label) { }

    /** Background thread: labels come from the APKs, which is slow. */
    private List<App> frozenApps() {
        List<App> l = new ArrayList<>();
        for (ApplicationInfo a : getPackageManager().getInstalledApplications(0))
            if (!a.enabled && (a.flags & ApplicationInfo.FLAG_SYSTEM) == 0 && BatteryRules.valid(a.packageName))
                l.add(new App(a.packageName, a.loadLabel(getPackageManager()).toString()));
        Collator names = Collator.getInstance();
        l.sort((a, b) -> names.compare(a.label, b.label));
        return l;
    }

    private void confirm(BatteryGuard.App x) {
        int warning = BatteryRules.warning(x.pkg, x.label, x.alarm, x.listener);
        new AlertDialog.Builder(this).setTitle(getString(R.string.fz_confirm, x.label))
                .setMessage((warning == 0 ? "" : getString(warning) + "\n\n") + getString(R.string.fz_confirm_info))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.fz_freeze, (d, i) -> set(x.pkg, x.label, true, false)).show();
    }

    private void set(String pkg, String label, boolean freeze, boolean open) {
        if (writing) return;
        writing = true;
        Shell.run((freeze ? "pm disable-user --user 0 " : "pm enable --user 0 ") + pkg, output -> {
            writing = false;
            if (isDestroyed()) return;
            if (isFrozen(pkg) != freeze) toast(R.string.change_failed_named, label);
            else if (open) {
                Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
                if (i == null) toast(R.string.open_failed, label); else open(i);
            }
            refresh();
        });
    }

    private boolean isFrozen(String pkg) {
        try { return !getPackageManager().getApplicationInfo(pkg, 0).enabled; }
        catch (PackageManager.NameNotFoundException e) { return false; }
    }
}
