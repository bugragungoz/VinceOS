package vince.hub;

import android.Manifest;
import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.app.admin.DevicePolicyManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;

/** Security check, switches and app permissions on one page. */
public class SecurityActivity extends PageActivity {
    private final Map<SecurityRules.Toggle, Switch> toggles = new EnumMap<>(SecurityRules.Toggle.class);
    private LinearLayout checks, apps;
    private TextView summary, appsNote;
    private int problems;
    private boolean writing;

    private Switch watch;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout content = page(R.string.security), card = Ui.card(content, R.string.sec_check);
        summary = Ui.add(card, Ui.muted(this, R.string.sec_checking));
        checks = Ui.column(this);
        card.addView(checks);

        card = Ui.card(content, R.string.sec_protection);
        for (SecurityRules.Toggle t : SecurityRules.Toggle.values()) {
            Switch s = Ui.toggle(Ui.row(card, getString(t.label), getString(t.info)), getString(t.label), on -> change(t, on));
            s.setEnabled(false);
            toggles.put(t, s);
        }
        option(card, SecurityJob.WIFI, R.string.sec_wifi, R.string.sec_wifi_info);
        option(card, SecurityJob.BLUETOOTH, R.string.sec_bluetooth, R.string.sec_bluetooth_info);

        card = Ui.card(content, R.string.sec_apps);
        appsNote = Ui.add(card, Ui.muted(this, R.string.sec_checking));
        watch = option(card, SecurityJob.WATCH, R.string.sec_watch, R.string.sec_watch_info);
        apps = Ui.column(this);
        card.addView(apps);
        Ui.add(card, Ui.button(this, R.string.pm_title, () -> startActivity(new Intent(this, AppAccessActivity.class))));
        Ui.add(card, Ui.button(this, R.string.sec_permissions, () -> open(new Intent("android.intent.action.REVIEW_PERMISSION_USAGE"))));
        Ui.add(card, Ui.button(this, R.string.hf_block_internet, () -> startActivity(new Intent(this, HiddenFeaturesActivity.class))));
    }

    @Override protected void onResume() { super.onResume(); refresh(); }

    /** Without notifications the warning would be recorded as given but never shown. */
    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return;
        SecurityJob.set(this, SecurityJob.WATCH, false);
        watch.setChecked(false);
        toast(R.string.sec_watch_permission);
    }

    private Switch option(LinearLayout card, String key, int label, int info) {
        Switch s = Ui.toggle(Ui.row(card, getString(label), getString(info)), getString(label), on -> {
            if (on && key.equals(SecurityJob.WATCH) && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
            SecurityJob.set(this, key, on);
            if (on) refresh();
        });
        s.setChecked(SecurityJob.prefs(this).getBoolean(key, false));
        return s;
    }

    private void refresh() {
        Shell.background(() -> SecurityScan.run(this), s -> {
            if (writing || isDestroyed()) return;
            if (s != null) SecurityJob.seen(this, s);
            toggles.forEach((t, v) -> { v.setEnabled(s != null); v.setChecked(s != null && s.table.on.contains(t)); });
            showChecks(s);
            showApps(s);
        });
    }

    /** Writes the setting, then sets every switch to the real value on the phone. */
    private void change(SecurityRules.Toggle t, boolean on) {
        writing = true;
        for (Switch s : toggles.values()) s.setEnabled(false);
        Shell.run(t.writeCommand(on) + SecurityRules.READ, output -> {
            writing = false;
            if (isDestroyed()) return;
            SecurityRules.Table now = SecurityRules.parse(output);
            if (now == null || now.on.contains(t) != on) toast(R.string.change_failed_named, getString(t.label));
            refresh();
        });
    }

    private void showChecks(SecurityScan s) {
        checks.removeAllViews();
        problems = 0;
        if (!getSystemService(KeyguardManager.class).isDeviceSecure())
            problem(R.string.sec_no_lock, getString(R.string.sec_no_lock_info), R.string.sec_set_lock, new Intent(DevicePolicyManager.ACTION_SET_NEW_PASSWORD));
        long age = SecurityRules.patchAge(Build.VERSION.SECURITY_PATCH, LocalDate.now());
        if (age < 0 || age > 180) problem(R.string.sec_old_patch, getString(R.string.sec_old_patch_info, Build.VERSION.SECURITY_PATCH), 0, null);
        if (s == null) {
            summary.setText(R.string.sec_no_shizuku);
            return;
        }
        if (!s.table.enforcing) problem(R.string.sec_selinux, getString(R.string.sec_selinux_info), 0, null);
        if (!s.table.playProtect) problem(R.string.sec_play_protect, getString(R.string.sec_play_protect_info), R.string.open,
                new Intent("com.google.android.gms.settings.VERIFY_APPS_SETTINGS").setPackage("com.google.android.gms"));
        if (s.userCertificates > 0) problem(R.string.sec_certificates, getString(R.string.sec_certificates_found, s.userCertificates),
                R.string.open, new Intent("com.android.settings.TRUSTED_CREDENTIALS_USER"));
        if (s.table.adbWifi) problem(R.string.sec_adb_wifi, getString(R.string.sec_adb_wifi_info), R.string.open, new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
        if (s.table.adb) problem(R.string.sec_adb, getString(R.string.sec_adb_info), R.string.open, new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
        int risky = 0;
        for (SecurityScan.App a : s.apps) if (a.risk() == SecurityRules.DANGER) risky++;
        problems += risky;
        summary.setText(problems == 0 ? getString(R.string.sec_fine) : getResources().getQuantityString(R.plurals.sec_problems, problems, problems));
        Ui.row(checks, getString(R.string.sec_bootloader), getString(R.string.sec_bootloader_info));
    }

    private void problem(int title, String info, int button, Intent target) {
        problems++;
        LinearLayout row = Ui.row(checks, getString(title), info);
        if (button != 0) row.addView(Ui.button(this, button, () -> open(target)), Ui.end(this));
    }

    private void showApps(SecurityScan s) {
        apps.removeAllViews();
        appsNote.setText(s == null ? R.string.sec_no_shizuku : s.apps.isEmpty() ? R.string.sec_apps_none : R.string.sec_apps_info);
        if (s == null) return;
        for (SecurityScan.App a : s.apps) {
            StringBuilder powers = new StringBuilder();
            for (SecurityRules.Power p : a.powers) powers.append(powers.length() == 0 ? "" : ", ").append(getString(SecurityScan.label(p)));
            if (!a.fromStore) powers.append("\n").append(getString(R.string.sec_not_store));
            int risk = a.risk();
            String title = risk == SecurityRules.DANGER ? getString(R.string.sec_danger, a.label)
                    : risk == SecurityRules.CHECK ? getString(R.string.sec_look, a.label) : a.label;
            Ui.row(apps, title, powers).addView(Ui.button(this, R.string.details, () -> details(a)), Ui.end(this));
        }
    }

    private void details(SecurityScan.App a) {
        Intent page = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", a.pkg, null));
        if (a.risk() != SecurityRules.DANGER) { open(page); return; }
        new AlertDialog.Builder(this).setTitle(a.label).setMessage(a.powers.contains(SecurityRules.Power.SYSTEM_KEY) ? R.string.sec_system_key_info : R.string.sec_danger_info)
                .setNegativeButton(R.string.cancel, null).setPositiveButton(R.string.open, (d, w) -> open(page)).show();
    }

    private void open(Intent i) { if (!HiddenFeature.open(this, i)) toast(R.string.page_failed); }
}
