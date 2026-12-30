package com.egkonovalov.htcsenseclock;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

/**
 * Process-restart-safe minute refresh fallback for the AppWidget host.
 * The dynamic ACTION_TIME_TICK receiver disappears when Android kills the
 * process. This inexact alarm lets Android recreate it without exact-alarm
 * permission. It may be batched in Doze; the live tick receiver remains the
 * precise path while the process is already alive.
 */
public final class HtcClockTickReceiver extends BroadcastReceiver {
    private static final String ACTION_MINUTE =
            "com.egkonovalov.htcsenseclock.action.MINUTE_REFRESH";
    private static final int REQUEST_CODE = 74021;

    @Override public void onReceive(Context context, Intent intent) {
        String action = intent == null ? null : intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            if (hasWidgets(context)) schedule(context);
            return;
        }
        if (ACTION_MINUTE.equals(action) && hasWidgets(context)) {
            WidgetRenderer.onTimeTick(context.getApplicationContext());
        }
    }

    static void schedule(Context context) {
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarms == null) return;
        long now = System.currentTimeMillis();
        long nextMinute = ((now / 60000L) + 1L) * 60000L;
        alarms.setInexactRepeating(AlarmManager.RTC, nextMinute, 60000L, operation(context));
    }

    static void cancel(Context context) {
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarms != null) alarms.cancel(operation(context));
    }

    private static PendingIntent operation(Context context) {
        Intent intent = new Intent(context, HtcClockTickReceiver.class);
        intent.setAction(ACTION_MINUTE);
        return PendingIntent.getBroadcast(context, REQUEST_CODE, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static boolean hasWidgets(Context context) {
        int[] ids = AppWidgetManager.getInstance(context).getAppWidgetIds(
                new ComponentName(context, HtcSenseClockWidgetProvider.class));
        return ids != null && ids.length > 0;
    }
}
