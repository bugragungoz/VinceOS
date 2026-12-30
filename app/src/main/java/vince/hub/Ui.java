package vince.hub;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.util.function.Consumer;

/** Shared look of all screens. */
final class Ui {
    private static final int MATCH = LinearLayout.LayoutParams.MATCH_PARENT, WRAP = LinearLayout.LayoutParams.WRAP_CONTENT;

    private Ui() {}

    /** Dragging the thumb changes a Switch without a click, so the action would not run and the switch would show a wrong state. */
    private static final class Toggle extends Switch {
        Toggle(Context c) { super(c); }

        @Override public boolean onTouchEvent(MotionEvent e) {
            boolean before = isChecked(), handled = super.onTouchEvent(e);
            // A tap is posted and arrives later; only a drag has changed the state by now.
            if (isChecked() != before) callOnClick();
            return handled;
        }
    }

    static Switch newSwitch(Context c) { return new Toggle(c); }

    static int dp(Context c, int d) { return Math.round(d * c.getResources().getDisplayMetrics().density); }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static <T extends View> T add(LinearLayout parent, T v) { parent.addView(v, spaced(parent.getContext())); return v; }

    static LinearLayout.LayoutParams spaced(Context c) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, WRAP);
        p.topMargin = dp(c, 12);
        return p;
    }

    /** Fills the remaining width of a row. */
    static LinearLayout.LayoutParams stretch() { return new LinearLayout.LayoutParams(0, WRAP, 1); }

    /** At the end of a row. */
    static LinearLayout.LayoutParams end(Context c) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(WRAP, WRAP);
        p.setMarginStart(dp(c, 12));
        return p;
    }

    static LinearLayout card(LinearLayout parent, int title) {
        Context c = parent.getContext();
        LinearLayout l = column(c);
        l.setPadding(dp(c, 16), dp(c, 16), dp(c, 16), dp(c, 16));
        l.setBackground(background(c, R.color.card, 20));
        TextView t = text(c, c.getString(title), 20, R.color.text, true);
        t.setAccessibilityHeading(true);
        l.addView(t);
        return add(parent, l);
    }

    /** A row with a title and an optional description; append a view for the right side. */
    static LinearLayout row(LinearLayout parent, CharSequence title, CharSequence info) {
        Context c = parent.getContext();
        LinearLayout row = new LinearLayout(c), left = column(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(c, 48));
        left.addView(text(c, title, 17, R.color.text, true));
        if (info != null) left.addView(text(c, info, 14, R.color.muted, false));
        row.addView(left, stretch());
        return add(parent, row);
    }

    /** A card without a title. */
    static LinearLayout panel(LinearLayout parent) {
        LinearLayout l = card(parent, R.string.app_name);
        l.removeViewAt(0);
        l.setPadding(l.getPaddingLeft(), dp(l.getContext(), 4), l.getPaddingRight(), l.getPaddingBottom());
        return l;
    }

    /** A row that opens another page. */
    static LinearLayout link(LinearLayout parent, CharSequence title, CharSequence info, Runnable action) {
        LinearLayout row = row(parent, title, info);
        Context c = parent.getContext();
        TextView arrow = text(c, "\u203a", 24, R.color.muted, false);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(WRAP, WRAP);
        p.setMarginStart(dp(c, 12));
        row.addView(arrow, p);
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33808080), null, background(c, R.color.card, 14)));
        row.setOnClickListener(v -> action.run());
        return row;
    }

    /** Adds a switch to a row; the whole row is tappable. */
    static Switch toggle(LinearLayout row, CharSequence label, Consumer<Boolean> action) {
        Context c = row.getContext();
        Switch s = newSwitch(c);
        s.setContentDescription(label);
        s.setMinHeight(dp(c, 48));
        s.setPadding(dp(c, 12), 0, 0, 0);
        if (action != null) s.setOnClickListener(v -> action.accept(s.isChecked()));
        row.addView(s);
        row.setOnClickListener(v -> { if (s.isEnabled()) s.performClick(); });
        return s;
    }

    static TextView text(Context c, CharSequence s, int size, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(c.getColor(color));
        if (bold) t.setTypeface(t.getTypeface(), Typeface.BOLD);
        return t;
    }

    static TextView muted(Context c, int text) { return text(c, text == 0 ? "" : c.getString(text), 15, R.color.muted, false); }

    static Button button(Context c, int text, Runnable action) {
        Button b = new Button(c);
        if (text != 0) b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setMinHeight(dp(c, 48));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(c, 16), 0, dp(c, 16), 0);
        b.setStateListAnimator(null);
        b.setOnClickListener(v -> action.run());
        select(b, false);
        return b;
    }

    /** At the end of a row in a list, where several buttons share one text: a screen reader also says what it belongs to. */
    static Button rowButton(LinearLayout row, CharSequence label, int text, Runnable action) {
        Button b = button(row.getContext(), text, action);
        b.setContentDescription(label + ", " + b.getText());
        row.addView(b, end(row.getContext()));
        return b;
    }

    static void select(Button b, boolean selected) {
        Context c = b.getContext();
        b.setSelected(selected);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33808080),
                background(c, selected ? R.color.accent : R.color.button, 14), null));
        b.setTextColor(new ColorStateList(new int[][]{{-android.R.attr.state_enabled}, {}},
                new int[]{c.getColor(R.color.muted), c.getColor(selected ? R.color.on_accent : R.color.text)}));
    }

    private static GradientDrawable background(Context c, int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(c.getColor(color));
        g.setCornerRadius(dp(c, radius));
        return g;
    }
}
