package vince.hub;

import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.LinearLayout;

import java.text.Collator;
import java.util.ArrayList;
import java.util.List;

/** Chooses the app for AppAccessDetailActivity. */
public class AppAccessActivity extends PageActivity {
    private static final String SYSTEM = "system";
    private LinearLayout list;
    private boolean system;

    private static final class App { String pkg, label; int asked, granted; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        system = b != null && b.getBoolean(SYSTEM);
        LinearLayout content = page(R.string.pm_title);
        Ui.add(content, Ui.muted(this, R.string.pm_info));
        LinearLayout card = Ui.card(content, R.string.apps);
        Ui.toggle(Ui.row(card, getString(R.string.pm_system), getString(R.string.pm_system_info)), getString(R.string.pm_system),
                on -> { system = on; refresh(); }).setChecked(system);
        list = Ui.column(this);
        card.addView(list);
    }

    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putBoolean(SYSTEM, system); }

    @Override protected void onResume() { super.onResume(); refresh(); }

    private void refresh() {
        boolean all = system;
        Shell.background(() -> load(all), l -> {
            if (isDestroyed() || all != system) return;
            list.removeAllViews();
            for (App a : l)
                Ui.link(list, a.label, getString(R.string.pm_count, a.granted, a.asked),
                        () -> startActivity(new Intent(this, AppAccessDetailActivity.class).putExtra(AppAccessDetailActivity.PACKAGE, a.pkg)));
        });
    }

    private List<App> load(boolean all) {
        PackageManager m = getPackageManager();
        List<App> l = new ArrayList<>();
        for (PackageInfo p : m.getInstalledPackages(PackageManager.GET_PERMISSIONS)) {
            if (p.applicationInfo == null || p.packageName.equals(getPackageName())
                    || !all && (p.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0) continue;
            App a = new App();
            for (AppAccessDetailActivity.Permission x : AppAccessDetailActivity.permissions(m, p)) { a.asked++; if (x.granted) a.granted++; }
            // System parts without any dangerous permission only make the list longer.
            if (all && a.asked == 0) continue;
            a.pkg = p.packageName;
            a.label = p.applicationInfo.loadLabel(m).toString();
            l.add(a);
        }
        Collator names = Collator.getInstance();
        l.sort((a, b) -> names.compare(a.label, b.label));
        return l;
    }
}
