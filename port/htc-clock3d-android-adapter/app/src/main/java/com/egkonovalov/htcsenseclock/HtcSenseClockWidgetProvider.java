package com.egkonovalov.htcsenseclock;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

public final class HtcSenseClockWidgetProvider extends AppWidgetProvider {
    private static final String ACTION_CLOCK_TICK = "com.egkonovalov.htcsenseclock.ACTION_CLOCK_TICK";

    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        WidgetRenderer.updateAll(context, manager, ids);
        scheduleMinuteRefresh(context);
    }

    @Override public void onEnabled(Context context) {
        scheduleMinuteRefresh(context);
    }

    @Override public void onDisabled(Context context) {
        cancelMinuteRefresh(context);
    }

    @Override public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (intent == null) return;
        String action = intent.getAction();
        if (ACTION_CLOCK_TICK.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || Intent.ACTION_DATE_CHANGED.equals(action)
                || Intent.ACTION_LOCALE_CHANGED.equals(action)
                || Intent.ACTION_BOOT_COMPLETED.equals(action)) {
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            int[] ids = manager.getAppWidgetIds(new ComponentName(context, HtcSenseClockWidgetProvider.class));
            WidgetRenderer.updateAll(context, manager, ids);
            scheduleMinuteRefresh(context);
        }
    }

    private static void scheduleMinuteRefresh(Context context) {
        AlarmManager alarm = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarm == null) return;
        PendingIntent pending = tickPendingIntent(context);
        long now = System.currentTimeMillis();
        long nextMinute = ((now / 60_000L) + 1L) * 60_000L;
        alarm.setInexactRepeating(AlarmManager.RTC, nextMinute, 60_000L, pending);
    }

    private static void cancelMinuteRefresh(Context context) {
        AlarmManager alarm = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarm != null) alarm.cancel(tickPendingIntent(context));
    }

    private static PendingIntent tickPendingIntent(Context context) {
        Intent intent = new Intent(context, HtcSenseClockWidgetProvider.class).setAction(ACTION_CLOCK_TICK);
        return PendingIntent.getBroadcast(context, 7308, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
