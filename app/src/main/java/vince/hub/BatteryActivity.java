package vince.hub;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Insets;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Collator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Choose an app, then one of three battery levels. */
public class BatteryActivity extends Activity {
    private static final int[] LEVELS = {R.string.level_normal, R.string.level_save, R.string.level_strict};
    private static final int[] LEVEL_INFO = {R.string.level_normal_info, R.string.level_save_info, R.string.level_strict_info};

    private final List<BatteryGuard.App> apps = new ArrayList<>();
    private TextView status;
    private boolean busy;

    private final BaseAdapter adapter = new BaseAdapter() {
        @Override public int getCount() { return apps.size(); }
        @Override public Object getItem(int i) { return apps.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int i, View v, ViewGroup parent) {
            LinearLayout row = (LinearLayout) v;
            if (row == null) {
                Activity a = BatteryActivity.this;
                row = Ui.column(a);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setMinimumHeight(Ui.dp(a, 64));
                row.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8));
                row.addView(Ui.text(a, "", 17, R.color.text, true));
                row.addView(Ui.text(a, "", 14, R.color.muted, false));
            }
            BatteryGuard.App x = apps.get(i);
            TextView info = (TextView) row.getChildAt(1);
            ((TextView) row.getChildAt(0)).setText(x.label);
            info.setText(summary(x));
            info.setTextColor(getColor(x.saved != null ? R.color.accent : R.color.muted));
            return row;
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout content = Ui.column(this);
        content.setOnApplyWindowInsetsListener((v, w) -> {
            Insets i = w.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            int p = Ui.dp(this, 16);
            v.setPadding(i.left + p, i.top + p, i.right + p, i.bottom);
            return WindowInsets.CONSUMED;
        });
        content.addView(Ui.text(this, getString(R.string.battery_protection), 28, R.color.text, true));
        status = Ui.muted(this, 0);
        status.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        content.addView(status);
        ListView list = new ListView(this);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, v, i, id) -> choose(apps.get(i)));
        content.addView(list, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(content);
    }

    @Override protected void onResume() { super.onResume(); if (!busy) refresh(); }

    private void refresh() {
        if (apps.isEmpty()) status.setText(R.string.reading);
        BatteryGuard.list(this, l -> {
            if (isDestroyed() || busy) return;
            if (l == null) { status.setText(R.string.battery_unreadable); return; }
            Map<Integer, Double> before = new HashMap<>();
            for (BatteryGuard.App x : apps) before.put(x.uid, x.backgroundMah);
            for (BatteryGuard.App x : l) x.backgroundMah = before.getOrDefault(x.uid, 0.0);
            boolean first = apps.isEmpty();
            apps.clear();
            apps.addAll(l);
            sort();
            if (first) readUsage();
        });
    }

    /** The list shows at once; the usage order follows if it can be read. */
    private void readUsage() {
        Shell.run(BatteryRules.USAGE, output -> {
            if (isDestroyed()) return;
            Map<Integer, Double> m = BatteryRules.usage(output);
            for (BatteryGuard.App x : apps) x.backgroundMah = m.getOrDefault(x.uid, 0.0);
            sort();
        });
    }

    private void sort() {
        boolean measured = apps.stream().filter(x -> x.backgroundMah > 0).count() >= 3;
        Collator names = Collator.getInstance();
        apps.sort((a, b) -> {
            if ((a.saved != null) != (b.saved != null)) return a.saved != null ? -1 : 1;
            int k = measured ? Double.compare(b.backgroundMah, a.backgroundMah) : 0;
            return k != 0 ? k : names.compare(a.label, b.label);
        });
        status.setText(measured ? R.string.battery_sorted : R.string.battery_hint);
        adapter.notifyDataSetChanged();
    }

    private String summary(BatteryGuard.App x) {
        String s = getString(x.saved != null ? LEVELS[x.saved.level] : x.state.restricted ? R.string.restricted_by_android : R.string.level_normal);
        if (x.saved != null && x.saved.level == BatteryRules.NORMAL) s = getString(R.string.normal_pending);
        else if (x.saved != null && BatteryRules.match(x.saved, x.state) != BatteryRules.FULL) s = getString(R.string.level_pending, s);
        return x.backgroundMah > 0 ? getString(R.string.background_usage, s, x.backgroundMah) : s;
    }

    private void choose(BatteryGuard.App x) {
        if (busy) return;
        CharSequence[] items = new CharSequence[LEVELS.length];
        for (int i = 0; i < items.length; i++) items[i] = getString(LEVELS[i]) + "\n" + getString(LEVEL_INFO[i]);
        new AlertDialog.Builder(this).setTitle(x.label)
                .setSingleChoiceItems(items, x.saved == null ? BatteryRules.NORMAL : x.saved.level, (d, i) -> {
                    d.dismiss();
                    if (i == BatteryRules.STRICT) warn(x);
                    else if (i != BatteryRules.NORMAL || x.saved != null) apply(x, i);
                })
                .setNegativeButton(R.string.cancel, null).show();
    }

    private void warn(BatteryGuard.App x) {
        int warning = BatteryRules.warning(x.pkg, x.label, x.alarm, x.listener);
        new AlertDialog.Builder(this).setTitle(warning == 0 ? x.label : getString(R.string.strict_careful, x.label))
                .setMessage((warning == 0 ? "" : getString(warning) + "\n\n") + getString(R.string.strict_info))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(warning == 0 ? R.string.apply : R.string.apply_anyway, (d, i) -> apply(x, BatteryRules.STRICT)).show();
    }

    private void apply(BatteryGuard.App x, int level) {
        busy = true;
        status.setText(getString(R.string.applying, x.label));
        BatteryGuard.apply(this, x, level, result -> {
            busy = false;
            if (isDestroyed()) return;
            sort();
            String m = result == BatteryRules.NONE ? getString(R.string.apply_failed)
                    : level == BatteryRules.NORMAL ? getString(R.string.normal_restored)
                    : result == BatteryRules.PARTIAL ? getString(R.string.apply_partial)
                    : getString(R.string.applied, getString(LEVELS[level]));
            Toast.makeText(this, x.label + ": " + m, Toast.LENGTH_LONG).show();
        });
    }
}
