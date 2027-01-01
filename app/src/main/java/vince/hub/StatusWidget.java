package vince.hub;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Environment;
import android.text.format.Formatter;
import android.widget.RemoteViews;

/** Power mode, antivirus and free space. Android updates it every half hour, Vince at once when something changes. */
public class StatusWidget extends AppWidgetProvider {
    static void refresh(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        if (m != null) update(c, m, m.getAppWidgetIds(new ComponentName(c, StatusWidget.class)));
    }

    @Override public void onReceive(Context c, Intent i) {
        if (Intent.ACTION_LOCALE_CHANGED.equals(i.getAction())) refresh(c); else super.onReceive(c, i);
    }

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { update(c, m, ids); }

    private static void update(Context c, AppWidgetManager m, int[] ids) {
        if (ids.length == 0) return;
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_status);
        v.setTextViewText(R.id.power_value, c.getString(PowerMode.saved(c).label));
        int found = MalwareScan.hits(c).size();
        v.setTextViewText(R.id.scan_value, switch (MalwareScan.result(c)) {
            case FOUND -> c.getResources().getQuantityString(R.plurals.widget_found, found, found);
            case NEVER -> c.getString(R.string.widget_not_scanned);
            case APPS_ONLY -> c.getString(R.string.widget_incomplete);
            case CLEAN -> c.getString(R.string.widget_clean);
        });
        v.setTextViewText(R.id.storage_value, Formatter.formatShortFileSize(c, Environment.getDataDirectory().getUsableSpace()));
        v.setOnClickPendingIntent(R.id.power, open(c, 1, new Intent(c, MainActivity.class)));
        v.setOnClickPendingIntent(R.id.scan, open(c, 2, new Intent(c, AntivirusActivity.class)));
        Intent cleaner = c.getPackageManager().getLaunchIntentForPackage(BundledApp.SD_MAID.pkg);
        v.setOnClickPendingIntent(R.id.storage, open(c, 3, cleaner != null ? cleaner : new Intent(c, ToolsActivity.class)));
        m.updateAppWidget(ids, v);
    }

    private static PendingIntent open(Context c, int id, Intent i) {
        return PendingIntent.getActivity(c, id, i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE);
    }
}
