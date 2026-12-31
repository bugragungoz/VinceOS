package vince;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.widget.ImageButton;

/** Material 3 shapes for the views that the calendar draws by hand. */
public final class Shapes {
    public static final Typeface TEXT = Typeface.create("google-sans-text", Typeface.NORMAL);
    public static final Typeface BOLD = Typeface.create("google-sans-text-medium", Typeface.NORMAL);

    private static final float DP = Resources.getSystem().getDisplayMetrics().density;

    private Shapes() {}

    /** An event: round corners, and a little air to the next one when there is room. */
    public static void event(Canvas canvas, Rect r, Paint paint) {
        RectF box = new RectF(r);
        if (box.height() > 16 * DP && box.width() > 8 * DP) {
            box.right -= DP;
            box.bottom -= DP;
        }
        round(canvas, box, 6 * DP, paint);
    }

    /** The coloured mark beside an event in the agenda. */
    public static void chip(Canvas canvas, float left, float top, float right, float bottom, Paint paint) {
        round(canvas, new RectF(left, top, right, bottom), 6 * DP, paint);
    }

    /** The current time: a line with a dot at its start. */
    public static void now(Canvas canvas, Rect r, int color) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(color);
        float y = r.exactCenterY();
        canvas.drawRect(r.left, y - DP, r.right, y + DP, paint);
        canvas.drawCircle(r.left + 4 * DP, y, 4 * DP, paint);
    }

    /** The number of a day. Today, which the app draws in bold, stands on a filled pill. */
    public static void day(Canvas canvas, String text, float x, float y, Paint paint) {
        boolean today = paint.isFakeBoldText() || BOLD.equals(paint.getTypeface());
        if (!today) paint.setTypeface(TEXT);
        if (today) pill(canvas, text, x, y, paint);
        else canvas.drawText(text, x, y, paint);
    }

    /** The name above the number, lifted to leave room for the pill. */
    public static void dayName(Canvas canvas, String text, float x, float y, Paint paint) {
        canvas.drawText(text, x, y - 5 * DP, paint);
    }

    public static void font(Paint paint) {
        paint.setTypeface(TEXT);
    }

    /** The plus on the button that adds an event; the app always draws it white. */
    public static void button(ImageButton b) {
        Context c = b.getContext();
        b.setImageTintList(ColorStateList.valueOf(c.getColor(c.getResources().getConfiguration().isNightModeActive()
                ? android.R.color.system_on_primary_dark : android.R.color.system_on_primary_light)));
    }

    private static void pill(Canvas canvas, String text, float x, float y, Paint paint) {
        float size = paint.getTextSize();
        float width = paint.measureText(text);
        float left = paint.getTextAlign() == Paint.Align.RIGHT ? x - width : x;
        float middle = y - size * .35f;
        float half = size * .68f;
        float side = Math.max(size * .28f, half - width / 2);
        int color = paint.getColor();
        paint.setAntiAlias(true);
        round(canvas, new RectF(left - side, middle - half, left + width + side, middle + half), half, paint);
        paint.setColor(on(color));
        canvas.drawText(text, x, y, paint);
        paint.setColor(color);
    }

    private static void round(Canvas canvas, RectF box, float radius, Paint paint) {
        boolean smooth = paint.isAntiAlias();
        paint.setAntiAlias(true);
        radius = Math.min(radius, Math.min(box.width(), box.height()) / 2);
        canvas.drawRoundRect(box, radius, radius, paint);
        paint.setAntiAlias(smooth);
    }

    /** White on a dark colour, a very dark tone of the same colour on a light one. */
    private static int on(int color) {
        if (Color.luminance(color) < .4f) return Color.WHITE;
        return Color.rgb(Color.red(color) / 4, Color.green(color) / 4, Color.blue(color) / 4);
    }
}
