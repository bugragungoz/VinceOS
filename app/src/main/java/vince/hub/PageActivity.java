package vince.hub;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Insets;
import android.view.WindowInsets;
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
        scroll.setClipToPadding(false);
        scroll.setOnApplyWindowInsetsListener((v, w) -> {
            Insets i = w.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            int p = Ui.dp(this, 16);
            v.setPadding(i.left + p, i.top + p, i.right + p, i.bottom + p);
            return WindowInsets.CONSUMED;
        });
        content.addView(Ui.text(this, getString(title), 28, R.color.text, true));
        setContentView(scroll);
        return content;
    }

    void open(Intent i) { if (!HiddenFeature.open(this, i)) toast(R.string.page_failed); }

    void toast(int text, Object... args) { Toast.makeText(this, getString(text, args), Toast.LENGTH_LONG).show(); }
}
