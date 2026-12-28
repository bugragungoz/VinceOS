package vince.merkez;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/** AnaEkran'daki görünüşün öbür ekranlarda kullanılan parçaları. */
final class Arayuz {
    private Arayuz() {}

    static int dp(Context c, int d) { return Math.round(d * c.getResources().getDisplayMetrics().density); }

    static LinearLayout.LayoutParams aralikli(Context c) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(c, 12);
        return p;
    }

    static GradientDrawable zemin(Context c, int renk, int kose) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(c.getColor(renk));
        g.setCornerRadius(dp(c, kose));
        return g;
    }

    static LinearLayout kart(LinearLayout ust, String baslik) {
        Context c = ust.getContext();
        LinearLayout k = new LinearLayout(c);
        k.setOrientation(LinearLayout.VERTICAL);
        k.setPadding(dp(c, 16), dp(c, 16), dp(c, 16), dp(c, 16));
        k.setBackground(zemin(c, R.color.kart, 20));
        k.addView(yazi(c, baslik, 20, R.color.yazi, true));
        ust.addView(k, aralikli(c));
        return k;
    }

    static TextView yazi(Context c, String s, int boy, int renk, boolean kalin) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(boy);
        t.setTextColor(c.getColor(renk));
        if (kalin) t.setTypeface(t.getTypeface(), Typeface.BOLD);
        return t;
    }

    static Button dugme(Context c, String s, Runnable is) {
        Button d = new Button(c);
        d.setText(s);
        d.setAllCaps(false);
        d.setTextSize(15);
        d.setMinHeight(dp(c, 48));
        d.setPadding(dp(c, 16), 0, dp(c, 16), 0);
        d.setStateListAnimator(null);
        d.setOnClickListener(v -> is.run());
        d.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33808080), zemin(c, R.color.dugme, 14), null));
        d.setTextColor(c.getColor(R.color.yazi));
        return d;
    }

    /** Solda ad ve açıklama, sağda anahtar; satırın tamamı dokunulabilir. */
    static Switch anahtar(LinearLayout k, String ad, String aciklama, Runnable is) {
        Context c = k.getContext();
        LinearLayout satir = new LinearLayout(c), sol = new LinearLayout(c);
        satir.setGravity(Gravity.CENTER_VERTICAL);
        satir.setMinimumHeight(dp(c, 48));
        sol.setOrientation(LinearLayout.VERTICAL);
        sol.addView(yazi(c, ad, 17, R.color.yazi, true));
        if (aciklama != null) sol.addView(yazi(c, aciklama, 14, R.color.soluk, false));
        satir.addView(sol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        Switch a = new Switch(c);
        a.setContentDescription(ad);
        a.setMinHeight(dp(c, 48));
        a.setPadding(dp(c, 12), 0, 0, 0);
        a.setOnClickListener(v -> is.run());
        satir.addView(a);
        satir.setOnClickListener((View v) -> { if (a.isEnabled()) a.performClick(); });
        k.addView(satir, aralikli(c));
        return a;
    }
}
