package vince.merkez;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Insets;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

import rikka.shizuku.Shizuku;

public class AnaEkran extends Activity {
    private static final int BOSLUK = 16;

    private final Handler saat = new Handler(Looper.getMainLooper());
    private final Runnable tik = new Runnable() {
        // Sonraki okuma ancak bu okuma bitince sıraya girer; takılan komut kuyruğu doldurmaz.
        @Override public void run() { olcumuYenile(() -> { if (acik) saat.postDelayed(this, 2000); }); }
    };
    private final Shizuku.OnRequestPermissionResultListener izin = (kod, sonuc) -> hepsiniYenile();
    private final Shizuku.OnBinderReceivedListener geldi = this::hepsiniYenile;
    private final Shizuku.OnBinderDeadListener gitti = this::hepsiniYenile;

    private TextView yetki, olcum, bakim;
    private Button yetkiDugmesi, bakimDugmesi;
    private final Button[] gucler = new Button[Guc.values().length];
    private final TextView[] surumler = new TextView[Gomulu.values().length];
    private final Button[] uygulamalar = new Button[Gomulu.values().length];
    private final Switch[] ayarlar = new Switch[HizliAyar.values().length];
    private Button yukleyenler, pilDugmesi;
    private Switch ucParmak;
    private TextView bekci;
    /** Derleme telefonda sürer; ekran yeniden kurulsa da bilinmelidir. */
    private static boolean mesgul;
    private boolean ayarYaziliyor, acik;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout ic = new LinearLayout(this);
        ic.setOrientation(LinearLayout.VERTICAL);
        ScrollView kaydir = new ScrollView(this);
        kaydir.addView(ic);
        kaydir.setClipToPadding(false);
        kaydir.setOnApplyWindowInsetsListener((v, w) -> {
            Insets k = w.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(k.left + dp(BOSLUK), k.top + dp(BOSLUK), k.right + dp(BOSLUK), k.bottom + dp(BOSLUK));
            return WindowInsets.CONSUMED;
        });
        ic.addView(yazi(getString(R.string.ad), 28, R.color.yazi, true));

        LinearLayout k = kart(ic, "Yetki");
        yetki = ekle(k, yazi("", 15, R.color.soluk, false));
        yetkiDugmesi = ekle(k, dugme("", this::yetkiIste));

