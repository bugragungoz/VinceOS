package vince.hub;

import android.content.pm.PackageInfo;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The bundled apps. */
public class ToolsActivity extends PageActivity {
    private final TextView[] info = new TextView[BundledApp.values().length];
    private final Button[] buttons = new Button[BundledApp.values().length];

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout card = Ui.panel(page(R.string.tools));
        for (BundledApp a : BundledApp.values()) {
            LinearLayout r = Ui.row(card, getString(a.label), "");
            info[a.ordinal()] = (TextView) ((LinearLayout) r.getChildAt(0)).getChildAt(1);
            r.addView(buttons[a.ordinal()] = Ui.button(this, 0, () -> openApp(this, a)), Ui.end(this));
        }
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        for (BundledApp a : BundledApp.values()) {
            PackageInfo p = a.installed(this);
            info[a.ordinal()].setText(p == null ? getString(a.info) : getString(R.string.version, p.versionName));
            buttons[a.ordinal()].setText(p == null ? R.string.download : R.string.open);
            buttons[a.ordinal()].setContentDescription(getString(a.label) + ", " + buttons[a.ordinal()].getText());
        }
    }

    static void openApp(PageActivity c, BundledApp a) { if (!a.open(c)) c.toast(R.string.open_failed, c.getString(a.label)); }
}
