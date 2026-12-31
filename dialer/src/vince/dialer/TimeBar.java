package vince.dialer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.SeekBar;

import java.util.List;

/** Material 3 slider for a recording: one handle for the position, or two for the part to keep. Times in ms. */
final class TimeBar extends View {
    interface Listener { void moved(boolean finished); }

    static final long SHORTEST = 1000;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Colors colors;
    private final Listener listener;
    private final boolean range;
    final long length;
    long position, from, to;
    /** Handle that was touched last: the start or the end of the part. */
    boolean endActive;
    boolean dragging;

    TimeBar(Context context, Colors colors, long length, boolean range, Listener listener) {
        super(context);
        this.colors = colors;
        this.length = Math.max(length, 1);
        this.range = range;
        this.listener = listener;
        to = this.length;
        setForceDarkAllowed(false);
        setFocusable(true);
    }

    void show(long position) {
        if (dragging && !range) return;
        this.position = position;
        invalidate();
    }

    /** Moves the active end of the part and keeps it at least SHORTEST long. */
    void move(long time) {
        if (endActive) to = Math.max(Math.min(time, length), Math.min(from + SHORTEST, length));
        else from = Math.min(Math.max(time, 0), Math.max(to - SHORTEST, 0));
        invalidate();
    }

    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), colors.dp(48)); }

    /** The handles may stand near the edge, where a swipe would mean "back". */
    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        setSystemGestureExclusionRects(List.of(new Rect(0, 0, w, h)));
    }

    private float x(long time) { return colors.dp(8) + (getWidth() - colors.dp(16)) * (float) time / length; }

    private long time(float x) {
        return Math.max(0, Math.min(length, Math.round((double) (x - colors.dp(8)) / (getWidth() - colors.dp(16)) * length)));
    }

    @Override protected void onDraw(Canvas canvas) {
        float a = x(range ? from : 0), b = x(range ? to : position), end = x(length), gap = colors.dp(6);
        if (range) track(canvas, x(0), a - gap, colors.button);
        track(canvas, range ? a + gap : a, b - gap, colors.primary);
        track(canvas, b + gap, end, colors.button);
        if (range) {
            if (position > from && position < to) bar(canvas, x(position), 8, 1, colors.onPrimary);
            bar(canvas, a, 20, 2, colors.primary);
        }
        bar(canvas, b, 20, 2, colors.primary);
    }

    private void track(Canvas canvas, float left, float right, int color) {
        if (right <= left) return;
        float half = colors.dp(7), middle = getHeight() / 2f, round = Math.min(half, (right - left) / 2);
        paint.setColor(color);
        canvas.drawRoundRect(left, middle - half, right, middle + half, round, round, paint);
    }

    private void bar(Canvas canvas, float x, float halfHeight, float halfWidth, int color) {
        paint.setColor(color);
        float w = colors.dp(halfWidth), h = colors.dp(halfHeight), middle = getHeight() / 2f;
        canvas.drawRoundRect(x - w, middle - h, x + w, middle + h, w, w, paint);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            dragging = true;
            getParent().requestDisallowInterceptTouchEvent(true);
            float toStart = Math.abs(e.getX() - x(from)), toEnd = Math.abs(e.getX() - x(to));
            endActive = toEnd < toStart || toEnd == toStart && e.getX() > x(to);
        }
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            if (range) move(time(e.getX())); else position = time(e.getX());
            invalidate();
            listener.moved(false);
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            dragging = false;
            listener.moved(true);
        }
        return true;
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (range) return;
        info.setClassName(SeekBar.class.getName());
        info.setContentDescription(Hub.text("Position ", "Konum ") + DateUtils.formatElapsedTime(position / 1000));
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
    }

    @Override public boolean performAccessibilityAction(int action, Bundle arguments) {
        boolean forward = action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD;
        if (range || !forward && action != AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) return super.performAccessibilityAction(action, arguments);
        position = Math.max(0, Math.min(length, position + (forward ? 5000 : -5000)));
        invalidate();
        listener.moved(true);
        return true;
    }
}
