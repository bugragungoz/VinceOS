package vince.hub;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.provider.AlarmClock;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.RemoteViews;

import java.util.Date;
import java.util.Locale;

/** Large clock with the date and the next alarm. The clock runs by itself; only the alarm needs updates. */
public class ClockWidget extends AppWidgetProvider {
    @Override public void onReceive(Context c, Intent i) {
        if (AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED.equals(i.getAction()) || Intent.ACTION_LOCALE_CHANGED.equals(i.getAction())) {
            refresh(c);
        } else super.onReceive(c, i);
    }

    /** Also when the time zone or the 12 or 24 hour clock changes: the clock follows by itself, the time of the alarm does not. */
    static void refresh(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        if (m != null) update(c, m, m.getAppWidgetIds(new ComponentName(c, ClockWidget.class)));
    }

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { update(c, m, ids); }

    private static void update(Context c, AppWidgetManager m, int[] ids) {
        if (ids.length == 0) return;
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_clock);
        AlarmManager.AlarmClockInfo next = c.getSystemService(AlarmManager.class).getNextAlarmClock();
        v.setViewVisibility(R.id.alarm, next == null ? View.GONE : View.VISIBLE);
        if (next != null) {
            String pattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), DateFormat.is24HourFormat(c) ? "EEEHm" : "EEEhm");
            v.setTextViewText(R.id.alarm_time, DateFormat.format(pattern, new Date(next.getTriggerTime())));
        }
        v.setOnClickPendingIntent(R.id.clock, open(c, 1, new Intent(AlarmClock.ACTION_SHOW_ALARMS)));
        v.setOnClickPendingIntent(R.id.date, open(c, 2, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)));
        m.updateAppWidget(ids, v);
    }

    private static PendingIntent open(Context c, int id, Intent i) {
        return PendingIntent.getActivity(c, id, i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE);
    }
}
