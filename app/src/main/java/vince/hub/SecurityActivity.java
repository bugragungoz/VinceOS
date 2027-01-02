package vince.hub;

import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.app.admin.DevicePolicyManager;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.Date;
import java.util.EnumMap;
import java.util.Map;
import java.util.stream.Collectors;

/** Security check and switches. */
public class SecurityActivity extends PageActivity {
    private final Map<SecurityRules.Toggle, Switch> toggles = new EnumMap<>(SecurityRules.Toggle.class);
    private LinearLayout checks;
    private TextView summary;
    private Button all;
    /** What the antivirus does right now; null if the page does not show it. */
    private TextView scan;
    private int problems;
    private boolean writing;
    /** Null without a signed list in the ROM. */
    private SystemFiles.State files;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout content = page(R.string.sec_title), card = Ui.card(content, R.string.sec_check);
        summary = Ui.add(card, Ui.muted(this, R.string.sec_checking));
        checks = Ui.column(this);
        card.addView(checks);
        all = Ui.add(card, Ui.button(this, R.string.sec_all, this::checkAll));
        all.setEnabled(false);

        card = Ui.card(content, R.string.sec_protection);
        for (SecurityRules.Toggle t : SecurityRules.Toggle.values()) {
            Switch s = Ui.toggle(Ui.row(card, getString(t.label), getString(t.info)), getString(t.label), on -> change(t, on));
            s.setEnabled(false);
            toggles.put(t, s);
        }
        option(card, SecurityJob.WIFI, R.string.sec_wifi, R.string.sec_wifi_info);
        option(card, SecurityJob.BLUETOOTH, R.string.sec_bluetooth, R.string.sec_bluetooth_info);
    }

    private boolean visible, scanning;
    private final Runnable again = this::refresh;

    @Override protected void onResume() { super.onResume(); visible = true; MalwareScan.listener = this::scanChanged; refresh(); }

    @Override protected void onPause() { visible = false; MalwareScan.listener = null; summary.removeCallbacks(again); super.onPause(); }

    private void option(LinearLayout card, String key, int label, int info) {
        Switch s = Ui.toggle(Ui.row(card, getString(label), getString(info)), getString(label), on -> {
            SecurityJob.set(this, key, on);
        });
        s.setChecked(SecurityJob.prefs(this).getBoolean(key, false));
    }

    private void refresh() {
        Shell.background(() -> new Object[]{SecurityScan.run(this), SystemFiles.state(this)}, read -> {
            SecurityScan s = (SecurityScan) read[0];
            files = (SystemFiles.State) read[1];
            if (writing || isDestroyed()) return;
            // A page that was left before the answer came has shown nothing.
            if (s != null && visible) SecurityJob.seen(this, s);
            toggles.forEach((t, v) -> { v.setEnabled(s != null); v.setChecked(s != null && s.table.on.contains(t)); });
            showChecks(s);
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
        scan = null;
        scanning = MalwareScan.running;
        all.setEnabled(!scanning && !SystemFiles.running());
        if (!getSystemService(KeyguardManager.class).isDeviceSecure())
            problem(R.string.sec_no_lock, getString(R.string.sec_no_lock_info), R.string.sec_set_lock, new Intent(DevicePolicyManager.ACTION_SET_NEW_PASSWORD));
        long age = SecurityRules.patchAge(Build.VERSION.SECURITY_PATCH, LocalDate.now());
        if (age < 0 || age > 180) problem(R.string.sec_old_patch, getString(R.string.sec_old_patch_info, Build.VERSION.SECURITY_PATCH), 0, null);
        PackageInfo w = WebView.getCurrentWebViewPackage();
        String version = w == null ? null : w.versionName;
        long behind = SecurityRules.webViewAge(version, LocalDate.now());
        // LineageOS brings a new one about once a month.
        if (behind < 0) problem(R.string.sec_webview, getString(R.string.sec_webview_unknown), 0, null);
        else if (behind >= 8) problem(R.string.sec_webview_old, getString(R.string.sec_webview_old_info, version, behind), 0, null);
        if (!scanning && !MalwareScan.hits(this).isEmpty())
            problem(R.string.av_warning, MalwareScan.hits(this).stream().limit(3).map(h -> h.name).collect(Collectors.joining("\n")), R.string.open, new Intent(this, AntivirusActivity.class));
        if (s == null) {
            antivirus();
            summary.setText(R.string.sec_no_shizuku);
            return;
        }
        if (!s.table.enforcing) problem(R.string.sec_selinux, getString(R.string.sec_selinux_info), 0, null);
        if (!s.table.playProtect) problem(R.string.sec_play_protect, getString(R.string.sec_play_protect_info), R.string.open,
                new Intent("com.google.android.gms.settings.VERIFY_APPS_SETTINGS").setPackage("com.google.android.gms"));
        if (s.certificates != null && !s.certificates.isEmpty()) problem(R.string.sec_certificates,
                getString(R.string.sec_certificates_found, s.certificates.size(), SecurityRules.names(s.certificates.values())),
                R.string.open, new Intent("com.android.settings.TRUSTED_CREDENTIALS_USER"));
        if (s.table.proxy != null) {
            problems++;
            // Android has no page for this one.
            Ui.rowButton(Ui.row(checks, getString(R.string.sec_proxy), getString(R.string.sec_proxy_info, s.table.proxy)), getString(R.string.sec_proxy), R.string.remove, this::removeProxy);
        }
        if (s.networkProxy != null) problem(R.string.sec_network_proxy, getString(R.string.sec_network_proxy_info, s.networkProxy), R.string.open, new Intent(Settings.ACTION_WIFI_SETTINGS));
        if (s.table.adbWifi) problem(R.string.sec_adb_wifi, getString(R.string.sec_adb_wifi_info), R.string.open, new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
        if (s.table.adb) problem(R.string.sec_adb, getString(R.string.sec_adb_info), R.string.open, new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
        for (SecurityScan.App a : s.apps) if (a.risk() == SecurityRules.DANGER) danger(a);
        if (files != null && files.bad() && !SystemFiles.running()) {
            problems++;
            Ui.rowButton(Ui.row(checks, getString(R.string.sf_bad), SystemFiles.summary(this, files)), getString(R.string.sf_title), R.string.details, this::showFiles);
            if (visible) SystemFiles.seen(this, files);
        }
        summary.setText(problems == 0 ? getString(R.string.sec_fine) : getResources().getQuantityString(R.plurals.sec_problems, problems, problems));
        boolean busy = SystemFiles.running();
        if (files != null && (busy || !files.bad())) {
            String info = busy ? getString(R.string.sf_running) : files.time() == 0 ? getString(R.string.sf_never)
                    : getString(R.string.sf_fine, files.count(), DateFormat.getMediumDateFormat(this).format(new Date(files.time())))
                    + (files.google() == 0 ? "" : " " + getString(R.string.sf_google, files.google()));
            LinearLayout row = Ui.row(checks, getString(R.string.sf_title), info);
            if (!busy) Ui.rowButton(row, getString(R.string.sf_title), R.string.sf_check, this::checkFiles);
            // The weekly check may have started it, so ask again instead of waiting for a result.
            else if (visible) { summary.removeCallbacks(again); summary.postDelayed(again, 3000); }
        }
        antivirus();
        if (s.table.dns != null) Ui.rowButton(Ui.row(checks, getString(R.string.sec_dns), SecurityJob.dns(this, s.table.dns)), getString(R.string.sec_dns), R.string.open,
                () -> open(new Intent(Settings.ACTION_WIRELESS_SETTINGS)));
        Ui.row(checks, getString(R.string.sec_bootloader), getString(R.string.sec_bootloader_info));
    }

    /** Found malware is listed with the problems. */
    private void antivirus() {
        if (!scanning && !MalwareScan.hits(this).isEmpty()) return;
        LinearLayout row = Ui.row(checks, getString(R.string.av_title), AntivirusActivity.state(this));
        scan = (TextView) ((LinearLayout) row.getChildAt(0)).getChildAt(1);
        Ui.rowButton(row, getString(R.string.av_title), R.string.open, () -> open(new Intent(this, AntivirusActivity.class)));
    }

    private void scanChanged() {
        if (MalwareScan.running != scanning) {
            // At once: the scan reports several times before the page is read anew.
            scanning = MalwareScan.running;
            refresh();
        }
        else if (scan != null) scan.setText(AntivirusActivity.state(this));
    }

    /** One after the other: both read a lot. */
    private void checkAll() {
        all.setEnabled(false);
        // Not the page: it may be closed before the files are compared.
        android.content.Context c = getApplicationContext();
        checkFiles(() -> MalwareScan.startAll(c));
    }

    private void problem(int title, String info, int button, Intent target) {
        problems++;
        LinearLayout row = Ui.row(checks, getString(title), info);
        if (button != 0) Ui.rowButton(row, getString(title), button, () -> open(target));
    }

    private void removeProxy() {
        Shell.run(SecurityRules.REMOVE_PROXY + SecurityRules.READ, output -> {
            if (isDestroyed()) return;
            SecurityRules.Table now = SecurityRules.parse(output);
            if (now == null || now.proxy != null) toast(R.string.change_failed_named, getString(R.string.sec_proxy));
            refresh();
        });
    }

    private void showFiles() {
        new AlertDialog.Builder(this).setTitle(R.string.sf_title).setMessage(getString(R.string.sf_info) + (files.found().isEmpty() ? "" : "\n\n" + files.found()))
                .setNegativeButton(R.string.sf_check, (d, w) -> checkFiles()).setPositiveButton(R.string.ok, null).show();
    }

    private void checkFiles() { checkFiles(() -> {}); }

    private void checkFiles(Runnable then) {
        android.content.Context c = getApplicationContext();
        // A ROM without a list, or a check that already runs: go on at once.
        if (files == null || !SystemFiles.check(c, s -> {
            if (s == null) { if (!isDestroyed()) toast(R.string.sf_failed); }
            else if (!visible) SystemFiles.tell(c, s);
            then.run();
            if (visible) refresh();
        })) then.run();
        refresh();
    }

    /** The fraud guard and the permission manager list what every app may do; here only what looks like malware. */
    private void danger(SecurityScan.App a) {
        problems++;
        StringBuilder powers = new StringBuilder();
        for (SecurityRules.Power p : a.powers) powers.append(powers.length() == 0 ? "" : ", ").append(getString(SecurityScan.label(p)));
        if (!a.fromStore) powers.append("\n").append(getString(R.string.sec_not_store));
        Ui.rowButton(Ui.row(checks, getString(R.string.sec_danger, a.label), powers), a.label, R.string.details, () -> details(a));
    }

    private void details(SecurityScan.App a) {
        Intent page = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", a.pkg, null));
        new AlertDialog.Builder(this).setTitle(a.label).setMessage(a.powers.contains(SecurityRules.Power.SYSTEM_KEY) ? R.string.sec_system_key_info : R.string.sec_danger_info)
                .setNegativeButton(R.string.cancel, null).setPositiveButton(R.string.open, (d, w) -> open(page)).show();
    }
}
