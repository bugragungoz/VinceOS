package vince.hub;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.util.function.Consumer;

/** Shared look of all screens: Material 3 with the parts Android itself has, so without its library. */
final class Ui {
    private static final int MATCH = LinearLayout.LayoutParams.MATCH_PARENT, WRAP = LinearLayout.LayoutParams.WRAP_CONTENT;

    private Ui() {}

    /** Dragging the thumb changes a Switch without a click, so the action would not run and the switch would show a wrong state. */
    private static final class Toggle extends Switch {
        Toggle(Context c) {
            super(c);
            setThumbDrawable(new Thumb(c));
            setTrackDrawable(track(c));
            setSwitchMinWidth(dp(c, 52));
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            boolean before = isChecked(), handled = super.onTouchEvent(e);
            // A tap is posted and arrives later; only a drag has changed the state by now.
            if (isChecked() != before) callOnClick();
            return handled;
        }
    }

    /** 24 dp with a check mark when on, 16 dp when off. */
    private static final class Thumb extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Drawable check;
        private final int on, off, onDisabled, offDisabled, mark, markDisabled, dp4;

        Thumb(Context c) {
            on = c.getColor(R.color.on_accent);
            off = c.getColor(R.color.outline);
            onDisabled = c.getColor(R.color.card);
            offDisabled = markDisabled = faded(c, 38);
            mark = c.getColor(R.color.accent);
            dp4 = dp(c, 4);
            check = c.getDrawable(R.drawable.ic_check).mutate();
        }

        @Override public void draw(Canvas c) {
            boolean checked = has(android.R.attr.state_checked), enabled = has(android.R.attr.state_enabled);
            float x = getBounds().exactCenterX(), y = getBounds().exactCenterY();
            paint.setColor(checked ? enabled ? on : onDisabled : enabled ? off : offDisabled);
            c.drawCircle(x, y, has(android.R.attr.state_pressed) ? 3.5f * dp4 : checked ? 3 * dp4 : 2 * dp4, paint);
            if (!checked) return;
            check.setTint(enabled ? mark : markDisabled);
            check.setBounds((int) x - 2 * dp4, (int) y - 2 * dp4, (int) x + 2 * dp4, (int) y + 2 * dp4);
            check.draw(c);
        }

        private boolean has(int state) {
            for (int s : getState()) if (s == state) return true;
            return false;
        }

        @Override public boolean isStateful() { return true; }
        @Override protected boolean onStateChange(int[] state) { invalidateSelf(); return true; }
        // A Switch is twice as wide as its thumb plus the padding of the track: 2 * 20 + 12 = 52.
        @Override public int getIntrinsicWidth() { return 5 * dp4; }
        @Override public int getIntrinsicHeight() { return 8 * dp4; }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @SuppressWarnings("deprecation") @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private static Drawable track(Context c) {
        StateListDrawable d = new StateListDrawable();
        int none = 0, faded = faded(c, 12);
        d.addState(new int[]{-android.R.attr.state_enabled, android.R.attr.state_checked}, track(c, faded, none));
        d.addState(new int[]{-android.R.attr.state_enabled}, track(c, none, faded));
        d.addState(new int[]{android.R.attr.state_checked}, track(c, c.getColor(R.color.accent), none));
        d.addState(new int[0], track(c, c.getColor(R.color.track), c.getColor(R.color.outline)));
        return d;
    }

    private static Drawable track(Context c, int color, int line) {
        GradientDrawable g = background(c, R.color.track, 16);
        g.setColor(color);
        g.setSize(dp(c, 52), dp(c, 32));
        g.setPadding(dp(c, 6), 0, dp(c, 6), 0);
        if (line != 0) g.setStroke(dp(c, 2), line);
        return g;
    }

    /** Rows below each other. */
    static class Column extends LinearLayout {
        Column(Context c) { super(c); setOrientation(VERTICAL); }
    }

    /** One entry of a card; brings its own padding. */
    static final class Row extends LinearLayout {
        Row(Context c) { super(c); }
    }

    static Switch newSwitch(Context c) { return new Toggle(c); }

    static int dp(Context c, int d) { return Math.round(d * c.getResources().getDisplayMetrics().density); }

