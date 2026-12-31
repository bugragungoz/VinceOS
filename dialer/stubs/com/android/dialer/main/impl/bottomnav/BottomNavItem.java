package com.android.dialer.main.impl.bottomnav;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.LinearLayout;

/** Not public in the app; patches/recordings.patch makes it so. */
public final class BottomNavItem extends LinearLayout {
    public BottomNavItem(Context context, AttributeSet attrs) { super(context, attrs); }
    public void setup(int text, int icon, int selectedIcon) { throw new RuntimeException(); }
}
