package vince.merkez;

import android.content.ComponentName;
import android.content.Context;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;

/** Hızlı ayarlar düğmesi: her dokunuş sıradaki moda geçer. */
public class GucDugmesi extends TileService {
    static void yenile(Context c) { requestListeningState(c, new ComponentName(c, GucDugmesi.class)); }

    @Override public void onStartListening() { goster(null); }

    @Override public void onClick() {
        Guc[] h = Guc.values();
        goster("…");
        Yetki.calistir(Guc.OKU, c -> {
            Guc simdi = Guc.coz(c);
            Guc yeni = h[((simdi == null ? Guc.TASARRUF : simdi).ordinal() + 1) % h.length];
            yeni.uygula(this, oldu -> {
                if (!oldu) Toast.makeText(this, "Önce Shizuku'yu başlat", Toast.LENGTH_LONG).show();
                goster(null);
            });
        });
    }

    private void goster(String gecici) {
        if (gecici != null) { yaz(Tile.STATE_ACTIVE, gecici); return; }
        Yetki.calistir(Guc.OKU, c -> {
            Guc g = Guc.coz(c);
            yaz(g == null ? Tile.STATE_INACTIVE : Tile.STATE_ACTIVE, g != null ? g.ad : Guc.sayilar(c) != null ? "Özel sınır" : "Yetki yok");
        });
    }

    private void yaz(int durum, String alt) {
        Tile t = getQsTile();
        if (t == null) return;
        t.setLabel(getString(R.string.guc_modu));
        t.setSubtitle(alt);
        t.setState(durum);
        t.updateTile();
    }
}
