package vince.hub;

import android.app.KeyguardManager;
import android.app.admin.DevicePolicyManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.widget.LinearLayout;

import java.util.Date;

/** The first steps on a new phone. The main page points here until all are done or the user hides it. */
public class SetupActivity extends PageActivity {
    private static final String HIDDEN = "setup_hidden";

    enum Step {
        SHIZUKU(R.string.st_shizuku, R.string.st_shizuku_info, R.drawable.ic_speed),
        LOCK(R.string.st_lock, R.string.st_lock_info, R.drawable.ic_lock),
        // Before the guard: a guard that is on keeps its own lists.
        BACKUP(R.string.bk_title, R.string.st_backup_info, R.drawable.ic_backup),
        GUARD(R.string.guard_title, R.string.st_guard_info, R.drawable.ic_guard),
        SCAN(R.string.av_title, R.string.st_scan_info, R.drawable.ic_antivirus);

        final int label, info, symbol;
        Step(int label, int info, int symbol) { this.label = label; this.info = info; this.symbol = symbol; }

        boolean done(Context c) {
            return switch (this) {
                case SHIZUKU -> Shell.shizukuGranted();
                case LOCK -> c.getSystemService(KeyguardManager.class).isDeviceSecure();
                case GUARD -> WatcherClient.guard(c);
                case SCAN -> MalwareScan.automatic(c);
                case BACKUP -> BackupActivity.last(c) > 0;
            };
        }
    }

    private LinearLayout steps;

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("settings", MODE_PRIVATE); }

    /** Number of finished steps, or -1 if there is nothing to show. */
    static int progress(Context c) {
        if (prefs(c).getBoolean(HIDDEN, false)) return -1;
        int n = 0;
        for (Step s : Step.values()) if (s.done(c)) n++;
        return n == Step.values().length ? -1 : n;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout content = page(R.string.st_title);
        Ui.add(content, Ui.muted(this, R.string.st_info));
        steps = Ui.panel(content);
        Ui.add(content, Ui.button(this, R.string.st_hide, () -> { prefs(this).edit().putBoolean(HIDDEN, true).apply(); finish(); }));
    }

    @Override protected void onResume() {
        super.onResume();
        // The first child is the hidden title of the card.
        steps.removeViews(1, steps.getChildCount() - 1);
        for (Step s : Step.values()) {
            boolean done = s.done(this);
            String info = !done ? getString(s.info) : s == Step.BACKUP
                    ? getString(R.string.bk_last, DateFormat.getMediumDateFormat(this).format(new Date(BackupActivity.last(this)))) : getString(R.string.st_done);
            Ui.icon(Ui.link(steps, getString(s.label), info, () -> go(s)), done ? R.drawable.ic_check : s.symbol, done ? 1 : 2);
        }
    }

    private void go(Step s) {
        switch (s) {
            case SHIZUKU -> ToolsActivity.openApp(this, BundledApp.SHIZUKU);
            case LOCK -> open(new Intent(DevicePolicyManager.ACTION_SET_NEW_PASSWORD));
            case GUARD -> startActivity(new Intent(this, GuardActivity.class));
            case SCAN -> startActivity(new Intent(this, AntivirusActivity.class));
            case BACKUP -> startActivity(new Intent(this, BackupActivity.class));
        }
    }
}
