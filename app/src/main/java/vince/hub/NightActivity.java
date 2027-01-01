package vince.hub;

import android.app.TimePickerDialog;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.function.IntConsumer;

/** Hours and radios of the sleep mode. */
public class NightActivity extends PageActivity {
    private Switch on;
    private Button from, to;
    private TextView state;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout content = page(R.string.nt_title), card = Ui.panel(content);
        on = Ui.toggle(Ui.row(card, getString(R.string.nt_title), getString(R.string.nt_info)), getString(R.string.nt_title), v -> { Night.setOn(this, v); refresh(); });
        from = Ui.button(this, 0, () -> ask(Night.from(this), m -> Night.setHours(this, m, Night.to(this))));
        Ui.row(card, getString(R.string.nt_from), null).addView(from, Ui.end(this));
        to = Ui.button(this, 0, () -> ask(Night.to(this), m -> Night.setHours(this, Night.from(this), m)));
        Ui.row(card, getString(R.string.nt_to), null).addView(to, Ui.end(this));
        state = Ui.add(card, Ui.muted(this, 0));

        card = Ui.card(content, R.string.nt_what);
        for (Night.Radio r : Night.Radio.values())
            Ui.toggle(Ui.row(card, getString(r.label), null), getString(r.label), v -> Night.choose(this, r, v)).setChecked(Night.chosen(this, r));
        Ui.add(card, Ui.muted(this, R.string.nt_note));
    }

    @Override protected void onResume() { super.onResume(); refresh(); }

    private void refresh() {
        boolean night = Night.isOn(this);
        on.setChecked(night);
        show(from, R.string.nt_from, Night.from(this));
        show(to, R.string.nt_to, Night.to(this));
        state.setText(!night ? getString(R.string.nt_off) : Night.from(this) == Night.to(this) ? getString(R.string.nt_same)
                : !Shell.shizukuGranted() ? getString(R.string.shizuku_no_access)
                : getString(Night.now(this) ? R.string.nt_until : R.string.nt_next, time(Night.now(this) ? Night.to(this) : Night.from(this))));
    }

    private void show(Button b, int label, int minute) {
        b.setText(time(minute));
        b.setEnabled(Night.isOn(this));
        b.setContentDescription(getString(label) + ", " + b.getText());
    }

    private static String time(int minute) { return LocalTime.of(minute / 60, minute % 60).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)); }

    private void ask(int m, IntConsumer set) {
        new TimePickerDialog(this, (v, hour, minute) -> { set.accept(hour * 60 + minute); refresh(); },
                m / 60, m % 60, android.text.format.DateFormat.is24HourFormat(this)).show();
    }
}
