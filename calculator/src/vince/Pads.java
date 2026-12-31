package vince;

import android.app.Activity;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import androidx.constraintlayout.motion.widget.MotionLayout;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.constraintlayout.widget.ConstraintSet;

/** Shows the scientific keys only if the user asked for them. */
public final class Pads {
    private static final int ITEM = 0x56494e43;
    // Resource IDs of the ROM's calculator.
    private static final int MAIN = 0x7f080130, START = 0x7f08020e, HISTORY = 0x7f0800d2;
    private static final int DISPLAY = 0x7f0800bb, ADVANCED = 0x7f080049, INPUT = 0x7f08011b;

    private Pads() {}

    private static SharedPreferences prefs(Activity a) { return a.getSharedPreferences("vince", 0); }
    private static boolean advanced(Activity a) { return prefs(a).getBoolean("advanced", false); }

    /** Runs right after setContentView. Landscape has room for all keys. */
    public static void setUp(Activity a) {
        if (advanced(a) || a.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE) return;
        MotionLayout main = a.findViewById(MAIN);
        resize(main);
        // The layout restores its state after onCreate and may put the old sizes back.
        main.post(() -> { resize(main); main.requestLayout(); });
        a.findViewById(ADVANCED).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    }

    private static void resize(MotionLayout main) {
        resize(main, DISPLAY, .38f);
        resize(main, ADVANCED, .0001f);
        resize(main, INPUT, .62f);
        main.rebuildScene();
    }

    private static void resize(MotionLayout main, int id, float part) {
        ((ConstraintLayout.LayoutParams) main.findViewById(id).getLayoutParams()).matchConstraintPercentHeight = part;
        for (int set : new int[] {START, HISTORY}) {
            ConstraintSet constraints = main.getConstraintSet(set);
            ConstraintSet.Constraint c = constraints == null ? null : constraints.getConstraint(id);
            if (c != null) c.layout.heightPercent = part;
        }
    }

    public static void addItem(Activity a, Menu menu) {
        String language = a.getResources().getConfiguration().getLocales().get(0).getLanguage();
        menu.add(0, ITEM, 0, "tr".equals(language) ? "Gelişmiş işlemler" : "Advanced functions")
                .setCheckable(true).setChecked(advanced(a));
    }

    public static boolean onItem(Activity a, MenuItem item) {
        if (item.getItemId() != ITEM) return false;
        prefs(a).edit().putBoolean("advanced", !advanced(a)).apply();
        a.recreate();
        return true;
    }
}
