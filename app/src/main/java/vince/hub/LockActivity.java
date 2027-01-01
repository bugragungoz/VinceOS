package vince.hub;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.RemoteException;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedDispatcher;

/** Covers a locked app. Only the watcher can open it; the watcher's binder arrives in the intent. */
public class LockActivity extends Activity {
    static final String WATCHER = "watcher", PACKAGE = "package";

    private ImageView icon;
    private TextView title;
    private CancellationSignal prompt;
    private boolean asked, leaving;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setHideOverlayWindows(true);
        setRecentsScreenshotEnabled(false);
        LinearLayout content = Ui.column(this);
        content.setGravity(Gravity.CENTER);
        content.setBackgroundColor(getColor(R.color.background));
        int dp = Math.round(getResources().getDisplayMetrics().density);
        content.setPadding(24 * dp, 24 * dp, 24 * dp, 24 * dp);
        content.addView(icon = new ImageView(this), new LinearLayout.LayoutParams(72 * dp, 72 * dp));
        title = Ui.add(content, Ui.text(this, "", 22, R.color.text, true));
        title.setGravity(Gravity.CENTER);
        Ui.add(content, Ui.button(this, R.string.unlock, this::ask));
        Ui.add(content, Ui.button(this, R.string.go_home, this::goHome));
        setContentView(content);
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::goHome);
        show();
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        // A running prompt belongs to the previous app; its answer must not unlock this one.
        dismiss();
        setIntent(i);
        leaving = false;
        show();
        if (hasWindowFocus()) ask();
    }

    private void show() {
        String p = getIntent().getStringExtra(PACKAGE);
        CharSequence label = p;
        try {
            PackageManager m = getPackageManager();
            label = m.getApplicationLabel(m.getApplicationInfo(p, 0));
            icon.setImageDrawable(m.getApplicationIcon(p));
        } catch (PackageManager.NameNotFoundException | RuntimeException e) { icon.setImageDrawable(null); }
        title.setText(getString(R.string.app_locked, label));
    }

    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        // This screen may wait under the keyguard; ask by itself once, when it becomes visible.
        if (focus && !asked) ask();
    }

    @Override protected void onStop() {
        super.onStop();
        dismiss();
        if (leaving) finishAndRemoveTask();
    }

    private void dismiss() {
        asked = false;
        if (prompt != null) prompt.cancel();
        prompt = null;
    }

    private void ask() {
        if (prompt != null || leaving || getSystemService(KeyguardManager.class).isKeyguardLocked()) return;
        asked = true;
        String p = getIntent().getStringExtra(PACKAGE);
        if (!DeviceAuth.available(this)) {
            // Removing the screen lock already needs the credential. Nothing is left to ask, so do not lock the user out.
            WatcherClient.setLock(this, false);
            Toast.makeText(this, R.string.lock_disabled, Toast.LENGTH_LONG).show();
            unlock(p);
            return;
        }
        CancellationSignal[] mine = new CancellationSignal[1];
        prompt = mine[0] = DeviceAuth.ask(this, title.getText().toString(), () -> { if (prompt == mine[0]) unlock(p); },
                () -> { if (prompt == mine[0]) prompt = null; });
    }

    private void unlock(String pkg) {
        prompt = null;
        try {
            Bundle b = getIntent().getExtras();
            IWatcher w = b == null ? null : IWatcher.Stub.asInterface(b.getBinder(WATCHER));
            if (w != null) w.unlocked(pkg);
        } catch (RemoteException | RuntimeException e) { /* The watcher is gone and so is the lock: let the app open. */ }
        finishAndRemoveTask();
        if (android.os.Build.VERSION.SDK_INT >= 34) overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0);
    }

    private void goHome() {
        dismiss();
        asked = leaving = true;
        startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
}
