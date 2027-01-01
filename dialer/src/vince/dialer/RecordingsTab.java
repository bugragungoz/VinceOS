package vince.dialer;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.android.dialer.main.impl.bottomnav.BottomNavBar;
import com.android.dialer.main.impl.bottomnav.BottomNavItem;

/** The "Recordings" tab of the main screen. It lies over the app's own pages, which know nothing of it. */
public final class RecordingsTab {
    private static final String OPEN = "vince_recordings", TAG = "vince_recordings_item";
    // Resource IDs of the ROM's Dialer.
    private static final int BAR = 0x7f090089, PAGES = 0x7f09019f, VOICEMAIL = 0x7f090404, LABEL = 0x7f09008b;
    private static final int ITEM = 0x7f0c0028, ICON = 0x7f08015d, SOME_TEXT = 0x7f110386;

    private RecordingsTab() {}

    /** Shows the tab, from the settings page. */
    static Intent intent(Context context) {
        return new Intent().setClassName(context, "com.android.dialer.main.impl.MainActivity").putExtra(OPEN, true)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    }

    /** From BottomNavBar.onFinishInflate. */
    public static void add(BottomNavBar bar) {
        View voicemail = bar.findViewById(VOICEMAIL);
        BottomNavItem item = (BottomNavItem) LayoutInflater.from(bar.getContext()).inflate(ITEM, bar, false);
        String name = Hub.text("Recordings", "Kayıtlar");
        item.setup(SOME_TEXT, ICON, ICON);
        ((TextView) item.findViewById(LABEL)).setText(name);
        item.setId(View.NO_ID);
        item.setTag(TAG);
        item.setSelected(false);
        item.setOnClickListener(v -> open(bar));
        bar.addView(item, bar.indexOfChild(voicemail), new LinearLayout.LayoutParams(0, voicemail.getLayoutParams().height, 1));
    }

    /** From BottomNavBar.selectTab: one of the app's own tabs comes back. */
    public static void leave(BottomNavBar bar) {
        RecordingsView view = view(bar);
        if (view == null) return;
        ((ViewGroup) view.getParent()).removeView(view);
        bar.getRootView().findViewById(PAGES).setVisibility(View.VISIBLE);
        bar.findViewWithTag(TAG).setSelected(false);
        remember(bar, false);
    }

    /** Android starts the screen again after a rotation or a change to dark, with the same intent. Then the tab opens again. */
    private static void remember(BottomNavBar bar, boolean open) {
        Context context = bar.getContext();
        while (!(context instanceof Activity) && context instanceof ContextWrapper wrapper) context = wrapper.getBaseContext();
        if (!(context instanceof Activity activity) || activity.getIntent() == null) return;
        if (open) activity.getIntent().putExtra(OPEN, true);
        else activity.getIntent().removeExtra(OPEN);
    }

    /** From MainActivity.onCreate and onNewIntent. Runs after the app has picked its own tab. */
    public static void handle(Activity activity) {
        Intent intent = activity.getIntent();
        if (intent == null || !intent.getBooleanExtra(OPEN, false)) return;
        intent.removeExtra(OPEN);
        View root = activity.getWindow().getDecorView();
        root.post(() -> {
            BottomNavBar bar = root.findViewById(BAR);
            if (bar != null) open(bar);
        });
    }

    /** From MainActivity.onBackPressed: true if the page used it. The search and the dialpad lie over it and hide the bar. */
    public static boolean back(Activity activity) {
        View bar = activity.findViewById(BAR);
        RecordingsView view = bar == null ? null : view(bar);
        return view != null && bar.isShown() && view.back();
    }

    private static void open(BottomNavBar bar) {
        if (view(bar) != null) return;
        View pages = bar.getRootView().findViewById(PAGES);
        ViewGroup parent = (ViewGroup) pages.getParent();
        parent.addView(new RecordingsView(bar.getContext()), parent.indexOfChild(pages) + 1,
                new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        pages.setVisibility(View.INVISIBLE);
        bar.setSelected(null);
        bar.findViewWithTag(TAG).setSelected(true);
        remember(bar, true);
    }

    private static RecordingsView view(View bar) { return bar.getRootView().findViewWithTag(RecordingsView.TAG); }
}
