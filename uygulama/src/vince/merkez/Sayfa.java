package vince.merkez;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/** Alt sayfaların ortak görünümü; ölçüler AnaEkran ile aynıdır. */
abstract class Sayfa extends Activity {
    private static final int BOSLUK = 16;

    LinearLayout sayfa(String baslik) {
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
        ic.addView(yazi(baslik, 28, R.color.yazi, true));
        setContentView(kaydir);
        return ic;
    }

    LinearLayout kart(LinearLayout ust, String baslik) {
        LinearLayout k = new LinearLayout(this);
        k.setOrientation(LinearLayout.VERTICAL);
        k.setPadding(dp(BOSLUK), dp(BOSLUK), dp(BOSLUK), dp(BOSLUK));
        k.setBackground(zemin(R.color.kart, 20));
        k.addView(yazi(baslik, 20, R.color.yazi, true));
        ust.addView(k, aralikli());
        return k;
    }

    /** Solda ad ve açıklama; sağa eklenecek parça için satırın kendisi döner. */
    LinearLayout satir(LinearLayout k, String ad, String aciklama) {
        LinearLayout s = new LinearLayout(this), sol = new LinearLayout(this);
        s.setGravity(Gravity.CENTER_VERTICAL);
        s.setMinimumHeight(dp(48));
        sol.setOrientation(LinearLayout.VERTICAL);
        sol.addView(yazi(ad, 17, R.color.yazi, true));
        sol.addView(yazi(aciklama, 14, R.color.soluk, false));
        s.addView(sol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        k.addView(s, aralikli());
        return s;
    }

    Switch anahtar(LinearLayout satir, String ad, java.util.function.Consumer<Boolean> is) {
        Switch a = new Switch(this);
        a.setContentDescription(ad);
        a.setMinHeight(dp(48));
        a.setPadding(dp(12), 0, 0, 0);
        a.setOnClickListener(v -> is.accept(a.isChecked()));
        satir.addView(a);
        satir.setOnClickListener(v -> { if (a.isEnabled()) a.performClick(); });
        return a;
    }

    void sagDugme(LinearLayout satir, String s, Runnable is) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(48));
        p.setMarginStart(dp(12));
        satir.addView(dugme(s, is), p);
    }

    <T extends View> T ekle(LinearLayout k, T v) { k.addView(v, aralikli()); return v; }

    private LinearLayout.LayoutParams aralikli() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(12);
        return p;
    }

    TextView yazi(String s, int boy, int renk, boolean kalin) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(boy);
        t.setTextColor(getColor(renk));
        if (kalin) t.setTypeface(t.getTypeface(), Typeface.BOLD);
        return t;
    }

    Button dugme(String s, Runnable is) {
        Button d = new Button(this);
        d.setText(s);
        d.setAllCaps(false);
        d.setTextSize(15);
        d.setMinHeight(dp(48));
        d.setMinWidth(0);
        d.setMinimumWidth(0);
        d.setPadding(dp(16), 0, dp(16), 0);
        d.setStateListAnimator(null);
        d.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33808080), zemin(R.color.dugme, 14), null));
        d.setTextColor(new ColorStateList(new int[][]{{-android.R.attr.state_enabled}, {}},
                new int[]{getColor(R.color.soluk), getColor(R.color.yazi)}));
        d.setOnClickListener(v -> is.run());
        return d;
    }

    void bildir(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    private GradientDrawable zemin(int renk, int kose) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(getColor(renk));
        g.setCornerRadius(dp(kose));
        return g;
    }

    private int dp(int d) { return Math.round(d * getResources().getDisplayMetrics().density); }
}
