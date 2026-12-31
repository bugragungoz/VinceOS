package vince.hub;

import android.content.pm.PackageInfo;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/** The bundled apps. */
public class ToolsActivity extends PageActivity {
    private final TextView[] info = new TextView[BundledApp.values().length];
    private final Button[] buttons = new Button[BundledApp.values().length];
    private Switch picker;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout content = page(R.string.tools), card = Ui.panel(content);
        for (BundledApp a : BundledApp.values()) {
            LinearLayout r = Ui.row(card, getString(a.label), "");
            info[a.ordinal()] = (TextView) ((LinearLayout) r.getChildAt(0)).getChildAt(1);
            r.addView(buttons[a.ordinal()] = Ui.button(this, 0, () -> openApp(this, a)), Ui.end(this));
        }
        picker = Ui.toggle(Ui.row(Ui.panel(content), getString(R.string.picker), getString(R.string.picker_info)),
                getString(R.string.picker), on -> PickFileActivity.setOn(this, on));
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        picker.setChecked(PickFileActivity.isOn(this));
        picker.setEnabled(BundledApp.MATERIAL_FILES.installed(this) != null);
        for (BundledApp a : BundledApp.values()) {
            PackageInfo p = a.installed(this);
            info[a.ordinal()].setText(p == null ? getString(a.info) : getString(R.string.version, p.versionName));
            buttons[a.ordinal()].setText(p == null ? R.string.download : R.string.open);
            buttons[a.ordinal()].setContentDescription(getString(a.label) + ", " + buttons[a.ordinal()].getText());
        }
    }

    static void openApp(PageActivity c, BundledApp a) { if (!a.open(c)) c.toast(R.string.open_failed, c.getString(a.label)); }
}