        k = kart(ic, "Güç modu");
        LinearLayout sira = new LinearLayout(this);
        for (Guc g : Guc.values()) {
            Button d = dugme(g.ad, () -> gucSec(g));
            d.setPadding(dp(4), 0, dp(4), 0);
            d.setSingleLine(true);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(48), 1);
            if (g.ordinal() > 0) p.setMarginStart(dp(8));
            sira.addView(d, p);
            gucler[g.ordinal()] = d;
        }
        k.addView(sira, aralikli());
        olcum = ekle(k, yazi("", 15, R.color.soluk, false));

        k = kart(ic, "Hızlı ayarlar");
        for (HizliAyar h : HizliAyar.values()) {
            LinearLayout satir = new LinearLayout(this);
            satir.setGravity(Gravity.CENTER_VERTICAL);
            satir.setMinimumHeight(dp(48));
            LinearLayout sol = new LinearLayout(this);
            sol.setOrientation(LinearLayout.VERTICAL);
            sol.addView(yazi(h.ad, 17, R.color.yazi, true));
            sol.addView(yazi(h.aciklama, 14, R.color.soluk, false));
            satir.addView(sol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            Switch a = new Switch(this);
            a.setContentDescription(h.ad);
            a.setMinHeight(dp(48));
            a.setPadding(dp(12), 0, 0, 0);
            a.setOnClickListener(v -> ayarDegistir(h, a.isChecked()));
            satir.addView(a);
            satir.setOnClickListener(v -> { if (a.isEnabled()) a.performClick(); });
            k.addView(satir, aralikli());
            ayarlar[h.ordinal()] = a;
        }
        yukleyenler = ekle(k, dugme("APK yükleyebilen uygulamalar", () -> Yukleyenler.goster(this)));
        ekle(k, dugme("SMS kodunu kopyala", () -> startActivity(new Intent(this, SmsKoduEkrani.class))));
        ekle(k, dugme("Gizli özellikler", () -> startActivity(new Intent(this, GizliEkrani.class))));

        k = kart(ic, "Ekran ve gizlilik");
        ucParmak = Arayuz.anahtar(k, "Üç parmakla ekran görüntüsü", "Üç parmağını aynı anda aşağı kaydır", this::ucParmakDegistir);
        ekle(k, dugme("Uygulama kilidi", () -> startActivity(new Intent(this, KilitAyari.class))));
        bekci = ekle(k, yazi("", 14, R.color.soluk, false));
        k = kart(ic, "Pil");
        pilDugmesi = ekle(k, dugme("Pil koruması", () -> startActivity(new Intent(this, PilEkrani.class))));
        ekle(k, dugme("Şarj bilgisi", () -> SarjAyar.goster(this)));

        k = kart(ic, "Uygulamalar");
        for (Gomulu g : Gomulu.values()) {
            LinearLayout satir = new LinearLayout(this);
            satir.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout sol = new LinearLayout(this);
            sol.setOrientation(LinearLayout.VERTICAL);
            sol.addView(yazi(g.ad, 17, R.color.yazi, true));
            TextView s = yazi("", 14, R.color.soluk, false);
            sol.addView(s);
            satir.addView(sol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            Button d = dugme("", () -> uygulamaAc(g));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(48));
            p.setMarginStart(dp(12));
            satir.addView(d, p);
            k.addView(satir, aralikli());
            surumler[g.ordinal()] = s;
            uygulamalar[g.ordinal()] = d;
        }

        k = kart(ic, "Aramalar");
        ekle(k, yazi("İstenmeyen aramaları kendi kurallarınla sustur veya reddet.", 15, R.color.soluk, false));
        ekle(k, dugme("Arama süzgeci", () -> startActivity(new Intent(this, SuzgecEkrani.class))));

        k = kart(ic, "Bakım");
        bakim = ekle(k, yazi("Uygulamaları kullanımına göre yeniden derler, açılışlar hızlanır. Birkaç dakika sürer.",
                15, R.color.soluk, false));
        bakimDugmesi = ekle(k, dugme("Uygulamaları hızlandır", this::hizlandir));
        setContentView(kaydir);
        if (mesgul) {
            bakim.setText("Derleniyor. Uygulamadan çıkabilirsin.");
            derlemeyiYokla();
        }

        Shizuku.addRequestPermissionResultListener(izin);
        Shizuku.addBinderReceivedListener(geldi);
        Shizuku.addBinderDeadListener(gitti);
    }

    @Override protected void onDestroy() {
        Shizuku.removeRequestPermissionResultListener(izin);
        Shizuku.removeBinderReceivedListener(geldi);
        Shizuku.removeBinderDeadListener(gitti);
        super.onDestroy();
    }

    @Override protected void onResume() {
        super.onResume();
        Yetki.rootuYenidenSor();
        SarjIsi.hemen(this);
        hepsiniYenile();
        acik = true;
        saat.removeCallbacks(tik);
        saat.post(tik);
        KurulumSonucu.dinleyen = this::hepsiniYenile;
    }

    @Override protected void onPause() {
        acik = false;
        saat.removeCallbacks(tik);
        KurulumSonucu.dinleyen = null;
        super.onPause();
    }

    private void hepsiniYenile() {
        runOnUiThread(() -> {
            for (Gomulu g : Gomulu.values()) {
                PackageInfo p = g.kurulu(this);
                surumler[g.ordinal()].setText(p == null ? g.aciklama : "Sürüm " + p.versionName);
                uygulamalar[g.ordinal()].setText(p == null ? "Kur" : "Aç");
            }
            Yetki.arkada(Yetki::durum, d -> {
                boolean calisiyor = Yetki.shizukuCalisiyor();
                yetki.setText(d == Yetki.ROOT ? "Root ile çalışıyor"
                        : d == Yetki.SHIZUKU ? "Shizuku ile çalışıyor"
                        : calisiyor ? "Shizuku çalışıyor, bu uygulamaya izin verilmedi"
                        : Gomulu.SHIZUKU.kurulu(this) != null ? "Shizuku kurulu ama başlatılmadı"
                        : "Güç modları için Shizuku kurulmalı");
                yetkiDugmesi.setText(calisiyor ? "İzin ver" : Gomulu.SHIZUKU.kurulu(this) != null ? "Shizuku'yu aç" : "Shizuku'yu kur");
                yetkiDugmesi.setVisibility(d == Yetki.YOK ? View.VISIBLE : View.GONE);
                bakimDugmesi.setEnabled(d != Yetki.YOK && !mesgul);
                for (Button x : gucler) x.setEnabled(d != Yetki.YOK);
                yukleyenler.setEnabled(d != Yetki.YOK);
                pilDugmesi.setEnabled(d != Yetki.YOK);
                ayarlariYenile();
                bekciyiYenile();
                olcumuYenile();
            });
        });
    }

    private void ayarlariYenile() {
        Yetki.calistir(HizliAyar.oku(), c -> {
            if (ayarYaziliyor) return;
            boolean[] a = HizliAyar.coz(c);
            for (HizliAyar h : HizliAyar.values()) {
                ayarlar[h.ordinal()].setEnabled(a != null);
                if (a != null) ayarlar[h.ordinal()].setChecked(a[h.ordinal()]);
            }
        });
    }

    /** Yazar, sonra bütün anahtarları telefondaki gerçek değere göre düzeltir. */
    private void ayarDegistir(HizliAyar h, boolean ac) {
        ayarYaziliyor = true;
        for (Switch x : ayarlar) x.setEnabled(false);
        Yetki.calistir(h.yaz(ac) + HizliAyar.oku(), c -> {
            ayarYaziliyor = false;
            boolean[] a = HizliAyar.coz(c);
            // Android kablosuz hata ayıklamada ağ için kendi onayını ister; değer onaydan sonra değişir.
            boolean onayda = h == HizliAyar.KABLOSUZ && ac && a != null;
            if (!onayda && (a == null || a[h.ordinal()] != ac)) bildir(h.ad + " değiştirilemedi");
            ayarlariYenile();
        });
    }

    private void bekciyiYenile() {
        ucParmak.setChecked(BekciBag.ucParmak(this));
        ucParmak.setEnabled(Yetki.shizukuIzinli() || ucParmak.isChecked());
        Yetki.arkada(() -> BekciBag.sorun(this), s -> {
            bekci.setText(s);
            bekci.setVisibility(s == null ? View.GONE : View.VISIBLE);
        });
    }

    private void ucParmakDegistir() {
        BekciBag.ucParmak(this, ucParmak.isChecked());
        saat.postDelayed(this::bekciyiYenile, 2500);
    }

    private void yetkiIste() {
        if (Yetki.shizukuCalisiyor()) {
            if (Shizuku.shouldShowRequestPermissionRationale()) uygulamaAc(Gomulu.SHIZUKU);
            else Shizuku.requestPermission(1);
        } else uygulamaAc(Gomulu.SHIZUKU);
    }

    private void gucSec(Guc g) {
        g.uygula(this, oldu -> {
            if (!oldu) bildir(g.ad + " moduna geçilemedi. ROM güncellendiyse güç modu dosyası yeniden kurulmalı.");
            olcumuYenile();
        });
    }

    private void olcumuYenile() { olcumuYenile(() -> { }); }

    private void olcumuYenile(Runnable sonra) {
        Yetki.calistir(Guc.OKU, c -> {
            sonra.run();
            int[] s = Guc.sayilar(c);
            Guc simdi = Guc.coz(c);
            for (Guc g : Guc.values()) boya(gucler[g.ordinal()], g == simdi);
            Intent p = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            String pil = p == null ? "" : String.format(new Locale("tr"), "Pil %%%d, %.1f °C",
                    p.getIntExtra(BatteryManager.EXTRA_LEVEL, 0), p.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f);
            olcum.setText(s == null ? pil : String.format(new Locale("tr"), "İşlemci %d MHz (sınır %d - %d)\n%s",
                    s[2] / 1000, s[0] / 1000, s[1] / 1000, pil));
        });
    }

    private void uygulamaAc(Gomulu g) {
        if (g.kurulu(this) != null) {
            Intent i = getPackageManager().getLaunchIntentForPackage(g.paket);
            if (i != null) startActivity(i); else bildir(g.ad + " açılamadı");
            return;
        }
        Button d = uygulamalar[g.ordinal()];
        d.setEnabled(false);
        Yetki.arkada(() -> {
            try { g.kur(this); return null; } catch (Exception e) { return String.valueOf(e.getMessage()); }
        }, hata -> {
            d.setEnabled(true);
            if (hata != null) bildir(g.ad + " kurulamadı: " + hata);
        });
    }

    private void hizlandir() {
        new AlertDialog.Builder(this).setTitle("Uygulamalar hızlandırılsın mı?")
                .setMessage("Telefon birkaç dakika ısınabilir ve yavaşlayabilir. Şarjdayken yapman daha iyi olur.")
                .setNegativeButton("Vazgeç", null)
                .setPositiveButton("Başlat", (x, y) -> {
                    mesgul = true;
                    bakimDugmesi.setEnabled(false);
                    bakim.setText("Derleniyor. Uygulamadan çıkabilirsin.");
                    // Güç modu düğmeleri beklemesin diye komut arka planda sürer, bitişi ayrıca yoklanır.
                    Yetki.calistir("rm -f /data/local/tmp/vince-derle; "
                            + "(cmd package compile -m speed-profile -a >/dev/null 2>&1; echo $? > /data/local/tmp/vince-derle) "
                            + ">/dev/null 2>&1 & echo basladi", c -> saat.postDelayed(this::derlemeyiYokla, 5000));
                }).show();
    }

    private void derlemeyiYokla() {
        if (isDestroyed()) return;
        Yetki.calistir("cat /data/local/tmp/vince-derle 2>/dev/null || echo suruyor", c -> {
            String s = c == null ? "" : c.trim();
            if (s.equals("suruyor")) { saat.postDelayed(this::derlemeyiYokla, 5000); return; }
            mesgul = false;
            bakim.setText(s.equals("0") ? "Tamamlandı." : "Tamamlanamadı. Shizuku çalışıyorsa yeniden dene.");
            hepsiniYenile();
        });
    }

    private void bildir(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    private LinearLayout kart(LinearLayout ust, String baslik) {
        LinearLayout k = new LinearLayout(this);
        k.setOrientation(LinearLayout.VERTICAL);
        k.setPadding(dp(BOSLUK), dp(BOSLUK), dp(BOSLUK), dp(BOSLUK));
        k.setBackground(zemin(R.color.kart, 20));
        k.addView(yazi(baslik, 20, R.color.yazi, true));
        ust.addView(k, aralikli());
        return k;
    }

    private <T extends View> T ekle(LinearLayout k, T v) { k.addView(v, aralikli()); return v; }

    private LinearLayout.LayoutParams aralikli() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(12);
        return p;
    }

    private TextView yazi(String s, int boy, int renk, boolean kalin) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(boy);
        t.setTextColor(getColor(renk));
        if (kalin) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        return t;
    }

    private Button dugme(String s, Runnable is) {
        Button d = new Button(this);
        d.setText(s);
        d.setAllCaps(false);
        d.setTextSize(15);
        d.setMinHeight(dp(48));
        d.setMinWidth(0);
        d.setMinimumWidth(0);
        d.setPadding(dp(16), 0, dp(16), 0);
        d.setStateListAnimator(null);
        d.setOnClickListener(v -> is.run());
        boya(d, false);
        return d;
    }

    private void boya(Button d, boolean secili) {
        d.setSelected(secili);
        d.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x33808080),
                zemin(secili ? R.color.vurgu : R.color.dugme, 14), null));
        d.setTextColor(new android.content.res.ColorStateList(
                new int[][]{{-android.R.attr.state_enabled}, {}},
                new int[]{getColor(R.color.soluk), getColor(secili ? R.color.vurgu_yazi : R.color.yazi)}));
    }

    private GradientDrawable zemin(int renk, int kose) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(getColor(renk));
        g.setCornerRadius(dp(kose));
        return g;
    }

    private int dp(int d) { return Math.round(d * getResources().getDisplayMetrics().density); }
}
