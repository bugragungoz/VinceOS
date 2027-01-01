package vince.hub;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * A Material 3 list: a heading and below it one rounded segment for every row. Texts and buttons between two rows share one.
 * The heading is always child 0. A Ui.Column inside belongs to the list, so its rows are segments too.
 */
final class Card extends Ui.Column {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path shape = new Path(), clip = new Path();
    private final List<View> entries = new ArrayList<>();
    private final RectF box = new RectF();
    private final float[] corners = new float[8];
    private final float outer, inner;
    private final int side, space, half;

    Card(Context c) {
        super(c);
        paint.setColor(c.getColor(R.color.card));
        outer = Ui.dp(c, 20);
        inner = Ui.dp(c, 4);
        side = Ui.dp(c, 16);
        space = Ui.dp(c, 14);
        half = Ui.dp(c, 1);
    }

    private void collect(LinearLayout from, int first) {
        for (int i = first; i < from.getChildCount(); i++) {
            View v = from.getChildAt(i);
            if (v.getVisibility() == GONE) continue;
            if (v instanceof Ui.Column) { margins(v, 0, 0, 0); collect((Ui.Column) v, 0); } else entries.add(v);
        }
    }

    private static void margins(View v, int side, int top, int bottom) {
        LayoutParams p = (LayoutParams) v.getLayoutParams();
        if (p.leftMargin == side && p.rightMargin == side && p.topMargin == top && p.bottomMargin == bottom) return;
        p.setMargins(side, top, side, bottom);
        // Without this a parent that did not change itself would keep its old height.
        for (View u = v; u != null && !(u instanceof Card); u = (View) u.getParent()) u.forceLayout();
    }

    @Override protected void onMeasure(int w, int h) {
        entries.clear();
        collect(this, 1);
        for (int i = 0; i < entries.size(); i++) {
            View v = entries.get(i);
            if (v instanceof Ui.Row) margins(v, 0, 0, 0);
            else margins(v, side, space, i + 1 == entries.size() || entries.get(i + 1) instanceof Ui.Row ? space : 0);
        }
        super.onMeasure(w, h);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        shape.rewind();
        for (int i = 0; i < entries.size(); i++) {
            int from = i;
            if (!(entries.get(i) instanceof Ui.Row)) while (i + 1 < entries.size() && !(entries.get(i + 1) instanceof Ui.Row)) i++;
            View first = entries.get(from), last = entries.get(i);
            box.set(0, top(first) - ((LayoutParams) first.getLayoutParams()).topMargin + half, getWidth(),
                    top(last) + last.getHeight() + ((LayoutParams) last.getLayoutParams()).bottomMargin - half);
            float a = from == 0 ? outer : inner, z = i + 1 == entries.size() ? outer : inner;
            java.util.Arrays.fill(corners, 0, 4, a);
            java.util.Arrays.fill(corners, 4, 8, z);
            shape.addRoundRect(box, corners, Path.Direction.CW);
        }
        clip.set(shape);
        clip.addRect(0, 0, getWidth(), getChildAt(0).getBottom(), Path.Direction.CW);
        invalidate();
    }

    private int top(View v) {
        int y = v.getTop();
        for (View p = (View) v.getParent(); p != this; p = (View) p.getParent()) y += p.getTop();
        return y;
    }

    @Override protected void dispatchDraw(Canvas c) {
        c.drawPath(shape, paint);
        // Keeps the touch effect of a row inside its round corners.
        int s = c.save();
        c.clipPath(clip);
        super.dispatchDraw(c);
        c.restoreToCount(s);
    }
}
