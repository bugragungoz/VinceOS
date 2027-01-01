package vince.hub;

import android.Manifest;
import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.PermissionInfo;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** One app's permissions: allow, deny, or allow but give empty data. */
public class AppAccessDetailActivity extends PageActivity {
    static final String PACKAGE = "package";

    static final class Permission { String name, op, label, description; boolean granted; }

    /** Access without a permission dialog: {op, label, permission the app must ask for or null}. */
    private static final Object[][] SPECIAL = {
            {"READ_CLIPBOARD", R.string.pm_clipboard, null},
            {"SYSTEM_ALERT_WINDOW", R.string.power_overlay, Manifest.permission.SYSTEM_ALERT_WINDOW},
            {"REQUEST_INSTALL_PACKAGES", R.string.power_install, Manifest.permission.REQUEST_INSTALL_PACKAGES},
            {"GET_USAGE_STATS", R.string.pm_usage, Manifest.permission.PACKAGE_USAGE_STATS},
            {"MANAGE_EXTERNAL_STORAGE", R.string.pm_files, Manifest.permission.MANAGE_EXTERNAL_STORAGE},
            {"WRITE_SETTINGS", R.string.pm_settings, Manifest.permission.WRITE_SETTINGS},
            {"WAKE_LOCK", R.string.pm_awake, Manifest.permission.WAKE_LOCK},
    };
    /** Off unless the user allowed it; the rest are on by default. */
    private static final List<String> OFF_BY_DEFAULT = List.of("SYSTEM_ALERT_WINDOW", "REQUEST_INSTALL_PACKAGES", "GET_USAGE_STATS",
            "MANAGE_EXTERNAL_STORAGE", "WRITE_SETTINGS");

    private String pkg;
    private LinearLayout permissions, special;

    /** Runtime permissions that Android tracks, in the order of the app's manifest. */
    static List<Permission> permissions(PackageManager m, PackageInfo p) {
        List<Permission> l = new ArrayList<>();
        if (p.requestedPermissions == null) return l;
        for (int i = 0; i < p.requestedPermissions.length; i++) {
            String op = AppOpsManager.permissionToOp(p.requestedPermissions[i]);
            if (op == null) continue;
            try {
                PermissionInfo info = m.getPermissionInfo(p.requestedPermissions[i], 0);
                if (info.getProtection() != PermissionInfo.PROTECTION_DANGEROUS) continue;
                Permission x = new Permission();
                x.name = info.name;
                x.op = AppAccess.opName(op);
                x.label = info.loadLabel(m).toString();
                x.granted = (p.requestedPermissionsFlags[i] & PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0;
                l.add(x);
            } catch (PackageManager.NameNotFoundException ignored) { }
        }
        return l;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        pkg = getIntent().getStringExtra(PACKAGE);
        String label;
        boolean system;
        try {
            ApplicationInfo a = getPackageManager().getApplicationInfo(String.valueOf(pkg), 0);
            label = a.loadLabel(getPackageManager()).toString();
            system = (a.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
        } catch (PackageManager.NameNotFoundException e) { finish(); return; }
        LinearLayout content = page(R.string.pm_title);
        Ui.add(content, Ui.text(this, label, 20, R.color.text, true));
        if (BatteryRules.warning(pkg, label, false, false) == R.string.warn_bank) Ui.add(content, Ui.muted(this, R.string.pm_bank));
        if (system) Ui.add(content, Ui.muted(this, R.string.pm_system_warning));
        permissions = Ui.card(content, R.string.pm_permissions);
        special = Ui.card(content, R.string.pm_special);
        Ui.add(content, Ui.button(this, R.string.pm_android, () -> open(
                new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null)))));
    }

    @Override protected void onResume() { super.onResume(); if (permissions != null) refresh(); }

    private void refresh() { Shell.run("cmd appops get " + pkg + "; echo @end", this::show); }

