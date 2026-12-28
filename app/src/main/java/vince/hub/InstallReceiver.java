package vince.hub;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

public class InstallReceiver extends BroadcastReceiver {
    static final String NAME = "name";
    /** Refreshes the main screen; null while it is not in front. */
    static Runnable listener;

    @Override public void onReceive(Context c, Intent i) {
        int status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirm = i.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class);
            if (confirm != null) c.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return;
        }
        if (listener != null) listener.run();
        if (status == PackageInstaller.STATUS_FAILURE_ABORTED) return;
        String name = i.getStringExtra(NAME);
        Toast.makeText(c, status == PackageInstaller.STATUS_SUCCESS ? c.getString(R.string.installed, name)
                : c.getString(R.string.install_failed, name, i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)), Toast.LENGTH_LONG).show();
    }
}
