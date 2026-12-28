package vince.hub;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.text.Collator;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.TreeMap;

public class HiddenFeaturesActivity extends PageActivity {
    private final Map<HiddenFeature, Switch> switches = new EnumMap<>(HiddenFeature.class);
    private TextView note;
    private Button recordButton;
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
                    ((LinearLayout) row.getChildAt(0)).addView(Ui.button(this, f.button, () -> open(f)),
                            new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
                } else if (f.button != 0) {
                    Button button = Ui.button(this, f.button, () -> open(f));
                    row.addView(button, Ui.end(this));
                    if (f == HiddenFeature.SCREEN_RECORD) recordButton = button;
                }
            }
        }
    }

    @Override protected void onResume() { super.onResume(); refresh(); }

    private void refresh() {
        Shell.run(HiddenFeature.readAll(), output -> {
            if (writing || isDestroyed()) return;
            note.setText(output == null ? R.string.hidden_features_no_shizuku : R.string.hidden_features_info);
            if (recordButton != null) recordButton.setEnabled(output != null);
            switches.forEach((f, s) -> {
                Boolean on = f.parse(output);
                s.setEnabled(on != null);
                s.setChecked(Boolean.TRUE.equals(on));
            });
        });
    }

    /** Writes the setting, then sets every switch to the real value on the phone. */
    private void change(HiddenFeature f, boolean on) {
        writing = true;
        for (Switch s : switches.values()) s.setEnabled(false);
        Shell.run(f.writeCommand(on) + HiddenFeature.readAll(), output -> {
            writing = false;
            if (isDestroyed()) return;
            Boolean now = f.parse(output);
            if (now == null || now != on) toast(R.string.change_failed_named, getString(f.label));
            refresh();
        });
    }

    private void open(HiddenFeature f) {
        if (f == HiddenFeature.SCREEN_RECORD) Shell.run("cmd statusbar expand-settings", output -> { if (output == null) toast(R.string.shizuku_not_running); });
        else if (f == HiddenFeature.BLOCK_INTERNET) chooseApp();
        else if (!HiddenFeature.open(this, f.intent(this))) toast(R.string.open_failed, getString(f.label));
    }

    private void chooseApp() {
        PackageManager m = getPackageManager();
        Shell.background(() -> {
            Map<String, String> l = new TreeMap<>(Collator.getInstance());
            for (ResolveInfo r : m.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
                String p = r.activityInfo.packageName;
                try {
                    PackageInfo info = m.getPackageInfo(p, PackageManager.GET_PERMISSIONS);
                    if (info.requestedPermissions == null || !Arrays.asList(info.requestedPermissions).contains(Manifest.permission.INTERNET)) continue;
                    String label = info.applicationInfo.loadLabel(m).toString();
                    l.put(l.containsKey(label) && !p.equals(l.get(label)) ? label + " (" + p + ")" : label, p);
                } catch (PackageManager.NameNotFoundException ignored) { }
            }
            return l;
        }, l -> {
            if (isDestroyed()) return;
            String[] labels = l.keySet().toArray(new String[0]);
            new AlertDialog.Builder(this).setTitle(R.string.which_app).setItems(labels, (d, n) -> {
                Intent i = HiddenFeature.BLOCK_INTERNET.intent(this).setData(Uri.fromParts("package", l.get(labels[n]), null));
                if (!HiddenFeature.open(this, i)) toast(R.string.page_failed);
            }).setNegativeButton(R.string.cancel, null).show();
        });
    }
}
