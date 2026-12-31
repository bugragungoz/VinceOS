package vince.hub;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;

/** The watcher took a permission from an app or saw a new app, or it ended; tells the user or has it scanned. Only the shell may call this, see the manifest. */
public class GuardNoticeReceiver extends BroadcastReceiver {
    static final String PACKAGE = "package", KIND = "kind", NEW_APP = "NEW_APP", ENDED = "ENDED";

    @Override public void onReceive(Context c, Intent i) {
        if (NEW_APP.equals(i.getStringExtra(KIND))) { AntivirusJob.newApps(c); return; }
        if (ENDED.equals(i.getStringExtra(KIND))) { WatcherClient.update(c); return; }
        String pkg = i.getStringExtra(PACKAGE);
        try {
            Guard g = Guard.valueOf(String.valueOf(i.getStringExtra(KIND)));
            PackageManager m = c.getPackageManager();
            String label = m.getApplicationInfo(String.valueOf(pkg), 0).loadLabel(m).toString();
            SecurityJob.notify(c, g + pkg, c.getString(R.string.guard_refused), c.getString(switch (g) {
                case SMS -> R.string.guard_refused_sms;
                case NOTIFICATIONS -> R.string.guard_refused_notifications;
                case SCREEN -> R.string.guard_refused_screen;
                case OVERLAY -> R.string.guard_refused_overlay;
                case KEYBOARD -> R.string.guard_refused_keyboard;
                case USAGE -> R.string.guard_refused_usage;
                case INSTALL -> R.string.guard_refused_install;
                case ADMIN -> R.string.guard_refused_admin;
                case ROLES -> R.string.guard_refused_roles;
                case VPN -> R.string.guard_refused_vpn;
                case SHELL -> R.string.guard_refused_shell;
                case FILES -> R.string.guard_refused_files;
            }, label), GuardActivity.ask(c, g, pkg));
        } catch (PackageManager.NameNotFoundException | IllegalArgumentException ignored) { /* Already removed. */ }
    }
}
