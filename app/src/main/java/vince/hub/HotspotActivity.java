package vince.hub;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Arrays;

/** Who is on the phone's hotspot, and a button to throw a device out. */
public class HotspotActivity extends PageActivity {
    private final Handler clock = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::refresh;
    private TextView state;
    private LinearLayout connected, blocked;
    private String[] shown;
    private boolean visible;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout content = page(R.string.hs_title), card = Ui.panel(content);
        LinearLayout row = Ui.link(card, getString(R.string.hs_settings), getString(R.string.reading),
                () -> open(new Intent("com.android.settings.WIFI_TETHER_SETTINGS")));
        state = (TextView) ((LinearLayout) row.getChildAt(0)).getChildAt(1);
        connected = Ui.column(this);
        Ui.card(content, R.string.hs_connected).addView(connected);
        blocked = Ui.column(this);
        card = Ui.card(content, R.string.hs_blocked);
        card.addView(blocked);
        Ui.add(card, Ui.muted(this, R.string.hs_note));
    }

    @Override protected void onResume() { super.onResume(); visible = true; refresh(); }

    @Override protected void onPause() { visible = false; clock.removeCallbacks(tick); super.onPause(); }

    private void refresh() {
        clock.removeCallbacks(tick);
        Shell.background(Shell::hotspot, now -> {
            if (isDestroyed()) return;
            show(now);
            clock.removeCallbacks(tick);
            if (visible) clock.postDelayed(tick, 3000);
        });
    }

    private void show(String[] now) {
        // A list built anew every three seconds would take the focus away from a screen reader.
        if (now != null && Arrays.equals(now, shown)) return;
        shown = now;
        state.setText(now == null ? R.string.shizuku_no_access : now[0].equals("on") ? R.string.hs_on : R.string.hs_off);
        connected.removeAllViews();
        blocked.removeAllViews();
        for (int i = 1; now != null && i < now.length; i++) {
            String[] d = now[i].split(" ", 3);
            boolean in = d[1].equals("+");
            String name = d[2].isEmpty() ? names().getString(d[0], "") : d[2], title = name.isEmpty() ? getString(R.string.hs_unnamed) : name;
            Ui.rowButton(Ui.row(in ? connected : blocked, title, d[0]), title, in ? R.string.hs_block : R.string.hs_allow, () -> block(d[0], name, in));
        }
        if (connected.getChildCount() == 0) Ui.add(connected, Ui.muted(this, R.string.hs_nobody));
        if (blocked.getChildCount() == 0) Ui.add(blocked, Ui.muted(this, R.string.hs_none_blocked));
    }

    private SharedPreferences names() { return getSharedPreferences("hotspot", MODE_PRIVATE); }

    private void block(String mac, String name, boolean on) {
        Shell.background(() -> Shell.blockClient(mac, on), done -> {
            // A blocked device is not connected, so the phone no longer knows its name.
            if (done) { if (on) names().edit().putString(mac, name).apply(); else names().edit().remove(mac).apply(); }
            if (isDestroyed()) return;
            if (!done) toast(R.string.change_failed_named, name.isEmpty() ? mac : name);
            refresh();
        });
    }
}