    static LinearLayout column(Context c) { return new Column(c); }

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
        LinearLayout l = new Card(c);
        TextView t = text(c, c.getString(title), 14, R.color.accent, true);
        t.setPadding(dp(c, 16), dp(c, 12), dp(c, 16), dp(c, 8));
        t.setAccessibilityHeading(true);
        l.addView(t);
        return add(parent, l);
    }

    /** A row with a title and an optional description; append a view for the right side. */
    static LinearLayout row(LinearLayout parent, CharSequence title, CharSequence info) {
        Context c = parent.getContext();
        LinearLayout row = new Row(c), left = column(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(c, info == null ? 56 : 72));
        row.setPadding(dp(c, 16), dp(c, 10), dp(c, 16), dp(c, 10));
        left.addView(text(c, title, 16, R.color.text, true));
        if (info != null) left.addView(text(c, info, 14, R.color.muted, false));
        row.addView(left, stretch());
        return add(parent, row);
    }

    /** A card without a title. */
    static LinearLayout panel(LinearLayout parent) {
        LinearLayout l = card(parent, R.string.app_name);
        l.getChildAt(0).setVisibility(View.GONE);
        return l;
    }

    /** A row that opens another page. */
    static LinearLayout link(LinearLayout parent, CharSequence title, CharSequence info, Runnable action) {
        LinearLayout row = row(parent, title, info);
        Context c = parent.getContext();
        row.setBackground(new RippleDrawable(ripple(c), null, background(c, R.color.card, 0)));
        row.setOnClickListener(v -> action.run());
        return row;
    }

    /** A symbol in a coloured circle before the text; kind 1 to 3 is the primary, secondary or tertiary colour. */
    static void icon(LinearLayout row, int symbol, int kind) {
        Context c = row.getContext();
        ImageView v = new ImageView(c);
        v.setImageResource(symbol);
        v.setImageTintList(ColorStateList.valueOf(c.getColor(kind == 1 ? R.color.on_icon_1 : kind == 2 ? R.color.on_icon_2 : R.color.on_icon_3)));
        v.setBackground(background(c, kind == 1 ? R.color.icon_1 : kind == 2 ? R.color.icon_2 : R.color.icon_3, 20));
        int p = dp(c, 9);
        v.setPadding(p, p, p, p);
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(dp(c, 40), dp(c, 40));
        l.setMarginEnd(dp(c, 16));
        row.addView(v, 0, l);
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
        if (bold) t.setTypeface(Typeface.create(t.getTypeface(), 500, false));
        return t;
    }

    static TextView muted(Context c, int text) { return text(c, text == 0 ? "" : c.getString(text), 14, R.color.muted, false); }

    static Button button(Context c, int text, Runnable action) {
        Button b = new Button(c);
        if (text != 0) b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTypeface(Typeface.create(b.getTypeface(), 500, false));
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

    /** Buttons of which one is chosen: next to each other, with round ends. */
    static void connect(Button... all) {
        for (int i = 0; i < all.length; i++) {
            all[i].setTag(i == 0 ? "left" : i + 1 == all.length ? "right" : "middle");
            select(all[i], false);
        }
    }

    /** A row of connected buttons with the same width. Large text shrinks until it fits. */
    static LinearLayout buttons(LinearLayout parent, Button... all) {
        Context c = parent.getContext();
        LinearLayout row = new LinearLayout(c);
        // Otherwise a button with smaller text hangs lower than the others.
        row.setBaselineAligned(false);
        for (Button b : all) {
            b.setPadding(dp(c, 4), 0, dp(c, 4), 0);
            // Not setSingleLine: it lets the text scroll sideways, and then Android does not shrink it.
            b.setMaxLines(1);
            b.setAutoSizeTextTypeUniformWithConfiguration(dp(c, 9), Math.max(dp(c, 10), Math.round(b.getTextSize())), 1, TypedValue.COMPLEX_UNIT_PX);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(c, 48), 1);
            if (b != all[0]) p.setMarginStart(dp(c, 2));
            row.addView(b, p);
        }
        connect(all);
        return add(parent, row);
    }

    static void select(Button b, boolean selected) {
        Context c = b.getContext();
        b.setSelected(selected);
        GradientDrawable g = background(c, selected ? R.color.accent : R.color.button, 20);
        if (b.getTag() != null && !selected) {
            // The app has no right-to-left layout (supportsRtl is off), so left is always left.
            float round = dp(c, 20), small = dp(c, 8), l = b.getTag().equals("left") ? round : small, r = b.getTag().equals("right") ? round : small;
            g.setCornerRadii(new float[]{l, l, r, r, r, r, l, l});
        }
        // 40 dp high to the eye, 48 dp for the finger.
        int start = b.getPaddingLeft(), end = b.getPaddingRight();
        b.setBackground(new InsetDrawable(new RippleDrawable(ripple(c), g, null), 0, dp(c, 4), 0, dp(c, 4)));
        // The background brings a padding of its own. Large text must stay inside the visible part.
        b.setPadding(start, dp(c, 8), end, dp(c, 8));
        b.setTextColor(new ColorStateList(new int[][]{{-android.R.attr.state_enabled}, {}},
                new int[]{c.getColor(R.color.muted), c.getColor(selected ? R.color.on_accent : R.color.on_button)}));
    }

    /** For the content of a dialog: with the largest text it is higher than the screen, and Android cuts the rest off. */
    static View scrolling(View content) {
        ScrollView s = new ScrollView(content.getContext());
        s.addView(content);
        return s;
    }

    /** A filled text field. */
    static void field(EditText e) {
        Context c = e.getContext();
        e.setTextColor(c.getColor(R.color.text));
        e.setHintTextColor(c.getColor(R.color.muted));
        e.setTextSize(16);
        e.setMinHeight(dp(c, 48));
        GradientDrawable g = background(c, R.color.track, 16);
        g.setStroke(dp(c, 1), c.getColor(R.color.outline));
        e.setBackground(g);
        e.setPadding(dp(c, 16), dp(c, 8), dp(c, 16), dp(c, 8));
    }

    static ColorStateList ripple(Context c) { return ColorStateList.valueOf(faded(c, 10)); }

    /** The text colour with this opacity in percent. */
    private static int faded(Context c, int percent) { return c.getColor(R.color.text) & 0xffffff | percent * 255 / 100 << 24; }

    static GradientDrawable background(Context c, int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(c.getColor(color));
        g.setCornerRadius(dp(c, radius));
        return g;
    }
}
