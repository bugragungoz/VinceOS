package vince.hub;

import android.Manifest;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.text.DateFormat;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Date;
import java.util.List;

/** Scans apps and files for known malware. */
public class AntivirusActivity extends PageActivity {
    private TextView status, lists;
    private Button button;
    private LinearLayout found;
    private Switch automatic;
    private boolean wasRunning;
    private Button often, at;
    private TextView next;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout content = page(R.string.av_title), card = Ui.card(content, R.string.av_scan);
        status = Ui.add(card, Ui.muted(this, 0));
        button = Ui.add(card, Ui.button(this, 0, () -> { if (MalwareScan.running) MalwareScan.stop(); else MalwareScan.startAll(this); refresh(); }));
        found = Ui.column(this);
        card.addView(found);

        card = Ui.card(content, R.string.sec_protection);
        automatic = Ui.toggle(Ui.row(card, getString(R.string.av_auto), getString(R.string.av_auto_info)), getString(R.string.av_auto), on -> {
            if (on && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
            MalwareScan.setAutomatic(this, on);
            refresh();
        });
        often = Ui.button(this, 0, this::askDays);
        Ui.row(card, getString(R.string.av_often), null).addView(often, Ui.end(this));
        at = Ui.button(this, 0, this::askTime);
        Ui.row(card, getString(R.string.av_at), null).addView(at, Ui.end(this));
        next = Ui.add(card, Ui.muted(this, 0));

        card = Ui.card(content, R.string.av_about);
        lists = Ui.add(card, Ui.muted(this, 0));
        Ui.add(card, Ui.muted(this, R.string.av_limits));
    }

    @Override protected void onResume() { super.onResume(); MalwareScan.listener = this::refresh; refresh(); showFound(); }

    @Override protected void onPause() { MalwareScan.listener = null; super.onPause(); }

    /** The running scan, or what the last one found. */
    static String state(Context c) {
        if (MalwareScan.running) {
            String now = MalwareScan.current;
            return now == null ? c.getString(R.string.av_fetching) : c.getString(R.string.av_checking, now);
        }
        MalwareScan.Outcome o = MalwareScan.outcome;
        if (o == MalwareScan.Outcome.NO_LISTS) return c.getString(R.string.av_no_lists);
        if (o == MalwareScan.Outcome.STOPPED) return c.getString(R.string.av_stopped);
        long last = MalwareScan.lastScan(c);
        String s = last == 0 ? c.getString(R.string.av_never)
                : c.getString(MalwareScan.hits(c).isEmpty() ? R.string.av_clean : R.string.av_found, date(last), MalwareScan.lastFiles(c));
        return MalwareScan.lastAppsOnly(c) ? s + "\n" + c.getString(R.string.av_no_storage) : s;
    }

    private void refresh() {
        boolean running = MalwareScan.running;
        button.setText(running ? R.string.av_stop : R.string.av_start);
        status.setText(state(this));
        boolean auto = MalwareScan.automatic(this);
        automatic.setChecked(auto);
        often.setText(days(AntivirusJob.days(this)));
        at.setText(LocalTime.ofSecondOfDay(AntivirusJob.minute(this) * 60L).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)));
        // A screen reader reads the button without the title of its row.
        often.setContentDescription(getString(R.string.av_often) + ", " + often.getText());
        at.setContentDescription(getString(R.string.av_at) + ", " + at.getText());
        often.setEnabled(auto);
        at.setEnabled(auto);
        next.setText(auto ? getString(R.string.av_next, DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(AntivirusJob.next(this))))
                : getString(R.string.av_auto_off));
        long released = MalwareScan.lists(this).released();
        lists.setText(released == 0 ? getString(R.string.av_lists_missing) : getString(R.string.av_lists, date(released)));
        if (wasRunning && !running) showFound();
        wasRunning = running;
    }

    private String days(int n) { return n == 1 ? getString(R.string.av_daily) : getString(R.string.av_every_days, n); }

    private void askDays() {
        String[] names = new String[ScanPlan.DAYS.length];
        int now = -1;
        for (int i = 0; i < names.length; i++) {
            names[i] = days(ScanPlan.DAYS[i]);
            if (ScanPlan.DAYS[i] == AntivirusJob.days(this)) now = i;
        }
        new AlertDialog.Builder(this).setTitle(R.string.av_often).setNegativeButton(R.string.cancel, null)
                .setSingleChoiceItems(names, now, (d, i) -> {
                    AntivirusJob.plan(this, ScanPlan.DAYS[i], AntivirusJob.minute(this));
                    d.dismiss();
                    refresh();
                }).show();
    }

    private void askTime() {
        int m = AntivirusJob.minute(this);
        new TimePickerDialog(this, (v, hour, minute) -> {
            AntivirusJob.plan(this, AntivirusJob.days(this), hour * 60 + minute);
            refresh();
        }, m / 60, m % 60, android.text.format.DateFormat.is24HourFormat(this)).show();
    }

    private static String date(long t) { return DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(t)); }

    private void showFound() {
        found.removeAllViews();
        List<MalwareScan.Hit> hits = MalwareScan.hits(this);
        for (MalwareScan.Hit h : hits) {
            boolean app = !h.pkg.isEmpty();
            String title = app ? h.name : h.name.substring(h.name.lastIndexOf('/') + 1);
            LinearLayout row = Ui.row(found, title, app ? h.pkg : h.name);
            Ui.rowButton(row, title, R.string.details, () -> ask(h, title, app));
        }
    }

    private void ask(MalwareScan.Hit h, String title, boolean app) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(getString(app ? R.string.av_ask_app : R.string.av_ask_file, h.name)
                        + (h.family.isEmpty() ? "" : "\n\n" + getString(R.string.av_family, h.family)) + "\n\nSHA-256: " + h.sha256)
                .setNegativeButton(R.string.cancel, null)
                .setNeutralButton(R.string.av_ignore, (d, w) -> { MalwareScan.ignore(this, h); refresh(); showFound(); })
                .setPositiveButton(app ? R.string.av_remove : R.string.av_delete, (d, w) -> {
                    if (app) open(new Intent(Intent.ACTION_DELETE, Uri.fromParts("package", h.pkg, null)));
                    else delete(h);
                }).show();
    }

    private void delete(MalwareScan.Hit h) {
        String path = Guard.quote(h.name);
        Shell.run("rm -f " + path + " 2>/dev/null; [ -e " + path + " ] || echo gone", output -> {
            // The name of the file must not be able to answer.
            if (output == null || !output.trim().equals("gone")) { toast(R.string.av_delete_failed); return; }
            MalwareScan.forget(this, h);
            if (isDestroyed()) return;
            refresh();
            showFound();
        });
    }
}
