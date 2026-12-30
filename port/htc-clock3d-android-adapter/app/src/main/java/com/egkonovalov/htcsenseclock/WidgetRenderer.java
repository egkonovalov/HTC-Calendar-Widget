package com.egkonovalov.htcsenseclock;

import android.provider.AlarmClock;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.widget.RemoteViews;

/** Temporary host renderer; the proprietary HTC Fusion FX renderer is still being ported. */
final class WidgetRenderer {
    private WidgetRenderer() {}

    static void updateAll(Context context, AppWidgetManager manager, int[] ids) {
        if (ids == null) return;
        for (int id : ids) update(context, manager, id);
    }

    static void update(Context context, AppWidgetManager manager, int widgetId) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_clock_weather);
        WeatherSnapshot weather = WeatherSnapshot.unavailable();
        android.graphics.Bitmap clockFace = AClockRenderer.render(context, "clock_08", 420, 420, System.currentTimeMillis());
        if (clockFace != null) views.setImageViewBitmap(R.id.clock_face, clockFace);
        views.setTextViewText(R.id.temperature, weather.temperature);
        views.setTextViewText(R.id.condition, weather.condition);
        views.setTextViewText(R.id.city, weather.city);
        views.setOnClickPendingIntent(R.id.clock_group, clockPendingIntent(context, widgetId));
        views.setOnClickPendingIntent(R.id.weather_group, weatherPendingIntent(context, widgetId));
        manager.updateAppWidget(widgetId, views);
    }

    private static PendingIntent clockPendingIntent(Context context, int id) {
        Intent intent = new Intent(AlarmClock.ACTION_SHOW_ALARMS);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(context, id * 2, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Original HTC weather entry action, with package-launch fallback. */
    private static PendingIntent weatherPendingIntent(Context context, int id) {
        Intent intent = new Intent("com.htc.Weather.intent.action.LOCATE").setPackage("com.htc.Weather");
        PackageManager pm = context.getPackageManager();
        if (intent.resolveActivity(pm) == null) intent = pm.getLaunchIntentForPackage("com.htc.Weather");
        if (intent == null) intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_WEATHER);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(context, id * 2 + 1, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
