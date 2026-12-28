package vince.merkez;

import android.app.Activity;
import android.app.role.RoleManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.text.DateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Telefon uygulamasının ayarlarından da açılır. Dışarıya açık olduğu için gelen intent'in içeriği hiç okunmaz. */
public class SuzgecEkrani extends Activity {
    private static final int BOSLUK = 16;

    private TextView durum;
    private Button rolDugmesi;
    private EditText giris;
    private LinearLayout engeller, izinliler, sonlar;
    private View izinKarti;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout ic = dikey();
        ScrollView kaydir = new ScrollView(this);
        kaydir.addView(ic);
        kaydir.setClipToPadding(false);
        kaydir.setFilterTouchesWhenObscured(true);
        kaydir.setOnApplyWindowInsetsListener((v, w) -> {
            Insets k = w.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            v.setPadding(k.left + dp(BOSLUK), k.top + dp(BOSLUK), k.right + dp(BOSLUK), k.bottom + dp(BOSLUK));
            return WindowInsets.CONSUMED;
        });
        ic.addView(yazi("Arama süzgeci", 28, R.color.yazi, true));

        LinearLayout k = kart(ic, "Durum");
        durum = ekle(k, yazi("", 15, R.color.soluk, false));
        rolDugmesi = ekle(k, dugme("", this::rolIste));

        k = kart(ic, "Kurallar");
        ekle(k, yazi("Susturulan arama çalmaz, cevapsız arama olarak görünür. Reddedilen arama hemen kapanır ve bildirim çıkarmaz.\n"
                + "Rehberindekiler ve acil çağrılar engellenmez. 3 dakika içinde yeniden arayan, engel listende değilse geçer. "
                + "112'yi aradıktan sonra 48 saat hiçbir arama engellenmez.", 14, R.color.soluk, false));
        for (SuzgecKural.Kural r : SuzgecKural.Kural.values()) kuralSatiri(k, r);

        k = kart(ic, "Engel listesi");
        ekle(k, yazi("Tam numara yaz veya ön ek için sonuna * koy: 0850*", 14, R.color.soluk, false));
        LinearLayout satir = new LinearLayout(this);
        satir.setGravity(Gravity.CENTER_VERTICAL);
        giris = new EditText(this);
        giris.setInputType(InputType.TYPE_CLASS_PHONE);
        giris.setHint("Numara veya ön ek");
        giris.setTextColor(getColor(R.color.yazi));
        giris.setHintTextColor(getColor(R.color.soluk));
        giris.setMinHeight(dp(48));
        satir.addView(giris, esnek());
        satir.addView(dugme("Engelle", this::engelle), yanda());
        k.addView(satir, aralikli());
        engeller = ekle(k, dikey());

        k = kart(ic, "İzin verilen numaralar");
        izinKarti = k;
        izinliler = ekle(k, dikey());

