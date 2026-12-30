package vince.hub;

import android.Manifest;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Process;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** One switch per app: internet on or off. Uses the ROM's own network policy, so Settings shows the same state. */
public class InternetActivity extends PageActivity {
    /** Apps with the same user id share one switch, because Android blocks the id. */
    private static final class App { int uid; String label; boolean system, blocked; }

    private static final String SYSTEM = "system";
    private LinearLayout list;
    private TextView note;
    private boolean system;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        system = b != null && b.getBoolean(SYSTEM);
        LinearLayout content = page(R.string.net_title);
        note = Ui.add(content, Ui.muted(this, R.string.net_info));
        LinearLayout card = Ui.card(content, R.string.apps);
        Ui.toggle(Ui.row(card, getString(R.string.pm_system), getString(R.string.net_system_info)), getString(R.string.pm_system),
                on -> { system = on; refresh(); }).setChecked(system);
        list = Ui.column(this);
        card.addView(list);
        Ui.add(list, Ui.muted(this, R.string.reading));
    }

    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putBoolean(SYSTEM, system); }

    @Override protected void onResume() { super.onResume(); refresh(); }

    private void refresh() {
        boolean all = system;
        Shell.background(() -> load(all), l -> {
            if (isDestroyed() || all != system) return;
            note.setText(l == null ? R.string.shizuku_no_access : R.string.net_info);
            list.removeAllViews();
            if (l != null) for (App a : l) {
                Switch s = Ui.toggle(Ui.row(list, a.label, null), a.label, null);
                s.setChecked(!a.blocked);
                s.setOnClickListener(v -> change(a, s));
            }
        });
    }

    private void change(App a, Switch s) {
        boolean on = s.isChecked();
        s.setEnabled(false);
        Shell.background(() -> Shell.setInternet(a.uid, on), done -> {
            if (isDestroyed()) return;
            s.setEnabled(true);
            if (done) return;
            s.setChecked(!on);
            toast(R.string.change_failed_named, a.label);
        });
    }

    /** Blocked apps first. Null without shell access. */
    private List<App> load(boolean all) {
        int[] blocked = Shell.blockedUids();
        if (blocked == null) return null;
        Set<Integer> off = new java.util.HashSet<>();
        for (int u : blocked) off.add(u);
        PackageManager m = getPackageManager();
        Map<Integer, App> apps = new TreeMap<>();
        for (PackageInfo p : m.getInstalledPackages(PackageManager.GET_PERMISSIONS)) {
            ApplicationInfo i = p.applicationInfo;
            if (i == null || i.uid < Process.FIRST_APPLICATION_UID || p.packageName.equals(getPackageName())
                    || p.requestedPermissions == null || !Arrays.asList(p.requestedPermissions).contains(Manifest.permission.INTERNET)) continue;
            boolean part = (i.flags & ApplicationInfo.FLAG_SYSTEM) != 0 && m.getLaunchIntentForPackage(p.packageName) == null;
            String label = i.loadLabel(m).toString();
            App a = apps.get(i.uid);
            if (a == null) {
                a = new App();
                a.uid = i.uid;
                a.label = label;
                a.system = part;
                a.blocked = off.contains(i.uid);
                apps.put(i.uid, a);
            } else {
                if (!Arrays.asList(a.label.split(", ")).contains(label)) a.label += ", " + label;
                a.system &= part;
            }
        }
        List<App> l = new ArrayList<>();
        for (App a : apps.values()) if (all || !a.system || a.blocked) l.add(a);
        Collator names = Collator.getInstance();
        l.sort((x, y) -> x.blocked != y.blocked ? (x.blocked ? -1 : 1) : names.compare(x.label, y.label));
        return l;
    }
}
