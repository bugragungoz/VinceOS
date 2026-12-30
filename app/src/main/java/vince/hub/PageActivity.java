package vince.hub;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Insets;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

/** A scrolling page with a title. */
abstract class PageActivity extends Activity {
    ScrollView scroll;

    LinearLayout page(int title) {
        LinearLayout content = Ui.column(this);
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
            v.setPadding(i.left, i.top, i.right, i.bottom);
            return WindowInsets.CONSUMED;
        });
        content.addView(Ui.text(this, getString(title), 28, R.color.text, true));
        setContentView(frame);
        return content;
    }

    void open(Intent i) { if (!HiddenFeature.open(this, i)) toast(R.string.page_failed); }

    void toast(int text, Object... args) { Toast.makeText(this, getString(text, args), Toast.LENGTH_LONG).show(); }
}
