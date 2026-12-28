package vince.merkez;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/** Şarj bilgisi ayarları: anahtar, uyarı sınırları, LineageOS şarj sınırına kısayol. */
final class SarjAyar {
    private static final String GECIKME = "battery_charging_state_update_delay";

    private SarjAyar() {}

    static void goster(Activity a) {
        SharedPreferences s = a.getSharedPreferences("sarj", Activity.MODE_PRIVATE);
        int b = Math.round(20 * a.getResources().getDisplayMetrics().density);
        LinearLayout k = new LinearLayout(a);
        k.setOrientation(LinearLayout.VERTICAL);
        k.setPadding(b, b / 2, b, 0);
        Switch ac = new Switch(a);
        ac.setText("Şarjdayken bildirimde göster");
        ac.setTextSize(17);
        ac.setMinHeight(b * 12 / 5);
        ac.setChecked(SarjIsi.acik(a));
        ac.setOnClickListener(v -> degistir(a, ac, ac.isChecked()));
        k.addView(ac);
        TextView t = new TextView(a);
        t.setText("Akım, güç, ısı ve kalan süre. Yalnız fiş takılıyken çalışır. Fişten sonra pil %1 artınca başlar; hemen görmek için "
                + "Vince'i aç. Pil çok azken biraz dolmasını bekler. Bunun için Android'in \"şarj oluyor\" kararı 15 dakika beklemez; "
                + "başka uygulamaların şarj işleri de daha erken başlar.");
        k.addView(t);
        cubuk(a, k, s, "hedef", "Uyarı seviyesi: %%%d", 60, 100, 80);
        cubuk(a, k, s, "isi", "Isı uyarısı: %d °C", 38, 55, 45);
        new AlertDialog.Builder(a).setTitle("Şarj bilgisi").setView(k).setPositiveButton("Tamam", null)
                .setNeutralButton("Şarj sınırı", (d, i) -> {
                    try { a.startActivity(new Intent("org.lineageos.lineageparts.CHARGING_CONTROL_SETTINGS")); }
                    catch (ActivityNotFoundException | SecurityException e) { bildir(a, "Bu telefonda şarj sınırı ayarı yok"); }
                }).show();
    }

    private static void cubuk(Activity a, LinearLayout k, SharedPreferences s, String anahtar, String bicim, int alt, int ust, int ilk) {
        TextView t = new TextView(a);
        t.setTextSize(15);
        t.setPadding(0, k.getPaddingTop() * 2, 0, 0);
        SeekBar c = new SeekBar(a);
        c.setMin(alt);
        c.setMax(ust);
        c.setProgress(s.getInt(anahtar, ilk));
        t.setText(String.format(bicim, c.getProgress()));
        c.setContentDescription(t.getText());
        c.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar x, int d, boolean elle) {
                t.setText(String.format(bicim, d));
                x.setContentDescription(t.getText());
                s.edit().putInt(anahtar, d).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar x) { }
            @Override public void onStopTrackingTouch(SeekBar x) { }
        });
        k.addView(t);
        k.addView(c);
    }

    private static void degistir(Activity a, Switch d, boolean ac) {
        SharedPreferences s = a.getSharedPreferences("sarj", Activity.MODE_PRIVATE);
        if (ac && a.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            d.setChecked(false);
            if (s.getBoolean("izin_soruldu", false) && !a.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))
                a.startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, a.getPackageName()));
            else a.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 72);
            s.edit().putBoolean("izin_soruldu", true).apply();
            bildir(a, "Bildirim izni verip anahtarı yeniden aç");
            return;
        }
        d.setEnabled(false);
        String oku = "settings get global " + GECIKME;
        Yetki.calistir(oku, eski -> {
            String e = eski == null ? "" : eski.trim();
            if (!e.matches("null|-?\\d{1,9}")) {
                d.setEnabled(true);
                d.setChecked(!ac);
                bildir(a, "Shizuku gerekli");
                return;
            }
            if (ac && !s.contains("gecikme")) s.edit().putString("gecikme", e).commit();
            String ilk = s.getString("gecikme", "null");
            String yeni = ac ? "1000" : ilk;
            Yetki.calistir((yeni.equals("null") ? "settings delete global " + GECIKME : "settings put global " + GECIKME + " " + yeni)
                    + " >/dev/null; " + oku, son -> {
                d.setEnabled(true);
                if (son == null || !son.trim().equals(yeni)) {
                    d.setChecked(!ac);
                    bildir(a, "Değiştirilemedi");
                    return;
                }
                SharedPreferences.Editor y = s.edit().putBoolean("acik", ac);
                if (!ac) y.remove("gecikme");
                y.commit();
                SarjIsi.kur(a);
                if (ac) SarjIsi.hemen(a); else a.stopService(new Intent(a, SarjServisi.class));
            });
        });
    }

    private static void bildir(Activity a, String s) { Toast.makeText(a, s, Toast.LENGTH_LONG).show(); }
}
