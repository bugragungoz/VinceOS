package vince.hub;

import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.util.EnumMap;
import java.util.Map;

public class HiddenFeaturesActivity extends PageActivity {
    private final Map<HiddenFeature, Switch> switches = new EnumMap<>(HiddenFeature.class);
    private TextView note;
    private final Switch[] system = new Switch[QuickSetting.values().length];
    private boolean writing;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout content = page(R.string.hidden_features);
        note = Ui.add(content, Ui.muted(this, R.string.hidden_features_info));
        for (HiddenFeature.Group g : HiddenFeature.Group.values()) {
            LinearLayout card = null;
            for (HiddenFeature f : HiddenFeature.values()) {
                if (f.group != g || !f.available(this)) continue;
                if (card == null) card = Ui.card(content, g.label);
                LinearLayout row = Ui.row(card, getString(f.label), getString(f.info));
                if (f.setting != null) {
                    Switch s = Ui.toggle(row, getString(f.label), on -> change(f, on));
                    s.setEnabled(false);
                    switches.put(f, s);
                    Button button = Ui.button(this, f.button, () -> open(f));
                    button.setContentDescription(getString(f.label) + ", " + button.getText());
                    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    p.topMargin = Ui.dp(this, 8);
                    ((LinearLayout) row.getChildAt(0)).addView(button, p);
                } else if (f.button != 0) {
                    Ui.rowButton(row, getString(f.label), f.button, () -> open(f));
                }
            }
        }
        LinearLayout card = Ui.card(content, R.string.hf_group_system);
        for (QuickSetting q : QuickSetting.values()) {
            Switch s = system[q.ordinal()] = Ui.toggle(Ui.row(card, getString(q.label), getString(q.info)), getString(q.label), on -> change(q, on));
            s.setEnabled(false);
        }
    }

    @Override protected void onResume() { super.onResume(); refresh(); }

    private void refresh() {
        refreshSystem();
        Shell.run(HiddenFeature.readAll(), output -> {
            if (writing || isDestroyed()) return;
            note.setText(output == null ? R.string.hidden_features_no_shizuku : R.string.hidden_features_info);
            switches.forEach((f, s) -> {
                Boolean on = f.parse(output);
                s.setEnabled(on != null);
                s.setChecked(Boolean.TRUE.equals(on));
            });
        });
    }

    private void refreshSystem() {
        Shell.run(QuickSetting.readAll(), output -> {
            if (writing || isDestroyed()) return;
            boolean[] on = QuickSetting.parse(output);
            for (int i = 0; i < system.length; i++) {
                system[i].setEnabled(on != null);
                if (on != null) system[i].setChecked(on[i]);
            }
        });
    }

    private void change(QuickSetting q, boolean on) {
        lock();
        if (q == QuickSetting.SHARED_SOUND) Shell.background(() -> Shell.setSharedSound(on), done -> write(q, on));
        else write(q, on);
    }

    private void write(QuickSetting q, boolean on) {
        Shell.run(q.writeCommand(on) + QuickSetting.readAll(), output -> {
            writing = false;
            if (isDestroyed()) return;
            boolean[] now = QuickSetting.parse(output);
            if (now == null || now[q.ordinal()] != on) toast(R.string.change_failed_named, getString(q.label));
            refresh();
        });
    }

    private void lock() {
        writing = true;
        for (Switch s : switches.values()) s.setEnabled(false);
        for (Switch s : system) s.setEnabled(false);
    }

    /** Writes the setting, then sets every switch to the real value on the phone. */
    private void change(HiddenFeature f, boolean on) {
        lock();
        Shell.run(f.writeCommand(on) + HiddenFeature.readAll(), output -> {
            writing = false;
            if (isDestroyed()) return;
            Boolean now = f.parse(output);
            if (now == null || now != on) toast(R.string.change_failed_named, getString(f.label));
            refresh();
        });
    }

    private void open(HiddenFeature f) {
        if (!HiddenFeature.open(this, f.intent(this))) toast(R.string.open_failed, getString(f.label));
    }
}
