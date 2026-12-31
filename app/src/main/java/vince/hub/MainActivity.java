package vince.hub;

import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import rikka.shizuku.Shizuku;

/** Power mode and the way to every other page. */
public class MainActivity extends PageActivity {
    private final Handler clock = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        // The next read is queued only after this one ends, so a stuck command cannot fill the queue.
        @Override public void run() {
            refreshReadings(() -> {
                clock.removeCallbacks(this);
                if (resumed) clock.postDelayed(this, 2000);
            });
        }
    };
    private final Shizuku.OnRequestPermissionResultListener onPermission = (code, result) -> {
        if (result == PackageManager.PERMISSION_GRANTED) VinceApp.restoreAll(getApplicationContext());
        refreshAll();
    };
    private final Shizuku.OnBinderReceivedListener onShizuku = this::refreshAll;
    private final Shizuku.OnBinderDeadListener onShizukuGone = this::refreshAll;

    private TextView access, readings, watcherStatus;
    private Button accessButton;
    private final Button[] modes = new Button[PowerMode.values().length];
    private Switch swipe;
    private boolean resumed;
    /** Shown until the first steps are done. */
    private LinearLayout setup;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout content = page(R.string.app_name);
        access = Ui.add(content, Ui.muted(this, 0));
        accessButton = Ui.add(content, Ui.button(this, 0, this::requestAccess));
        accessButton.setVisibility(View.GONE);

        setup = Ui.panel(content);
        link(setup, R.drawable.ic_checklist, 1, R.string.st_title, R.string.st_info, SetupActivity.class);

        LinearLayout card = Ui.card(content, R.string.power_mode), row = new LinearLayout(this);
        // Otherwise a button with smaller text hangs lower than the others.
        row.setBaselineAligned(false);
        for (PowerMode m : PowerMode.values()) {
            Button button = Ui.button(this, m.label, () -> setMode(m));
            button.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
            // Not setSingleLine: it lets the text scroll sideways, and then Android does not shrink it.
            button.setMaxLines(1);
            // With large text the longest name would be cut off.
            button.setAutoSizeTextTypeUniformWithConfiguration(Ui.dp(this, 9), Math.max(Ui.dp(this, 10), Math.round(button.getTextSize())), 1, TypedValue.COMPLEX_UNIT_PX);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1);
            if (m.ordinal() > 0) p.setMarginStart(Ui.dp(this, 2));
            row.addView(button, p);
            modes[m.ordinal()] = button;
        }
        Ui.connect(modes);
        Ui.add(card, row);
        readings = Ui.add(card, Ui.muted(this, 0));

        card = Ui.card(content, R.string.security);
        link(card, R.drawable.ic_security, 1, R.string.sec_title, R.string.sec_title_info, SecurityActivity.class);
        link(card, R.drawable.ic_antivirus, 1, R.string.av_title, R.string.av_link, AntivirusActivity.class);
        link(card, R.drawable.ic_guard, 1, R.string.guard_title, R.string.guard_link, GuardActivity.class);
        link(card, R.drawable.ic_internet, 1, R.string.net_title, R.string.net_link, InternetActivity.class);
        link(card, R.drawable.ic_permissions, 1, R.string.pm_title, R.string.pm_link, AppAccessActivity.class);
        link(card, R.drawable.ic_calls, 1, R.string.cn_title, R.string.cn_link, CallAppsActivity.class);
        link(card, R.drawable.ic_lock, 1, R.string.app_lock, R.string.lock_link, LockSettingsActivity.class);
        link(card, R.drawable.ic_filter, 1, R.string.call_filter, R.string.calls_info, CallFilterActivity.class);
        Ui.icon(Ui.link(card, getString(R.string.sec_permissions), getString(R.string.sec_permissions_info), this::openPrivacyDashboard), R.drawable.ic_usage, 1);

        card = Ui.card(content, R.string.battery);
        link(card, R.drawable.ic_battery, 3, R.string.battery_protection, R.string.battery_link, BatteryActivity.class);
        Ui.icon(Ui.link(card, getString(R.string.charge_info), getString(R.string.charge_link), () -> ChargeDialog.show(this)), R.drawable.ic_bolt, 3);

        card = Ui.card(content, R.string.phone);
        row = Ui.row(card, getString(R.string.swipe), getString(R.string.swipe_info));
        Ui.icon(row, R.drawable.ic_screenshot, 2);
        swipe = Ui.toggle(row, getString(R.string.swipe), this::setSwipe);
        link(card, R.drawable.ic_freeze, 2, R.string.fz_title, R.string.fz_link, FreezeActivity.class);
        Ui.icon(Ui.link(card, getString(R.string.vibration), getString(R.string.vibration_info), () -> Vibration.show(this)), R.drawable.ic_vibration, 2);
        link(card, R.drawable.ic_tune, 2, R.string.hidden_features, R.string.hf_link, HiddenFeaturesActivity.class);
        link(card, R.drawable.ic_parts, 2, R.string.parts, R.string.parts_link, SystemPartsActivity.class);
        link(card, R.drawable.ic_apps, 2, R.string.tools, R.string.tools_info, ToolsActivity.class);
        link(card, R.drawable.ic_backup, 2, R.string.bk_title, R.string.bk_link, BackupActivity.class);
        link(card, R.drawable.ic_bug_report, 2, R.string.rp_title, R.string.rp_link, ReportActivity.class);
        watcherStatus = Ui.add(card, Ui.muted(this, 0));

        Shizuku.addRequestPermissionResultListener(onPermission);
        Shizuku.addBinderReceivedListener(onShizuku);
        Shizuku.addBinderDeadListener(onShizukuGone);
    }

    private void link(LinearLayout card, int symbol, int kind, int title, int info, Class<?> screen) {
        Ui.icon(Ui.link(card, getString(title), getString(info), () -> startActivity(new Intent(this, screen))), symbol, kind);
    }

    @Override protected void onDestroy() {
        Shizuku.removeRequestPermissionResultListener(onPermission);
        Shizuku.removeBinderReceivedListener(onShizuku);
        Shizuku.removeBinderDeadListener(onShizukuGone);
        super.onDestroy();
    }

    @Override protected void onResume() {
        super.onResume();
        StatusWidget.refresh(this);
        Shell.recheckRoot();
        ChargeJob.startNow(this);
        refreshAll();
        resumed = true;
        clock.removeCallbacks(tick);
        clock.post(tick);
    }

    @Override protected void onPause() {
        resumed = false;
        clock.removeCallbacks(tick);
        super.onPause();
    }

    private void refreshAll() {
        runOnUiThread(() -> Shell.background(Shell::access, level -> {
            if (isDestroyed()) return;
            boolean running = Shell.shizukuRunning(), installed = BundledApp.SHIZUKU.installed(this) != null, granted = level != Shell.NONE;
            access.setText(level == Shell.ROOT ? R.string.access_root
                    : level == Shell.SHIZUKU ? R.string.access_shizuku
                    : running ? R.string.access_denied
                    : installed ? R.string.access_not_started : R.string.access_not_installed);
            accessButton.setText(running ? R.string.allow : installed ? R.string.open_shizuku : R.string.install_shizuku);
            accessButton.setVisibility(granted ? View.GONE : View.VISIBLE);
            showSetup();
            for (Button m : modes) m.setEnabled(granted);
            refreshWatcher();
        }));
    }

    private void showSetup() {
        int done = SetupActivity.progress(this);
        setup.setVisibility(done < 0 ? View.GONE : View.VISIBLE);
        // The row holds the symbol and the two texts.
        if (done >= 0) ((TextView) ((LinearLayout) ((LinearLayout) setup.getChildAt(1)).getChildAt(1)).getChildAt(1))
                .setText(getString(R.string.st_progress, done, SetupActivity.Step.values().length));
    }

    private void refreshWatcher() {
        swipe.setChecked(WatcherClient.swipe(this));
        swipe.setEnabled(Shell.shizukuGranted() || swipe.isChecked());
        Shell.background(() -> WatcherClient.problem(this), s -> {
            watcherStatus.setText(s);
            watcherStatus.setVisibility(s == null ? View.GONE : View.VISIBLE);
        });
    }

    private void setSwipe(boolean on) {
        WatcherClient.setSwipe(this, on);
        clock.postDelayed(this::refreshWatcher, 2500);
    }

    private void requestAccess() {
        if (Shell.shizukuRunning() && !Shizuku.shouldShowRequestPermissionRationale()) Shizuku.requestPermission(1);
        else ToolsActivity.openApp(this, BundledApp.SHIZUKU);
    }

    /** Android opens this page only for system apps and the shell. */
    private void openPrivacyDashboard() {
        Shell.run("am start -a android.intent.action.REVIEW_PERMISSION_USAGE", output -> {
            if (output == null) toast(R.string.shizuku_no_access); else if (output.contains("Error") || output.contains("Exception")) toast(R.string.page_failed);
        });
    }

    private void setMode(PowerMode m) {
        m.apply(this, done -> {
            if (!done) toast(R.string.power_failed, getString(m.label));
            refreshReadings(() -> { });
        });
    }

    private void refreshReadings(Runnable then) {
        Shell.run(PowerMode.READ, output -> {
            then.run();
            int[] f = PowerMode.frequencies(output);
            PowerMode current = PowerMode.parse(output);
            for (PowerMode m : PowerMode.values()) Ui.select(modes[m.ordinal()], m == current);
            Intent i = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            String battery = i == null ? "" : getString(R.string.battery_reading,
                    i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0), i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f);
            readings.setText(f == null ? battery
                    : getString(R.string.cpu_reading, f[2] / 1000, f[0] / 1000, f[1] / 1000) + "\n" + battery);
        });
    }
}
