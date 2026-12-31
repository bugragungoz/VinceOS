package com.android.dialer.main.impl.bottomnav;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.LinearLayout;

public final class BottomNavBar extends LinearLayout {
    public BottomNavBar(Context context, AttributeSet attrs) { super(context, attrs); }
    public final void setSelected(View item) { throw new RuntimeException(); }
}
