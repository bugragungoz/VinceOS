package vince.hub;

import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

public class QuickSettingsActivity extends PageActivity {
    private final Switch[] switches = new Switch[QuickSetting.values().length];
    private TextView note;
    private boolean writing;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout content = page(R.string.quick_settings);
        note = Ui.add(content, Ui.muted(this, R.string.shizuku_no_access));
        note.setVisibility(android.view.View.GONE);
        LinearLayout card = Ui.panel(content);
        for (QuickSetting q : QuickSetting.values()) {
            Switch s = switches[q.ordinal()] = Ui.toggle(Ui.row(card, getString(q.label), getString(q.info)), getString(q.label), on -> change(q, on));
            s.setEnabled(false);
        }
    }

    @Override protected void onResume() { super.onResume(); refresh(); }

    private void refresh() {
        Shell.run(QuickSetting.readAll(), output -> {
            if (writing || isDestroyed()) return;
            boolean[] on = QuickSetting.parse(output);
            note.setVisibility(on == null ? android.view.View.VISIBLE : android.view.View.GONE);
            for (QuickSetting q : QuickSetting.values()) {
                switches[q.ordinal()].setEnabled(on != null);
                if (on != null) switches[q.ordinal()].setChecked(on[q.ordinal()]);
            }
        });
    }

    /** Writes the setting, then sets every switch to the real value on the phone. */
    private void change(QuickSetting q, boolean on) {
        writing = true;
        for (Switch s : switches) s.setEnabled(false);
        Shell.run(q.writeCommand(on) + QuickSetting.readAll(), output -> {
            writing = false;
            if (isDestroyed()) return;
            boolean[] now = QuickSetting.parse(output);
            // Android asks for its own approval of the network; the value changes only after that.
            boolean awaitingApproval = q == QuickSetting.WIRELESS_DEBUGGING && on && now != null;
            if (!awaitingApproval && (now == null || now[q.ordinal()] != on)) toast(R.string.change_failed_named, getString(q.label));
            refresh();
        });
    }
}
