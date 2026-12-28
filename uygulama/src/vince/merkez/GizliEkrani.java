package vince.merkez;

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

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.TreeMap;

public class GizliEkrani extends Sayfa {
    private final Map<Gizli, Switch> anahtarlar = new EnumMap<>(Gizli.class);
    private TextView uyari;
    private Button kayit;
    private boolean yaziliyor;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout ic = sayfa("Gizli özellikler");
        uyari = ekle(ic, yazi("Telefonda zaten var olan, menülerde zor bulunan özellikler.", 15, R.color.soluk, false));
        for (Gizli.Grup g : Gizli.Grup.values()) {
            LinearLayout k = null;
            for (Gizli z : Gizli.values()) {
                if (z.grup != g || !z.var(this)) continue;
                if (k == null) k = kart(ic, g.ad);
                LinearLayout s = satir(k, z.ad, z.aciklama);
                if (z.ayar != null) {
                    Switch a = anahtar(s, z.ad, ac -> degistir(z, ac));
                    a.setEnabled(false);
                    anahtarlar.put(z, a);
                    ((LinearLayout) s.getChildAt(0)).addView(dugme(z.dugme, () -> ac(z)),
                            new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
                } else if (z.dugme != null) {
                    sagDugme(s, z.dugme, () -> ac(z));
                    if (z == Gizli.KAYIT) kayit = (Button) s.getChildAt(1);
                }
            }
        }
    }

    @Override protected void onResume() { super.onResume(); yenile(); }

    private void yenile() {
        Yetki.calistir(Gizli.oku(), c -> {
            if (yaziliyor || isDestroyed()) return;
            uyari.setText(c == null ? "Anahtarlar için Shizuku çalışmalı. Düğmeler yine de açılır."
                    : "Telefonda zaten var olan, menülerde zor bulunan özellikler.");
            if (kayit != null) kayit.setEnabled(c != null);
            anahtarlar.forEach((z, a) -> {
                Boolean d = z.coz(c);
                a.setEnabled(d != null);
                a.setChecked(Boolean.TRUE.equals(d));
            });
        });
    }

    /** Yazar, sonra bütün anahtarları telefondaki gerçek değere göre düzeltir. */
    private void degistir(Gizli z, boolean ac) {
        yaziliyor = true;
        for (Switch a : anahtarlar.values()) a.setEnabled(false);
        Yetki.calistir(z.yaz(ac) + Gizli.oku(), c -> {
            yaziliyor = false;
            if (isDestroyed()) return;
            Boolean d = z.coz(c);
            if (d == null || d != ac) bildir(z.ad + " değiştirilemedi");
            yenile();
        });
    }

    private void ac(Gizli z) {
        if (z == Gizli.KAYIT) Yetki.calistir("cmd statusbar expand-settings", c -> { if (c == null) bildir("Shizuku çalışmıyor"); });
        else if (z == Gizli.INTERNET) uygulamaSec();
        else if (!z.ac(this, z.niyet(this))) bildir(z.ad + " açılamadı");
    }

    private void uygulamaSec() {
        PackageManager y = getPackageManager();
        Yetki.arkada(() -> {
            Map<String, String> l = new TreeMap<>(java.text.Collator.getInstance(new java.util.Locale("tr")));
            for (ResolveInfo r : y.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
                String p = r.activityInfo.packageName;
                try {
                    PackageInfo b = y.getPackageInfo(p, PackageManager.GET_PERMISSIONS);
                    if (b.requestedPermissions == null || !Arrays.asList(b.requestedPermissions).contains(Manifest.permission.INTERNET)) continue;
                    String ad = b.applicationInfo.loadLabel(y).toString();
                    l.put(l.containsKey(ad) && !p.equals(l.get(ad)) ? ad + " (" + p + ")" : ad, p);
                } catch (PackageManager.NameNotFoundException ignored) { }
            }
            return l;
        }, l -> {
            if (isDestroyed()) return;
            String[] ad = l.keySet().toArray(new String[0]);
            new AlertDialog.Builder(this).setTitle("Hangi uygulama?").setItems(ad, (x, n) -> {
                Intent i = Gizli.INTERNET.niyet(this).setData(Uri.fromParts("package", l.get(ad[n]), null));
                if (!Gizli.INTERNET.ac(this, i)) bildir("Sayfa açılamadı");
            }).setNegativeButton("Vazgeç", null).show();
        });
    }
}
