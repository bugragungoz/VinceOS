package vince.hub;

import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.text.format.DateFormat;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/** Saves the settings of Vince to an encrypted file and puts them back. Apps and files are left to the ROM's backup app. */
public class BackupActivity extends PageActivity {
    private static final int SAVE = 1, OPEN = 2;
    private static final String FILE = "file", LAST = "last_backup";

    private TextView last, status;
    private Button save, restore;
    /** Encrypted, waiting for the place where the user wants it. */
    private byte[] file;
    private AlertDialog dialog;
    private Kept kept;

    /** Goes on when the phone is turned: the work that runs, the page that shows its result, and the last message. */
    private static final class Kept { BackupActivity page; int busy; CharSequence said; }

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("settings", MODE_PRIVATE); }
    /** Time of the last backup or restore; 0 for none. */
    static long last(Context c) { return prefs(c).getLong(LAST, 0); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (b != null) file = b.getByteArray(FILE);
        LinearLayout content = page(R.string.bk_title), card = Ui.card(content, R.string.bk_settings);
        Ui.add(card, Ui.muted(this, R.string.bk_settings_info));
        last = Ui.add(card, Ui.muted(this, 0));
        Ui.buttons(card, save = Ui.button(this, R.string.bk_save, () -> verify(R.string.bk_save, this::askNewPassword)),
                restore = Ui.button(this, R.string.bk_restore, () -> verify(R.string.bk_restore, this::choose)));
        status = Ui.add(card, Ui.muted(this, 0));
        status.setVisibility(android.view.View.GONE);

        card = Ui.card(content, R.string.bk_apps);
        Ui.link(card, getString(R.string.bk_seedvault), getString(R.string.bk_seedvault_info),
                () -> open(new Intent("com.android.settings.BACKUP_SETTINGS").setPackage("com.android.settings")));
        showLast();
        Object before = getLastNonConfigurationInstance();
        kept = before == null ? new Kept() : (Kept) before;
        kept.page = this;
        CharSequence said = kept.said;
        busy(kept.busy);
        say(said);
    }

    @Override public Object onRetainNonConfigurationInstance() { return kept; }

    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putByteArray(FILE, file); }

    @Override protected void onDestroy() { if (dialog != null) dialog.dismiss(); super.onDestroy(); }

    private void showLast() {
        long t = last(this);
        last.setText(t == 0 ? getString(R.string.bk_never) : getString(R.string.bk_last, DateFormat.getMediumDateFormat(this).format(new Date(t))));
    }

    private void busy(int text) {
        kept.busy = text;
        save.setEnabled(text == 0);
        restore.setEnabled(text == 0);
        say(text == 0 ? null : getString(text));
    }

    private void say(CharSequence text) {
        kept.said = text;
        status.setText(text);
        status.setVisibility(text == null ? android.view.View.GONE : android.view.View.VISIBLE);
    }

    /** The list of locked apps is only shown to the owner, so a file with it is too. */
    private void verify(int title, Runnable then) {
        if (!WatcherClient.lock(this) || !DeviceAuth.available(this)) { then.run(); return; }
        DeviceAuth.ask(this, getString(title), () -> { if (!isDestroyed()) then.run(); }, () -> { });
    }

    private EditText field(LinearLayout parent, int hint) {
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        e.setHint(hint);
        e.setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO);
        Ui.field(e);
        return Ui.add(parent, e);
    }

    /** ok returns a text to show if the dialog must stay open. */
    private void ask(int title, int message, boolean twice, java.util.function.Function<char[], String> ok) {
        LinearLayout box = Ui.column(this);
        int p = Ui.dp(this, 24);
        box.setPadding(p, 0, p, 0);
        TextView info = Ui.add(box, Ui.muted(this, message));
        EditText first = field(box, R.string.bk_password), second = twice ? field(box, R.string.bk_password_again) : null;
        dialog = new AlertDialog.Builder(this).setTitle(title).setView(Ui.scrolling(box))
                .setPositiveButton(R.string.ok, null).setNegativeButton(R.string.cancel, null).create();
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String problem = second != null && !first.getText().toString().contentEquals(second.getText()) ? getString(R.string.bk_password_differs) : null;
            if (problem == null) problem = ok.apply(chars(first));
            if (problem == null) dialog.dismiss(); else info.setText(problem);
        });
    }

    private static char[] chars(EditText e) {
        char[] c = new char[e.length()];
        e.getText().getChars(0, c.length, c, 0);
        return c;
    }

    private void askNewPassword() {
        ask(R.string.bk_save, R.string.bk_password_info, true, password -> {
            if (password.length < Backup.MIN_PASSWORD) return getString(R.string.bk_password_short, Backup.MIN_PASSWORD);
            create(password);
            return null;
        });
    }

    private void create(char[] password) {
        busy(R.string.bk_saving);
        Context c = getApplicationContext();
        Kept kept = this.kept;
        Shell.background(() -> {
            try {
                Map<String, Object> s = BackupStore.read(c);
                return s == null ? new byte[0] : Backup.encrypt(s, password);
            } catch (IOException | RuntimeException e) {
                android.util.Log.w("Vince", "backup", e);
                return null;
            } finally { Arrays.fill(password, '\0'); }
        }, b -> {
            BackupActivity page = kept.page;
            if (page.isDestroyed()) return;
            page.busy(0);
            if (b == null || b.length == 0) { page.say(c.getString(b == null ? R.string.bk_save_failed : R.string.shizuku_no_access)); return; }
            page.file = b;
            page.pick(new Intent(Intent.ACTION_CREATE_DOCUMENT).putExtra(Intent.EXTRA_TITLE, "vince-" + LocalDate.now() + ".vincebackup"), SAVE);
        });
    }

    private void choose() { pick(new Intent(Intent.ACTION_OPEN_DOCUMENT), OPEN); }

    private void pick(Intent i, int request) {
        try { startActivityForResult(i.addCategory(Intent.CATEGORY_OPENABLE).setType("application/octet-stream"), request); }
        catch (android.content.ActivityNotFoundException e) { toast(R.string.page_failed); }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        Uri u = result == RESULT_OK && data != null ? data.getData() : null;
        byte[] b = file;
        if (request == SAVE) file = null;
        if (u == null) return;
        Context c = getApplicationContext();
        if (request == SAVE && b != null) in(() -> {
            boolean done = store(c, u, b);
            // Also when the page was closed meanwhile.
            if (done) saveLast(c);
            return done;
        }, (page, done) -> {
            if (done) { page.showLast(); page.say(page.getString(R.string.bk_saved)); } else page.say(page.getString(R.string.bk_save_failed));
        });
        if (request == OPEN) in(() -> load(c, u), (page, read) -> {
            if (read == null || !Backup.isBackup(read)) page.say(page.getString(R.string.bk_not_backup)); else page.askPassword(read);
        });
    }

    private <T> void in(java.util.function.Supplier<T> task, BiConsumer<BackupActivity, T> then) {
        busy(R.string.bk_working);
        // Not the page itself: the work must not keep a page that was closed or turned.
        Kept kept = this.kept;
        Shell.background(task, x -> { if (!kept.page.isDestroyed()) { kept.page.busy(0); then.accept(kept.page, x); } });
    }

    private static void saveLast(Context c) { prefs(c).edit().putLong(LAST, System.currentTimeMillis()).apply(); }

    /** Reads the file again: a backup that cannot be read is found out now and not after the phone was wiped. */
    private static boolean store(Context c, Uri u, byte[] b) {
        try (OutputStream out = c.getContentResolver().openOutputStream(u, "wt")) {
            if (out == null) return false;
            out.write(b);
        } catch (IOException | RuntimeException e) { return false; }
        return Arrays.equals(b, load(c, u));
    }

    private static byte[] load(Context c, Uri u) {
        try (InputStream in = c.getContentResolver().openInputStream(u)) { return in == null ? null : in.readNBytes(Backup.MAX_SIZE + 1); }
        catch (IOException | RuntimeException e) { return null; }
    }

    private void askPassword(byte[] b) {
        ask(R.string.bk_restore, R.string.bk_password_file, false, password -> {
            in(() -> {
                try { return Backup.decrypt(b, password); }
                catch (Backup.WrongPassword e) { return Map.<String, Object>of(); }
                catch (IOException | RuntimeException e) { return null; }
                finally { Arrays.fill(password, '\0'); }
            }, (page, s) -> {
                if (s == null) page.say(page.getString(R.string.bk_not_backup));
                else if (s.isEmpty()) page.say(page.getString(R.string.bk_wrong_password));
                else page.confirm(s);
            });
            return null;
        });
    }

    private void confirm(Map<String, Object> s) {
        dialog = new AlertDialog.Builder(this).setTitle(R.string.bk_restore).setMessage(getString(R.string.bk_confirm) + "\n\n" + summary(new Backup.Summary(s)) + site(s))
                .setNegativeButton(R.string.cancel, null).setPositiveButton(R.string.bk_restore, (d, w) -> apply(s)).show();
    }

    private String summary(Backup.Summary s) {
        List<String> on = new ArrayList<>();
        if (s.guard) on.add(getString(R.string.guard_title));
        if (s.lock) on.add(getString(R.string.app_lock));
        if (s.scan) on.add(getString(R.string.bk_scan));
        return getString(R.string.bk_summary, on.isEmpty() ? getString(R.string.bk_nothing_on) : String.join(", ", on),
                s.apps, s.offline, s.locked, s.blocked);
    }

    /** The site gets the numbers that are looked up, so another one than on the phone is named before. */
    private String site(Map<String, Object> s) {
        String site = (String) s.getOrDefault("lookup/site", "");
        return site.isEmpty() || site.equals(Reputation.site(this)) ? "" : "\n\n" + getString(R.string.bk_site, ComplaintLookup.host(site));
    }

    private void apply(Map<String, Object> s) {
        Context c = getApplicationContext();
        boolean secure = getSystemService(KeyguardManager.class).isDeviceSecure();
        busy(R.string.bk_restoring);
        Kept kept = this.kept;
        Shell.background(() -> BackupStore.write(c, s, secure), r -> {
            // Also when the page was closed meanwhile.
            if (r != null) {
                PowerMode.saved(c).apply(c, done -> { });
                Vibration.apply(c);
                WatcherClient.restored(c);
                saveLast(c);
            }
            BackupActivity page = kept.page;
            if (page.isDestroyed()) return;
            page.busy(0);
            if (r == null) { page.say(c.getString(R.string.shizuku_no_access)); return; }
            page.showLast();
            StringBuilder t = new StringBuilder(page.getString(r.failed ? R.string.bk_restored_partly : R.string.bk_restored, r.apps));
            if (r.lockSkipped) t.append("\n\n").append(page.getString(R.string.bk_lock_skipped));
            if (!r.missing.isEmpty()) t.append("\n\n").append(page.getString(R.string.bk_missing, BackupStore.names(r.missing)));
            if (!r.changed.isEmpty()) t.append("\n\n").append(page.getString(R.string.bk_changed, BackupStore.names(r.changed)));
            if (!r.refused.isEmpty()) t.append("\n\n").append(page.getString(R.string.bk_refused, BackupStore.names(r.refused)));
            page.say(t);
        });
    }
}