    private void show(String output) {
        if (isDestroyed()) return;
        // The first child of a card is its title.
        permissions.removeViews(1, permissions.getChildCount() - 1);
        special.removeViews(1, special.getChildCount() - 1);
        if (output == null || !output.contains("@end")) { Ui.add(permissions, Ui.muted(this, R.string.shizuku_not_running)); return; }
        PackageManager m = getPackageManager();
        PackageInfo p;
        try { p = m.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS); } catch (PackageManager.NameNotFoundException e) { finish(); return; }
        Map<String, AppAccess.Op> ops = AppAccess.parse(output);
        List<String> asked = p.requestedPermissions == null ? List.of() : Arrays.asList(p.requestedPermissions);
        boolean backgroundLocation = m.checkPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION, pkg) == PackageManager.PERMISSION_GRANTED;
        for (Permission x : permissions(m, p)) {
            AppAccess.Op op = ops.get(x.op);
            int state = !x.granted ? AppAccess.DENY : op != null && op.ignored() ? AppAccess.EMPTY : AppAccess.ALLOW;
            row(permissions, x.label, state, op, () -> choosePermission(x, state, backgroundLocation && x.op.endsWith("_LOCATION")));
        }
        if (permissions.getChildCount() == 1) Ui.add(permissions, Ui.muted(this, R.string.pm_none));
        for (Object[] s : SPECIAL) {
            if (s[2] != null && !asked.contains((String) s[2])) continue;
            AppAccess.Op op = ops.get((String) s[0]);
            boolean allowed = op == null || op.mode.equals("default") ? !OFF_BY_DEFAULT.contains((String) s[0]) : !op.ignored();
            row(special, getString((int) s[1]), allowed ? AppAccess.ALLOW : AppAccess.DENY, op,
                    () -> {
                        Guard g = Guard.ofOp((String) s[0]);
                        Context c = getApplicationContext();
                        boolean before = g != null && WatcherClient.allowed(c, g).contains(pkg);
                        if (g != null) WatcherClient.allow(c, g, pkg, !allowed);
                        Shell.run(AppAccess.specialCommand(pkg, (String) s[0], !allowed) + "echo @done", result -> {
                            // Nothing changed, so the guard must not leave the app a way in.
                            if (failed(result) && g != null && !allowed) WatcherClient.allow(c, g, pkg, before);
                            applied(result);
                        });
                    });
        }
    }

    private void row(LinearLayout card, String label, int state, AppAccess.Op op, Runnable action) {
        StringBuilder info = new StringBuilder(getString(state == AppAccess.ALLOW ? R.string.pm_allowed
                : state == AppAccess.EMPTY ? R.string.pm_empty : R.string.pm_denied));
        if (op != null && op.used != null) info.append("\n").append(getString(R.string.pm_used, age(op.used)));
        if (op != null && op.blocked != null) info.append("\n").append(getString(R.string.pm_blocked, age(op.blocked)));
        Ui.rowButton(Ui.row(card, label, info), label, R.string.change, action);
    }

    /** "3h" in the phone's language. */
    private String age(String s) {
        int unit = switch (s.charAt(s.length() - 1)) {
            case 'd' -> R.string.unit_days;
            case 'h' -> R.string.unit_hours;
            case 'm' -> R.string.unit_minutes;
            case 's' -> R.string.unit_seconds;
            default -> 0;
        };
        return unit == 0 ? s : getString(unit, s.substring(0, s.length() - 1));
    }

    private void choosePermission(Permission x, int state, boolean background) {
        String[] items = {getString(R.string.pm_allow), getString(R.string.pm_give_empty), getString(R.string.pm_deny)};
        new AlertDialog.Builder(this).setTitle(x.label).setSingleChoiceItems(items, state, (d, i) -> {
            d.dismiss();
            if (i == state) return;
            String command = AppAccess.permissionCommand(pkg, x.name, x.op, i, background);
            if (SmsRules.READING.contains(x.name)) applySms(command, i != AppAccess.DENY); else apply(command);
        }).setNegativeButton(R.string.cancel, null).show();
    }

    /** The fraud guard must let the change happen. Afterwards the app stays on its list only if it can still read SMS. */
    private void applySms(String command, boolean gives) {
        Context c = getApplicationContext();
        boolean before = WatcherClient.allowed(c, Guard.SMS).contains(pkg);
        if (gives) WatcherClient.allow(c, Guard.SMS, pkg, true);
        Shell.run(command + "cmd appops get " + pkg + "; echo @done", output -> {
            boolean reads = before;
            if (output != null) try {
                PackageInfo p = c.getPackageManager().getPackageInfo(pkg, PackageManager.GET_PERMISSIONS);
                reads = SmsRules.reads(GuardActivity.granted(p), AppAccess.parse(output));
            } catch (PackageManager.NameNotFoundException e) { reads = false; }
            WatcherClient.allow(c, Guard.SMS, pkg, reads);
            applied(output);
        });
    }

    /** The page shows what the phone reports afterwards. */
    private void apply(String command) {
        Shell.run(command + "echo @done", this::applied);
    }

    private void applied(String output) {
        // Also after the page was left: the user should know that nothing changed.
        if (output == null) { toast(R.string.shizuku_not_running); return; }
        if (failed(output)) toast(R.string.change_failed);
        if (!isDestroyed()) refresh();
    }

    private static boolean failed(String output) { return output == null || output.contains("Exception") || output.contains("Error"); }
}
