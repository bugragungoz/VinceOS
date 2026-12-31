package androidx.constraintlayout.widget;

import android.content.Context;
import android.view.ViewGroup;

public class ConstraintLayout extends ViewGroup {
    public ConstraintLayout(Context c) { super(c); }
    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) { throw new RuntimeException(); }

    public static class LayoutParams extends ViewGroup.MarginLayoutParams {
        public float matchConstraintPercentHeight;
        public LayoutParams(int w, int h) { super(w, h); }
    }
}
