package vince.hub;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;

/** The watcher took SMS access from an app; tells the user. Only the shell may call this, see the manifest. */
public class SmsNoticeReceiver extends BroadcastReceiver {
    static final String PACKAGE = "package";

    @Override public void onReceive(Context c, Intent i) {
        String pkg = i.getStringExtra(PACKAGE);
        try {
            PackageManager m = c.getPackageManager();
            String label = m.getApplicationInfo(String.valueOf(pkg), 0).loadLabel(m).toString();
            SecurityJob.notify(c, pkg, c.getString(R.string.sms_blocked_title), c.getString(R.string.sms_blocked, label), SmsActivity.class);
        } catch (PackageManager.NameNotFoundException ignored) { /* Already removed. */ }
    }
}