        k = kart(ic, "Son aramalar");
        ekle(k, yazi("Süzgeçten geçen son 100 arama. Yalnız bu telefonda durur.", 14, R.color.soluk, false));
        sonlar = ekle(k, dikey());
        setContentView(kaydir);
    }

    @Override protected void onResume() {
        super.onResume();
        yenile();
    }

    @Override protected void onActivityResult(int kod, int sonuc, Intent veri) { yenile(); }

    private void yenile() {
        RoleManager r = getSystemService(RoleManager.class);
        boolean var = r.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING), bizde = var && r.isRoleHeld(RoleManager.ROLE_CALL_SCREENING);
        durum.setText((!var ? "Bu telefonda arama süzme desteklenmiyor."
                : bizde ? "Süzgeç çalışıyor." : "Süzgeç kapalı. Çalışması için arama tarama uygulaması olarak Vince seçilmeli.")
                + " Aramalar yalnız aşağıdaki kurallarla süzülür; çevrimiçi spam veritabanı kullanılmaz.");
        rolDugmesi.setText(bizde ? "Kapat veya değiştir" : "Süzgeci aç");
        rolDugmesi.setVisibility(var ? View.VISIBLE : View.GONE);
        listele(engeller, SuzgecKayit.engel(this), false);
        Set<String> izin = SuzgecKayit.izin(this);
        izinKarti.setVisibility(izin.isEmpty() ? View.GONE : View.VISIBLE);
        listele(izinliler, izin, true);
        sonlariYaz(izin);
    }

    private void rolIste() {
        RoleManager r = getSystemService(RoleManager.class);
        try {
            if (r.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) startActivity(new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS));
            else startActivityForResult(r.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING), 1);
        } catch (ActivityNotFoundException e) { bildir("Ayar açılamadı"); }
    }

    private void kuralSatiri(LinearLayout ust, SuzgecKural.Kural r) {
        LinearLayout satir = satir(r.ad, r.aciklama);
        Switch a = new Switch(this);
        a.setContentDescription(r.ad);
        a.setMinHeight(dp(48));
        a.setPadding(dp(12), 0, 0, 0);
        a.setChecked(SuzgecKayit.acik(this, r));
        satir.addView(a);
        satir.setOnClickListener(v -> a.performClick());
        ust.addView(satir, aralikli());

        LinearLayout secim = new LinearLayout(this);
        Button sustur = dugme("Sustur", null), reddet = dugme("Reddet", null);
        Runnable boya = () -> {
            boolean red = SuzgecKayit.eylem(this, r) == SuzgecKural.Eylem.REDDET;
            boya(sustur, !red);
            boya(reddet, red);
        };
        sustur.setOnClickListener(v -> { SuzgecKayit.eylem(this, r, SuzgecKural.Eylem.SUSTUR); boya.run(); });
        reddet.setOnClickListener(v -> { SuzgecKayit.eylem(this, r, SuzgecKural.Eylem.REDDET); boya.run(); });
        boya.run();
        secim.addView(sustur, esnek());
        LinearLayout.LayoutParams p = esnek();
        p.setMarginStart(dp(8));
        secim.addView(reddet, p);
        secim.setVisibility(a.isChecked() ? View.VISIBLE : View.GONE);
        ust.addView(secim, aralikli());
        a.setOnCheckedChangeListener((v, acik) -> {
            SuzgecKayit.ac(this, r, acik);
            secim.setVisibility(acik ? View.VISIBLE : View.GONE);
        });
    }

    private void engelle() {
        String k = SuzgecKural.kalip(giris.getText().toString(), SuzgecKayit.ulke(this));
        if (k == null) { bildir("Geçersiz veya fazla geniş. Örnek: 05321234567 ya da 0850*"); return; }
        SuzgecKayit.ekle(this, k, false);
        giris.setText("");
        yenile();
    }

    private void listele(LinearLayout l, Set<String> kaliplar, boolean izinli) {
        l.removeAllViews();
        if (kaliplar.isEmpty()) l.addView(yazi("Liste boş.", 15, R.color.soluk, false));
        for (String s : kaliplar) {
            LinearLayout satir = satir(SuzgecKural.goster(s), null);
            satir.addView(dugme("Kaldır", () -> { SuzgecKayit.cikar(this, s, izinli); yenile(); }), yanda());
            l.addView(satir, aralikli());
        }
    }

    private void sonlariYaz(Set<String> izin) {
        sonlar.removeAllViews();
        List<SuzgecKayit.Satir> l = SuzgecKayit.sonlar(this);
        if (l.isEmpty()) { sonlar.addView(yazi("Henüz arama yok.", 15, R.color.soluk, false)); return; }
        DateFormat bicim = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, new Locale("tr"));
        for (SuzgecKayit.Satir s : l) {
            String ne = switch (s.eylem()) { case GECIR -> "Geçti"; case SUSTUR -> "Susturuldu"; case REDDET -> "Reddedildi"; };
            LinearLayout satir = satir(SuzgecKural.goster(s.no()), bicim.format(new Date(s.zaman())) + "\n" + ne + ": " + s.sebep());
            if (!s.no().isEmpty() && s.eylem() != SuzgecKural.Eylem.GECIR && !izin.contains(s.no()))
                satir.addView(dugme("İzin ver", () -> { SuzgecKayit.ekle(this, s.no(), true); yenile(); }), yanda());
            sonlar.addView(satir, aralikli());
        }
        ekle(sonlar, dugme("Kayıtları sil", () -> { SuzgecKayit.temizle(this); yenile(); }));
    }

    private void bildir(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    private LinearLayout dikey() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout satir(String baslik, String alt) {
        LinearLayout satir = new LinearLayout(this);
        satir.setGravity(Gravity.CENTER_VERTICAL);
        satir.setMinimumHeight(dp(48));
        LinearLayout sol = dikey();
        sol.addView(yazi(baslik, 17, R.color.yazi, true));
        if (alt != null) sol.addView(yazi(alt, 14, R.color.soluk, false));
        satir.addView(sol, esnek());
        return satir;
    }

    private LinearLayout kart(LinearLayout ust, String baslik) {
        LinearLayout k = dikey();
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

    private LinearLayout.LayoutParams esnek() {
        return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
    }

    private LinearLayout.LayoutParams yanda() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(48));
        p.setMarginStart(dp(12));
        return p;
    }

    private TextView yazi(String s, int boy, int renk, boolean kalin) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(boy);
        t.setTextColor(getColor(renk));
        if (kalin) t.setTypeface(t.getTypeface(), Typeface.BOLD);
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
        if (is != null) d.setOnClickListener(v -> is.run());
        boya(d, false);
        return d;
    }

    private void boya(Button d, boolean secili) {
        d.setSelected(secili);
        d.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33808080),
                zemin(secili ? R.color.vurgu : R.color.dugme, 14), null));
        d.setTextColor(getColor(secili ? R.color.vurgu_yazi : R.color.yazi));
    }

    private GradientDrawable zemin(int renk, int kose) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(getColor(renk));
        g.setCornerRadius(dp(kose));
        return g;
    }

    private int dp(int d) { return Math.round(d * getResources().getDisplayMetrics().density); }
}
