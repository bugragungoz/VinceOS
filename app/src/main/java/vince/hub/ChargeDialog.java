package vince.hub;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/** Charging info settings: switch, alert limits and a shortcut to the LineageOS charge limit. */
final class ChargeDialog {
    private static final String DELAY = "battery_charging_state_update_delay";

    private ChargeDialog() {}

    static void show(Activity a) {
        SharedPreferences prefs = a.getSharedPreferences("charge", Activity.MODE_PRIVATE);
        int p = Math.round(20 * a.getResources().getDisplayMetrics().density);
        LinearLayout content = new LinearLayout(a);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(p, p / 2, p, 0);
        Switch s = Ui.newSwitch(a);
        s.setText(R.string.charge_toggle);
        s.setTextSize(17);
        s.setMinHeight(p * 12 / 5);
        s.setChecked(ChargeJob.enabled(a));
        s.setOnClickListener(v -> change(a, s, s.isChecked()));
        content.addView(s);
        TextView info = new TextView(a);
        info.setText(R.string.charge_toggle_info);
        content.addView(info);
        slider(a, content, prefs, "target", R.string.charge_target, 60, 100, 80);
        slider(a, content, prefs, "heat", R.string.charge_heat, 38, 55, 45);
        new AlertDialog.Builder(a).setTitle(R.string.charge_info).setView(Ui.scrolling(content)).setPositiveButton(R.string.ok, null)
                .setNeutralButton(R.string.charge_limit, (d, i) -> {
                    try { a.startActivity(new Intent("org.lineageos.lineageparts.CHARGING_CONTROL_SETTINGS")); }
                    catch (ActivityNotFoundException | SecurityException e) { toast(a, R.string.charge_limit_missing); }
                }).show();
    }

    private static void slider(Activity a, LinearLayout content, SharedPreferences prefs, String key, int format, int min, int max, int initial) {
        TextView t = new TextView(a);
        t.setTextSize(15);
        t.setPadding(0, content.getPaddingTop() * 2, 0, 0);
        SeekBar bar = new SeekBar(a);
        bar.setMin(min);
        bar.setMax(max);
        bar.setProgress(prefs.getInt(key, initial));
        t.setText(a.getString(format, bar.getProgress()));
        bar.setContentDescription(t.getText());
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int value, boolean fromUser) {
                t.setText(a.getString(format, value));
                b.setContentDescription(t.getText());
                prefs.edit().putInt(key, value).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar b) { }
            @Override public void onStopTrackingTouch(SeekBar b) { }
        });
        content.addView(t);
        content.addView(bar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(a, 48)));
    }

    private static void change(Activity a, Switch s, boolean on) {
        SharedPreferences prefs = a.getSharedPreferences("charge", Activity.MODE_PRIVATE);
        if (on && a.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            s.setChecked(false);
            if (prefs.getBoolean("permission_asked", false) && !a.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))
                a.startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, a.getPackageName()));
            else a.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 72);
            prefs.edit().putBoolean("permission_asked", true).apply();
            toast(a, R.string.charge_permission);
            return;
        }
        s.setEnabled(false);
        String read = "settings get global " + DELAY;
        Shell.run(read, output -> {
            String current = output == null ? "" : output.trim();
            if (!current.matches("null|-?\\d{1,9}")) {
                s.setEnabled(true);
                s.setChecked(!on);
                toast(a, R.string.shizuku_required);
                return;
            }
            // 1000 is our own value, left over if Vince's data was cleared.
            if (on && !prefs.contains("delay")) prefs.edit().putString("delay", current.equals("1000") ? "null" : current).commit();
            String original = prefs.getString("delay", "null");
            String wanted = on ? "1000" : original;
            Shell.run((wanted.equals("null") ? "settings delete global " + DELAY : "settings put global " + DELAY + " " + wanted)
                    + " >/dev/null; " + read, result -> {
                s.setEnabled(true);
                if (result == null || !result.trim().equals(wanted)) {
                    s.setChecked(!on);
                    toast(a, R.string.change_failed);
                    return;
                }
                SharedPreferences.Editor e = prefs.edit().putBoolean("on", on);
                if (!on) e.remove("delay");
                e.commit();
                ChargeJob.schedule(a);
                if (on) ChargeJob.startNow(a); else a.stopService(new Intent(a, ChargeService.class));
            });
        });
    }

    private static void toast(Activity a, int text) { Toast.makeText(a, text, Toast.LENGTH_LONG).show(); }
}
