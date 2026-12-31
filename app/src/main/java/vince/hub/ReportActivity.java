package vince.hub;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Shows the crashes of the last two weeks and makes a file for a bug report. Sends nothing by itself. */
public class ReportActivity extends PageActivity {
    private static final int SAVE = 1, DAYS = 14;
    private static final String TEXT = "text";

    private LinearLayout list;
    private TextView summary;
    private Button[] actions;
    private String report;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (b != null) report = b.getString(TEXT);
        LinearLayout content = page(R.string.rp_title), card = Ui.card(content, R.string.rp_report);
        Ui.add(card, Ui.muted(this, R.string.rp_info));
        LinearLayout row = new LinearLayout(this);
        row.setBaselineAligned(false);
        actions = new Button[]{Ui.button(this, R.string.rp_read, () -> show(getString(R.string.rp_report), report)),
                Ui.button(this, R.string.save, this::save), Ui.button(this, R.string.rp_share, this::share)};
        for (int i = 0; i < actions.length; i++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1);
            if (i > 0) p.setMarginStart(Ui.dp(this, 2));
            row.addView(actions[i], p);
            actions[i].setEnabled(false);
        }
        Ui.connect(actions);
        Ui.add(card, row);
        card = Ui.card(content, R.string.rp_crashes);
        summary = Ui.add(card, Ui.muted(this, R.string.reading));
        list = Ui.column(this);
        card.addView(list);
        Context c = getApplicationContext();
        String since = LocalDateTime.now().minusDays(DAYS).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        Shell.background(() -> {
            List<Report.Crash> l = Report.parse(Shell.runNow(Report.readCommand()), since);
            return l == null ? null : new Object[]{l, Report.text(head(c), l)};
        }, this::fill);
    }

    /** The report is short, see Report.text; it must survive while the user chooses a place for it. */
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putString(TEXT, report); }

    @SuppressWarnings("unchecked") private void fill(Object[] read) {
        if (isDestroyed()) return;
        if (read == null) { summary.setText(R.string.shizuku_no_access); return; }
        List<Report.Crash> crashes = (List<Report.Crash>) read[0];
        report = (String) read[1];
        for (Button x : actions) x.setEnabled(true);
        summary.setText(crashes.isEmpty() ? getString(R.string.rp_none) : getResources().getQuantityString(R.plurals.rp_found, crashes.size(), crashes.size()));
        for (Report.Crash x : crashes) {
            String name = name(x.process());
            Ui.link(list, name, x.time().substring(0, 16) + (x.cause().isEmpty() ? "" : "\n" + shorten(x.cause())), () -> show(name, x.text()));
        }
    }

    private static String shorten(String s) { return s.length() > 140 ? s.substring(0, 140) + "…" : s; }

    private String name(String process) {
        if (process.isEmpty() || process.equals("system_server")) return getString(R.string.rp_system);
        try {
            PackageManager m = getPackageManager();
            return m.getApplicationInfo(process.split(":")[0], 0).loadLabel(m).toString();
        } catch (PackageManager.NameNotFoundException e) { return process; }
    }

    /** What is needed to repeat a problem, and nothing that tells one phone from another. Call from a background thread. */
    private static String head(Context c) {
        StringBuilder s = new StringBuilder("VinceOS report, ").append(LocalDate.now()).append('\n');
        line(s, "ROM", Build.DISPLAY);
        line(s, "Android", Build.VERSION.RELEASE + ", security patch " + Build.VERSION.SECURITY_PATCH);
        line(s, "Kernel", System.getProperty("os.version"));
        line(s, "Vince", BuildConfig.VERSION_NAME);
        for (String p : new String[]{"moe.shizuku.privileged.api", "com.android.webview", "com.google.android.gms"}) line(s, p, version(c, p));
        for (BundledApp a : BundledApp.values()) if (a != BundledApp.SHIZUKU) line(s, a.pkg, version(c, a.pkg));
        String o = Shell.runNow("echo \"SELinux: $(getenforce)\"; echo \"Last start: $(getprop sys.boot.reason)\"; echo \"Up: $(uptime -p)\"; "
                + "grep -E 'MemTotal|MemAvailable|SwapFree' /proc/meminfo; df -h /data | tail -n 1 | awk '{print \"Data: \" $2 \", free \" $4}'");
        return s.append(o == null ? "" : o).toString();
    }

    private static void line(StringBuilder s, String name, String value) { s.append(name).append(": ").append(value).append('\n'); }

    private static String version(Context c, String pkg) {
        try {
            PackageInfo p = c.getPackageManager().getPackageInfo(pkg, 0);
            return p.versionName;
        } catch (PackageManager.NameNotFoundException e) { return "not installed"; }
    }

    private void show(String title, String text) {
        TextView t = Ui.text(this, text, 11, R.color.text, false);
        t.setTypeface(Typeface.MONOSPACE);
        t.setTextIsSelectable(true);
        int p = Ui.dp(this, 20);
        t.setPadding(p, p / 2, p, 0);
        ScrollView s = new ScrollView(this);
        s.addView(t);
        new AlertDialog.Builder(this).setTitle(title).setView(s).setPositiveButton(R.string.ok, null).show();
    }

    private void share() {
        open(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, getString(R.string.rp_title))
                .putExtra(Intent.EXTRA_TEXT, report), null));
    }

    private void save() {
        try {
            startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain")
                    .putExtra(Intent.EXTRA_TITLE, "vinceos-report-" + LocalDate.now() + ".txt"), SAVE);
        } catch (android.content.ActivityNotFoundException e) { toast(R.string.page_failed); }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        Uri u = request == SAVE && result == RESULT_OK && data != null ? data.getData() : null;
        if (u == null || report == null) return;
        byte[] b = report.getBytes(StandardCharsets.UTF_8);
        Shell.background(() -> {
            try (OutputStream out = getContentResolver().openOutputStream(u, "wt")) { out.write(b); return true; }
            catch (IOException | RuntimeException e) { return false; }
        }, done -> toast(done ? R.string.rp_saved : R.string.bk_save_failed));
    }
}
