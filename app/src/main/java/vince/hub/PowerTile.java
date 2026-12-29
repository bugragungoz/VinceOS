package vince.hub;

import android.content.ComponentName;
import android.content.Context;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;

/** Quick settings tile; each tap switches to the next mode. */
public class PowerTile extends TileService {
    static void refresh(Context c) { requestListeningState(c, new ComponentName(c, PowerTile.class)); }

    @Override public void onStartListening() { show(); }

    @Override public void onClick() {
        PowerMode[] modes = PowerMode.values();
        update(Tile.STATE_ACTIVE, "…");
        Shell.run(PowerMode.READ, output -> {
            PowerMode current = PowerMode.parse(output);
            PowerMode next = modes[((current == null ? PowerMode.SAVER : current).ordinal() + 1) % modes.length];
            next.apply(this, done -> {
                if (!done) Toast.makeText(this, output == null ? getString(R.string.start_shizuku_first)
                        : getString(R.string.power_failed, getString(next.label)), Toast.LENGTH_LONG).show();
                show();
            });
        });
    }

    private void show() {
        Shell.run(PowerMode.READ, output -> {
            PowerMode m = PowerMode.parse(output);
            update(m == null ? Tile.STATE_INACTIVE : Tile.STATE_ACTIVE, getString(m != null ? m.label
                    : PowerMode.frequencies(output) != null ? R.string.power_custom : R.string.no_access));
        });
    }

    private void update(int state, String subtitle) {
        Tile t = getQsTile();
        if (t == null) return;
        t.setLabel(getString(R.string.power_mode));
        t.setSubtitle(subtitle);
        t.setState(state);
        t.updateTile();
    }
}
