package vince.hub;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.IntentFilter;
import android.content.pm.PackageInfo;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import rikka.shizuku.Shizuku;

public class MainActivity extends PageActivity {
    private static final String COMPILE_RESULT = "/data/local/tmp/vince-compile";

    private final Handler clock = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        // The next read is queued only after this one ends, so a stuck command cannot fill the queue.
        @Override public void run() { refreshReadings(() -> { 
            clock.removeCallbacks(this);
            if (resumed) clock.postDelayed(this, 2000);
        }); }
    };
    private final Shizuku.OnRequestPermissionResultListener onPermission = (code, result) -> {
        if (result == PackageManager.PERMISSION_GRANTED) VinceApp.restoreAll(getApplicationContext());
        refreshAll();
    };
    private final Shizuku.OnBinderReceivedListener onShizuku = this::refreshAll;
    private final Shizuku.OnBinderDeadListener onShizukuGone = this::refreshAll;

    private TextView access, readings, compileStatus, watcherStatus;
    private Button accessButton, compileButton, installSources, batteryButton, vibration;
    private final Button[] modes = new Button[PowerMode.values().length];
    private final TextView[] appInfo = new TextView[BundledApp.values().length];
    private final Button[] appButtons = new Button[BundledApp.values().length];
    private final Switch[] settings = new Switch[QuickSetting.values().length];
    private Switch swipe;
    /** Compilation continues on the phone, so this must survive a recreated screen. */
    private static boolean compiling;
    private boolean writing, resumed;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout content = page(R.string.app_name);

        LinearLayout card = Ui.card(content, R.string.access);
        access = Ui.add(card, Ui.muted(this, 0));
        accessButton = Ui.add(card, Ui.button(this, 0, this::requestAccess));

        card = Ui.card(content, R.string.power_mode);
        LinearLayout row = new LinearLayout(this);
        for (PowerMode m : PowerMode.values()) {
            Button button = Ui.button(this, m.label, () -> setMode(m));
            button.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
            button.setSingleLine(true);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1);
            if (m.ordinal() > 0) p.setMarginStart(Ui.dp(this, 8));
            row.addView(button, p);
            modes[m.ordinal()] = button;
        }
        Ui.add(card, row);
        readings = Ui.add(card, Ui.muted(this, 0));

        card = Ui.card(content, R.string.security);
        Ui.add(card, Ui.muted(this, R.string.security_info));
        Ui.add(card, Ui.button(this, R.string.open_security, () -> open(SecurityActivity.class)));

        card = Ui.card(content, R.string.quick_settings);
        for (QuickSetting q : QuickSetting.values())
            settings[q.ordinal()] = Ui.toggle(Ui.row(card, getString(q.label), getString(q.info)), getString(q.label), on -> change(q, on));
        installSources = Ui.add(card, Ui.button(this, R.string.install_sources, () -> InstallSources.show(this)));
        Ui.add(card, Ui.button(this, R.string.otp_title, () -> open(OtpActivity.class)));
        vibration = Ui.add(card, Ui.button(this, R.string.vibration, () -> Vibration.show(this)));
        Ui.add(card, Ui.button(this, R.string.hidden_features, () -> open(HiddenFeaturesActivity.class)));
        Ui.add(card, Ui.button(this, R.string.parts, () -> open(SystemPartsActivity.class)));

        card = Ui.card(content, R.string.screen_privacy);
        swipe = Ui.toggle(Ui.row(card, getString(R.string.swipe), getString(R.string.swipe_info)), getString(R.string.swipe), this::setSwipe);
        Ui.add(card, Ui.button(this, R.string.app_lock, () -> open(LockSettingsActivity.class)));
        watcherStatus = Ui.add(card, Ui.text(this, "", 14, R.color.muted, false));

        card = Ui.card(content, R.string.battery);
        batteryButton = Ui.add(card, Ui.button(this, R.string.battery_protection, () -> open(BatteryActivity.class)));
        Ui.add(card, Ui.button(this, R.string.charge_info, () -> ChargeDialog.show(this)));

        card = Ui.card(content, R.string.apps);
        for (BundledApp a : BundledApp.values()) {
            LinearLayout r = Ui.row(card, getString(a.label), "");
            appInfo[a.ordinal()] = (TextView) ((LinearLayout) r.getChildAt(0)).getChildAt(1);
            r.addView(appButtons[a.ordinal()] = Ui.button(this, 0, () -> openApp(a)), Ui.end(this));
        }

        card = Ui.card(content, R.string.calls);
        Ui.add(card, Ui.muted(this, R.string.calls_info));
        Ui.add(card, Ui.button(this, R.string.call_filter, () -> open(CallFilterActivity.class)));

        card = Ui.card(content, R.string.maintenance);
        compileStatus = Ui.add(card, Ui.muted(this, compiling ? R.string.compile_running : R.string.compile_info));
        compileButton = Ui.add(card, Ui.button(this, R.string.compile, this::confirmCompile));
        if (compiling) pollCompile(); else resumeCompile();

        Shizuku.addRequestPermissionResultListener(onPermission);
        Shizuku.addBinderReceivedListener(onShizuku);
        Shizuku.addBinderDeadListener(onShizukuGone);
    }

    @Override protected void onDestroy() {
        Shizuku.removeRequestPermissionResultListener(onPermission);
        Shizuku.removeBinderReceivedListener(onShizuku);
        Shizuku.removeBinderDeadListener(onShizukuGone);
        super.onDestroy();
    }

    @Override protected void onResume() {
        super.onResume();
        Shell.recheckRoot();
        ChargeJob.startNow(this);
        refreshAll();
        resumed = true;
        clock.removeCallbacks(tick);
        clock.post(tick);
        InstallReceiver.listener = this::refreshAll;
    }

    @Override protected void onPause() {
        resumed = false;
        clock.removeCallbacks(tick);
        InstallReceiver.listener = null;
        super.onPause();
    }

    private void open(Class<?> screen) { startActivity(new Intent(this, screen)); }

    private void refreshAll() {
        runOnUiThread(() -> {
            for (BundledApp a : BundledApp.values()) {
                PackageInfo p = a.installed(this);
                appInfo[a.ordinal()].setText(p == null ? getString(a.info) : getString(R.string.version, p.versionName));
                appButtons[a.ordinal()].setText(p == null ? R.string.install : R.string.open);
            }
            Shell.background(Shell::access, level -> {
                boolean running = Shell.shizukuRunning(), installed = BundledApp.SHIZUKU.installed(this) != null, granted = level != Shell.NONE;
                access.setText(level == Shell.ROOT ? R.string.access_root
                        : level == Shell.SHIZUKU ? R.string.access_shizuku
                        : running ? R.string.access_denied
                        : installed ? R.string.access_not_started : R.string.access_not_installed);
                accessButton.setText(running ? R.string.allow : installed ? R.string.open_shizuku : R.string.install_shizuku);
                accessButton.setVisibility(granted ? View.GONE : View.VISIBLE);
                compileButton.setEnabled(granted && !compiling);
                for (Button m : modes) m.setEnabled(granted);
                installSources.setEnabled(granted);
                batteryButton.setEnabled(granted);
                vibration.setEnabled(granted);
                refreshSettings();
                refreshWatcher();
                refreshReadings(() -> { });
            });
        });
    }

    private void refreshSettings() {
        Shell.run(QuickSetting.readAll(), output -> {
            if (writing) return;
            boolean[] on = QuickSetting.parse(output);
            for (QuickSetting q : QuickSetting.values()) {
                settings[q.ordinal()].setEnabled(on != null);
                if (on != null) settings[q.ordinal()].setChecked(on[q.ordinal()]);
            }
        });
    }

    /** Writes the setting, then sets every switch to the real value on the phone. */
    private void change(QuickSetting q, boolean on) {
        writing = true;
        for (Switch s : settings) s.setEnabled(false);
        Shell.run(q.writeCommand(on) + QuickSetting.readAll(), output -> {
            writing = false;
            boolean[] now = QuickSetting.parse(output);
            // Android asks for its own approval of the network; the value changes only after that.
            boolean awaitingApproval = q == QuickSetting.WIRELESS_DEBUGGING && on && now != null;
            if (!awaitingApproval && (now == null || now[q.ordinal()] != on)) toast(R.string.change_failed_named, getString(q.label));
            refreshSettings();
        });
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
        else openApp(BundledApp.SHIZUKU);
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

    private void openApp(BundledApp a) {
        if (a.installed(this) != null) {
            Intent i = getPackageManager().getLaunchIntentForPackage(a.pkg);
            if (i != null) startActivity(i); else toast(R.string.open_failed, getString(a.label));
            return;
        }
        Button b = appButtons[a.ordinal()];
        b.setEnabled(false);
        Shell.background(() -> {
            try { a.install(this); return null; } catch (Exception e) { return String.valueOf(e.getMessage()); }
        }, error -> {
            b.setEnabled(true);
            if (error != null) toast(R.string.install_failed, getString(a.label), error);
        });
    }

    private void confirmCompile() {
        new AlertDialog.Builder(this).setTitle(R.string.compile_confirm)
                .setMessage(R.string.compile_confirm_info)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.start, (d, which) -> {
                    compiling = true;
                    compileButton.setEnabled(false);
                    compileStatus.setText(R.string.compile_running);
                    // Runs in the background so the power mode buttons do not wait; completion is polled.
                    Shell.run("rm -f " + COMPILE_RESULT + "; "
                            + "(cmd package compile -m speed-profile -a >/dev/null 2>&1; echo $? > " + COMPILE_RESULT + ") "
                            + ">/dev/null 2>&1 & echo started", output -> clock.postDelayed(this::pollCompile, 5000));
                }).show();
    }

    /** Android may have ended Vince while the phone was still compiling. */
    private void resumeCompile() {
        Shell.run("pgrep -f '[p]ackage compile -m speed-profile -a' >/dev/null && echo running", output -> {
            if (isDestroyed() || compiling || output == null || !output.trim().equals("running")) return;
            compiling = true;
            compileButton.setEnabled(false);
            compileStatus.setText(R.string.compile_running);
            pollCompile();
        });
    }

    private void pollCompile() {
        if (isDestroyed()) return;
        Shell.run("cat " + COMPILE_RESULT + " 2>/dev/null || echo running", output -> {
            // No access says nothing about the phone, which may still be compiling.
            String s = output == null ? "running" : output.trim();
            if (s.equals("running")) { clock.postDelayed(this::pollCompile, 5000); return; }
            compiling = false;
            compileStatus.setText(s.equals("0") ? R.string.compile_done : R.string.compile_failed);
            refreshAll();
        });
    }
}
