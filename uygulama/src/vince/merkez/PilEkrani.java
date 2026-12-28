package vince.merkez;

import android.app.Activity;
import android.app.AlertDialog;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Uygulama seçtirir, seçilene üç pil seviyesinden birini verir. */
public class PilEkrani extends Activity {
    private static final String[] AD = {"Normal", "Koru", "Aşırı koru"};
    private static final String[] ACIKLAMA = {
            "Uygulamanın ilk ayarına döner.",
            "Arka plan işleri, eşitleme ve internet seyrekleşir. Anlık (yüksek öncelikli) bildirimler gelir, öbürleri gecikebilir.",
            "Bildirimler, eşitleme ve alarmlar DURUR ya da çok gecikir. Arkada kalan uygulama kapatılır; sen açana dek çalışmaz."};

    private final List<Pil.Uyg> liste = new ArrayList<>();
    private TextView durum;
    private boolean mesgul;

    private final BaseAdapter bagla = new BaseAdapter() {
        @Override public int getCount() { return liste.size(); }
        @Override public Object getItem(int i) { return liste.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int i, View v, ViewGroup ust) {
            LinearLayout s = (LinearLayout) v;
            if (s == null) {
                s = new LinearLayout(PilEkrani.this);
                s.setOrientation(LinearLayout.VERTICAL);
                s.setGravity(Gravity.CENTER_VERTICAL);
                s.setMinimumHeight(dp(64));
                s.setPadding(0, dp(8), 0, dp(8));
                s.addView(yazi(17, R.color.yazi));
                s.addView(yazi(14, R.color.soluk));
            }
            Pil.Uyg x = liste.get(i);
            TextView alt = (TextView) s.getChildAt(1);
            ((TextView) s.getChildAt(0)).setText(x.ad);
            alt.setText(ozet(x));
            alt.setTextColor(getColor(x.kayit != null ? R.color.vurgu : R.color.soluk));
            return s;
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout ic = new LinearLayout(this);
        ic.setOrientation(LinearLayout.VERTICAL);
        ic.setOnApplyWindowInsetsListener((v, w) -> {
            android.graphics.Insets k = w.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(k.left + dp(16), k.top + dp(16), k.right + dp(16), k.bottom);
            return WindowInsets.CONSUMED;
        });
        TextView baslik = yazi(28, R.color.yazi);
        baslik.setText("Pil koruması");
        ic.addView(baslik);
        durum = yazi(15, R.color.soluk);
        durum.setPadding(0, dp(8), 0, dp(8));
        ic.addView(durum);
        ListView l = new ListView(this);
        l.setAdapter(bagla);
        l.setOnItemClickListener((a, v, i, id) -> sec(liste.get(i)));
        ic.addView(l, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(ic);
    }

    @Override protected void onResume() { super.onResume(); if (!mesgul) yenile(); }

    private void yenile() {
        if (liste.isEmpty()) durum.setText("Okunuyor…");
        Pil.listele(this, l -> {
            if (isDestroyed() || mesgul) return;
            if (l == null) { durum.setText("Okunamadı. Shizuku çalışıyor ve izinli olmalı."); return; }
            Map<Integer, Double> once = new java.util.HashMap<>();
            for (Pil.Uyg x : liste) once.put(x.uid, x.arkaplan);
            for (Pil.Uyg x : l) x.arkaplan = once.getOrDefault(x.uid, 0.0);
            boolean ilk = liste.isEmpty();
            liste.clear();
            liste.addAll(l);
            sirala();
            if (ilk) kullanimiOku();
        });
    }

    /** Liste hemen görünür; pil sırası okunabilirse sonradan gelir. */
    private void kullanimiOku() {
        Yetki.calistir(PilKural.KULLANIM, c -> {
            if (isDestroyed()) return;
            Map<Integer, Double> m = PilKural.kullanim(c);
            for (Pil.Uyg x : liste) x.arkaplan = m.getOrDefault(x.uid, 0.0);
            sirala();
        });
    }

    private void sirala() {
        boolean olcum = liste.stream().filter(x -> x.arkaplan > 0).count() >= 3;
        liste.sort((a, b) -> {
            if ((a.kayit != null) != (b.kayit != null)) return a.kayit != null ? -1 : 1;
            int k = olcum ? Double.compare(b.arkaplan, a.arkaplan) : 0;
            return k != 0 ? k : a.ad.compareToIgnoreCase(b.ad);
        });
        durum.setText(olcum ? "Üstte korunanlar, sonra son tam şarjdan beri arkada en çok pil harcayanlar (Android'in tahmini)."
                : "Bir uygulamaya dokunup seviyesini seç.");
        bagla.notifyDataSetChanged();
    }

    private String ozet(Pil.Uyg x) {
        String s = x.kayit == null ? x.durum.kisitli ? "Android ayarında kısıtlı" : AD[0] : AD[x.kayit.seviye];
        if (x.kayit != null && x.kayit.seviye == PilKural.NORMAL) s = "Normal'e dönüş tamamlanmadı";
        else if (x.kayit != null && PilKural.uygun(x.kayit, x.durum) != PilKural.TAM) s += " (telefon boşta kalınca yenilenir)";
        return x.arkaplan > 0 ? s + String.format(new java.util.Locale("tr"), ", arkada %.1f mAh", x.arkaplan) : s;
    }

    private void sec(Pil.Uyg x) {
        if (mesgul) return;
        CharSequence[] s = new CharSequence[AD.length];
        for (int i = 0; i < s.length; i++) s[i] = AD[i] + "\n" + ACIKLAMA[i];
        new AlertDialog.Builder(this).setTitle(x.ad)
                .setSingleChoiceItems(s, x.kayit == null ? PilKural.NORMAL : x.kayit.seviye, (d, i) -> {
                    d.dismiss();
                    if (i == PilKural.ASIRI) uyar(x);
                    else if (i != PilKural.NORMAL || x.kayit != null) uygula(x, i);
                })
                .setNegativeButton("Vazgeç", null).show();
    }

    private void uyar(Pil.Uyg x) {
        String u = PilKural.uyari(x.paket, x.ad, x.alarm, x.dinleyen);
        new AlertDialog.Builder(this).setTitle((u == null ? "" : "Dikkat: ") + x.ad)
                .setMessage((u == null ? "" : u + "\n\n") + "Aşırı korumada bu uygulamanın bildirimleri, eşitlemesi ve alarmları durur ya da çok "
                        + "gecikir. Pil muafiyeti varsa kaldırılır. İstediğin an Normal'e döndürebilirsin.")
                .setNegativeButton("Vazgeç", null)
                .setPositiveButton(u == null ? "Uygula" : "Yine de uygula", (d, i) -> uygula(x, PilKural.ASIRI)).show();
    }

    private void uygula(Pil.Uyg x, int seviye) {
        mesgul = true;
        durum.setText(x.ad + " ayarlanıyor…");
        Pil.uygula(this, x, seviye, s -> {
            mesgul = false;
            if (isDestroyed()) return;
            sirala();
            String m = s == PilKural.YOK ? "Uygulanamadı. Shizuku çalışıyor mu?"
                    : seviye == PilKural.NORMAL ? "İlk ayarına döndü. Bildirimlerin tam gelmesi için uygulamayı bir kez aç."
                    : s == PilKural.KISMEN ? "Kısmen uygulandı. Widget, arka plan konumu ya da tam alarm izni olduğu için Android uygulamayı daha çok kısamıyor."
                    : AD[seviye] + " uygulandı.";
            Toast.makeText(this, x.ad + ": " + m, Toast.LENGTH_LONG).show();
        });
    }

    private TextView yazi(int boy, int renk) {
        TextView t = new TextView(this);
        t.setTextSize(boy);
        t.setTextColor(getColor(renk));
        if (renk == R.color.yazi) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        return t;
    }

    private int dp(int d) { return Math.round(d * getResources().getDisplayMetrics().density); }
}
