package vince.hub;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Insets;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** A scrolling page with a title. */
abstract class PageActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        // Nothing may lie over a password or a switch of the guard. This also covers the dialogs of the page.
        getWindow().setHideOverlayWindows(true);
    }

    ScrollView scroll;

    LinearLayout page(int title) {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll = new ScrollView(this);
        scroll.addView(content);
        // With an id Android keeps the position when the phone is turned.
        scroll.setId(R.id.page);
        scroll.setClipToPadding(false);
        int p = Ui.dp(this, 16);
        scroll.setPadding(p, p, p, p);
        // The insets belong to a frame around the page: text must not run under the clock, and a ScrollView brings the field
        // being edited above the keyboard only if it gets smaller itself.
        FrameLayout frame = new FrameLayout(this);
        frame.addView(scroll);
        frame.setOnApplyWindowInsetsListener((v, w) -> {
            Insets i = w.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            // The page runs on under the gesture bar, but not under the keyboard.
            int bar = w.isVisible(WindowInsets.Type.ime()) ? 0 : i.bottom;
            v.setPadding(i.left, i.top, i.right, i.bottom - bar);
            scroll.setPadding(p, p, p, p + bar);
            return WindowInsets.CONSUMED;
        });
        if (!(this instanceof MainActivity)) {
            ImageButton back = new ImageButton(this);
            back.setImageResource(R.drawable.ic_back);
            back.setImageTintList(ColorStateList.valueOf(getColor(R.color.text)));
            back.setBackground(new RippleDrawable(Ui.ripple(this), Ui.background(this, R.color.track, 20), null));
            back.setContentDescription(getString(R.string.back));
            back.setOnClickListener(v -> finish());
            content.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
        }
        TextView heading = Ui.text(this, getString(title), 32, R.color.text, true);
        heading.setPadding(Ui.dp(this, 4), Ui.dp(this, 24), 0, Ui.dp(this, 8));
        heading.setAccessibilityHeading(true);
        content.addView(heading);
        setContentView(frame);
        return content;
    }

    void open(Intent i) { if (!HiddenFeature.open(this, i)) toast(R.string.page_failed); }

    void toast(int text, Object... args) { Toast.makeText(this, getString(text, args), Toast.LENGTH_LONG).show(); }
}
