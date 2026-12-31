package vince.dialer;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.text.InputType;
import android.widget.EditText;

import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.SwitchPreferenceCompat;

/** Rows appended to the Dialer's settings screen. */
public final class SettingsRows {
    private SettingsRows() {}

    public static void add(PreferenceFragmentCompat screen) {
        Context context = screen.getContext();

        SwitchPreferenceCompat record = new SwitchPreferenceCompat(context, null);
        record.setChecked(AutoRecord.isEnabled(context));
        record.setOnPreferenceChangeListener((p, enabled) -> {
            AutoRecord.setEnabled(context, (Boolean) enabled);
            return true;
        });
        add(screen, record, Hub.text("Record calls automatically", "Görüşmeleri otomatik kaydet"),
                Hub.text("The other party gets no sound or notice", "Karşı tarafa ses ya da bildirim gitmez"));

        Preference recordings = new Preference(context);
        recordings.setOnPreferenceClickListener(p -> {
            context.startActivity(RecordingsTab.intent(context));
            return true;
        });
        add(screen, recordings, Hub.text("Call recordings", "Görüşme kayıtları"),
                Hub.text("Kept in ", "Yeri: ") + Recording.FOLDER);

        Preference filter = new Preference(context);
        filter.setOnPreferenceClickListener(p -> {
            Hub.open(context, new Intent("vince.hub.CALL_FILTER").setPackage(Hub.PACKAGE));
            return true;
        });
        add(screen, filter, Hub.text("Unwanted calls", "İstenmeyen aramalar"),
                Hub.text("Rules to silence or block calls", "Susturma ve engelleme kuralları"));

        Preference lookup = new Preference(context);
        lookup.setOnPreferenceClickListener(p -> {
            askNumber(context);
            return true;
        });
        add(screen, lookup, Hub.text("Look up number", "Numarayı sorgula"),
                Hub.text("Web search for a number that is not in contacts", "Rehberde olmayan numarayı internette arar"));
    }

    private static void add(PreferenceFragmentCompat screen, Preference row, String title, String summary) {
        row.setTitle(title);
        row.setSummary(summary);
        row.setIconSpaceReserved(false);
        screen.getPreferenceScreen().addPreference(row);
    }

    private static void askNumber(Context context) {
        AlertDialog.Builder dialog = Colors.dialog(context);
        EditText input = new EditText(dialog.getContext());
        input.setInputType(InputType.TYPE_CLASS_PHONE);
        Colors.show(dialog
                .setTitle(Hub.text("Look up number", "Numarayı sorgula"))
                .setView(Colors.padded(input))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (d, w) -> lookUp(context, input.getText().toString().trim())), true);
    }

    private static void lookUp(Context context, String number) {
        if (number.isEmpty()) return;
        // Contacts can be slow to answer, so not on the main thread.
        new Thread(() -> {
            boolean known = false;
            try {
                known = SpamCheck.isInContacts(context, number);
            } catch (RuntimeException e) {
                // Contacts cannot be read. The user typed the number, so look it up.
            }
            boolean contact = known;
            context.getMainExecutor().execute(() -> {
                if (contact) {
                    Hub.toast(context, Hub.text("This number is in your contacts", "Bu numara rehberinde kayıtlı"));
                } else {
                    Hub.open(context, Hub.lookupIntent(number));
                }
            });
        }).start();
    }
}
