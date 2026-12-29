package vince.hub;

import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.util.EnumMap;
import java.util.Map;

public class SystemPartsActivity extends PageActivity {
    private final Map<SystemPart, Switch> switches = new EnumMap<>(SystemPart.class);
    private TextView note;
    private boolean writing;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout content = page(R.string.parts);
        note = Ui.add(content, Ui.muted(this, R.string.parts_info));
        LinearLayout card = Ui.card(content, R.string.parts_rom), play = Ui.card(content, R.string.parts_play);
        for (SystemPart p : SystemPart.values()) {
            if (!p.installed(getPackageManager())) continue;
            boolean google = p == SystemPart.PLAY_SENSORS || p == SystemPart.PLAY_CALLS;
            switches.put(p, Ui.toggle(Ui.row(google ? play : card, getString(p.label), getString(p.info)), getString(p.label), on -> change(p, on)));
        }
        if (play.getChildCount() == 1) content.removeView(play);
    }

    @Override protected void onResume() { super.onResume(); refresh(); }

    private void refresh() {
        if (writing) return;
        PackageManager m = getPackageManager();
        boolean access = Shell.shizukuGranted();
        note.setText(access ? R.string.parts_info : R.string.shizuku_not_running);
        switches.forEach((p, s) -> {
            s.setChecked(p.isOn(m));
            s.setEnabled(access);
        });
    }

    /** Writes the change, then sets every switch to the real state of the phone. */
    private void change(SystemPart p, boolean on) {
        if (!on && p.needed(this)) {
            toast(R.string.part_needed);
            refresh();
            return;
        }
        writing = true;
        for (Switch s : switches.values()) s.setEnabled(false);
        Shell.run(p.command(getPackageManager(), on), output -> {
            writing = false;
            if (p.isOn(getPackageManager()) == on) p.decided(this);
            else if (!isDestroyed()) toast(R.string.change_failed_named, getString(p.label));
            if (!isDestroyed()) refresh();
        });
    }
}
