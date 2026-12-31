package androidx.constraintlayout.motion.widget;

import android.content.Context;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.constraintlayout.widget.ConstraintSet;

public class MotionLayout extends ConstraintLayout {
    public MotionLayout(Context c) { super(c); }
    public ConstraintSet getConstraintSet(int id) { throw new RuntimeException(); }
    public void rebuildScene() { throw new RuntimeException(); }
}
