package vince.hub;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** The bundled apps and the compile button. */
public class ToolsActivity extends PageActivity {
    private static final String COMPILE_RESULT = "/data/local/tmp/vince-compile";
    private static final String RUNNING = "pgrep -f '[p]ackage compile -m speed-profile -a' >/dev/null && echo running";
    /** Compilation continues on the phone, so this must survive a recreated screen. */
    private static boolean compiling;

    private final Handler clock = new Handler(Looper.getMainLooper());
    private final Runnable poll = this::pollCompile;
    private final TextView[] info = new TextView[BundledApp.values().length];
    private final Button[] buttons = new Button[BundledApp.values().length];
    private TextView compileStatus;
    private Button compileButton;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout content = page(R.string.tools), card = Ui.card(content, R.string.apps);
        for (BundledApp a : BundledApp.values()) {
            LinearLayout r = Ui.row(card, getString(a.label), "");
            info[a.ordinal()] = (TextView) ((LinearLayout) r.getChildAt(0)).getChildAt(1);
            r.addView(buttons[a.ordinal()] = Ui.button(this, 0, () -> openApp(this, a, buttons[a.ordinal()])), Ui.end(this));
        }
        card = Ui.card(content, R.string.maintenance);
        compileStatus = Ui.add(card, Ui.muted(this, compiling ? R.string.compile_running : R.string.compile_info));
        compileButton = Ui.add(card, Ui.button(this, R.string.compile, this::confirmCompile));
        compileButton.setEnabled(false);
        if (compiling) pollCompile(); else resumeCompile();
    }

    @Override protected void onResume() {
        super.onResume();
        InstallReceiver.listener = this::refresh;
        refresh();
    }

    @Override protected void onPause() { InstallReceiver.listener = null; super.onPause(); }

    @Override protected void onDestroy() { clock.removeCallbacks(poll); super.onDestroy(); }

    private void refresh() {
        for (BundledApp a : BundledApp.values()) {
            PackageInfo p = a.installed(this);
            info[a.ordinal()].setText(p == null ? getString(a.info) : getString(R.string.version, p.versionName));
            buttons[a.ordinal()].setText(p == null ? R.string.install : R.string.open);
            buttons[a.ordinal()].setContentDescription(getString(a.label) + ", " + buttons[a.ordinal()].getText());
        }
        Shell.background(Shell::access, level -> compileButton.setEnabled(level != Shell.NONE && !compiling));
    }

    /** Opens the app, or installs it if it is missing. */
    static void openApp(Activity c, BundledApp a, Button b) {
        if (a.installed(c) != null) {
            Intent i = c.getPackageManager().getLaunchIntentForPackage(a.pkg);
            if (i != null) c.startActivity(i); else Toast.makeText(c, c.getString(R.string.open_failed, c.getString(a.label)), Toast.LENGTH_LONG).show();
            return;
        }
        b.setEnabled(false);
        Shell.background(() -> {
            try { a.install(c); return null; } catch (Exception e) { return String.valueOf(e.getMessage()); }
        }, error -> {
            b.setEnabled(true);
            if (error != null) Toast.makeText(c, c.getString(R.string.install_failed, c.getString(a.label), error), Toast.LENGTH_LONG).show();
        });
    }

    private void confirmCompile() {
        new AlertDialog.Builder(this).setTitle(R.string.compile_confirm).setMessage(R.string.compile_confirm_info)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.start, (d, which) -> {
                    showCompiling();
                    // Runs in the background so other commands do not wait; completion is polled.
                    Shell.run("rm -f " + COMPILE_RESULT + "; "
                            + "(cmd package compile -m speed-profile -a >/dev/null 2>&1; echo $? > " + COMPILE_RESULT + ") "
                            + ">/dev/null 2>&1 & echo started", output -> {
                        if (output != null) { clock.postDelayed(poll, 5000); return; }
                        compiling = false;
                        if (isDestroyed()) return;
                        compileStatus.setText(R.string.compile_failed);
                        refresh();
                    });
                }).show();
    }

    private void showCompiling() {
        compiling = true;
        compileButton.setEnabled(false);
        compileStatus.setText(R.string.compile_running);
    }

    /** Android may have ended Vince while the phone was still compiling. */
    private void resumeCompile() {
        Shell.run(RUNNING, output -> {
            if (isDestroyed() || compiling || output == null || !output.trim().equals("running")) return;
            showCompiling();
            pollCompile();
        });
    }

    private void pollCompile() {
        // No result and no process: it was ended from outside. The second look covers an end between the first two steps.
        String read = "cat " + COMPILE_RESULT + " 2>/dev/null";
        Shell.run(read + " || { " + RUNNING + "; } || " + read + " || echo ended", output -> {
            if (isDestroyed()) return;
            // No access says nothing about the phone, which may still be compiling.
            String s = output == null ? "running" : output.trim();
            clock.removeCallbacks(poll);
            if (s.equals("running")) { clock.postDelayed(poll, 5000); return; }
            compiling = false;
            compileStatus.setText(s.equals("0") ? R.string.compile_done : R.string.compile_failed);
            refresh();
        });
    }
}
