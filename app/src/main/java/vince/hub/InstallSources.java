package vince.hub;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.widget.Toast;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Chooses which apps may install APKs; Android grants "install unknown apps" per app. */
final class InstallSources {
    private static final String OP = "REQUEST_INSTALL_PACKAGES";

    private InstallSources() {}

    private record App(String pkg, String label) { }

    static void show(Activity a) {
        // Labels come from the APKs, which is slow.
        Shell.background(() -> apps(a), l -> { if (!a.isDestroyed()) show(a, l); });
    }

    private static List<App> apps(Activity a) {
        PackageManager m = a.getPackageManager();
        List<App> l = new ArrayList<>();
        for (PackageInfo p : m.getInstalledPackages(PackageManager.GET_PERMISSIONS)) {
            if (p.applicationInfo == null) continue;
            boolean system = (p.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            if (!system && !p.packageName.equals(a.getPackageName()) && p.requestedPermissions != null
                    && Arrays.asList(p.requestedPermissions).contains(Manifest.permission.REQUEST_INSTALL_PACKAGES))
                l.add(new App(p.packageName, p.applicationInfo.loadLabel(m).toString()));
        }
        Collator names = Collator.getInstance();
        l.sort((x, y) -> names.compare(x.label, y.label));
        return l;
    }

    private static void show(Activity a, List<App> l) {
        StringBuilder command = new StringBuilder();
        for (App x : l) command.append(read(x.pkg));
        Shell.run(command.append("true").toString(), output -> {
            if (a.isDestroyed()) return;
            String[] s = output == null ? new String[0] : output.trim().split("\n");
            if (l.isEmpty() || s.length != l.size()) {
                Toast.makeText(a, l.isEmpty() ? R.string.sources_none : R.string.sources_unreadable, Toast.LENGTH_LONG).show();
                return;
            }
            boolean[] allowed = new boolean[s.length];
            CharSequence[] labels = new CharSequence[s.length];
            for (int i = 0; i < s.length; i++) { allowed[i] = s[i].equals("1"); labels[i] = l.get(i).label; }
            new AlertDialog.Builder(a).setTitle(R.string.sources_title)
                    .setMultiChoiceItems(labels, allowed, (d, i, on) -> {
                        String pkg = l.get(i).pkg;
                        // The fraud guard would take it back.
                        WatcherClient.allow(a.getApplicationContext(), Guard.INSTALL, pkg, on);
                        Shell.run("appops set " + pkg + " " + OP + (on ? " allow; " : " deny; ") + read(pkg), result -> {
                            if (result != null && result.trim().equals(on ? "1" : "0")) return;
                            allowed[i] = !on;
                            // Nothing changed, so the guard must not leave the app a way in.
                            if (on) WatcherClient.allow(a.getApplicationContext(), Guard.INSTALL, pkg, false);
                            ((AlertDialog) d).getListView().setItemChecked(i, !on);
                            Toast.makeText(a, R.string.change_failed, Toast.LENGTH_LONG).show();
                        });
                    })
                    .setPositiveButton(R.string.ok, null).show();
        });
    }

    private static String read(String pkg) {
        return "appops get " + pkg + " " + OP + " | grep -q ': allow' && echo 1 || echo 0; ";
    }
}
