package com.egkonovalov.htcsenseclock;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.widget.RemoteViews;

import org.json.JSONException;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** AppWidget host connected to the recovered original HTC M10 text-label scene. */
final class WidgetRenderer {
    private WidgetRenderer() {}

    static void updateAll(Context context, AppWidgetManager manager, int[] ids) {
        if (ids == null) return;
        for (int id : ids) update(context, manager, id);
    }

    static void update(Context context, AppWidgetManager manager, int widgetId) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_clock_weather);
        WeatherSnapshot weather = WeatherSnapshot.unavailable();
        views.setTextViewText(R.id.temperature, weather.temperature);
        views.setTextViewText(R.id.condition, weather.condition);
        views.setTextViewText(R.id.city, weather.city);

        Bundle options = manager.getAppWidgetOptions(widgetId);
        int widthDp = Math.max(1, options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250));
        int heightDp = Math.max(1, options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 120));
        float density = context.getResources().getDisplayMetrics().density;
        int widthPx = Math.max(1, Math.round(widthDp * density));
        int heightPx = Math.max(1, Math.round(heightDp * density));
        boolean landscape = widthDp > heightDp;

        try {
            HtcM10SceneAssetLoader.Scene scene = HtcM10SceneAssetLoader.load(
                    context.getAssets(), "clock_weather_half.m10");
            ClockWeatherControlNames names = ClockWeatherControlNames.forOrientation(landscape);
            Map<String,String> labels = new LinkedHashMap<>();
            labels.put(names.date, new SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(new Date()));
            // Until the original HTC weather provider is ported, show only the
            // scene's no-weather state; do not draw placeholder city/temp/condition
            // strings over the original label layout.
            labels.put(names.noWeather, "Погодные данные недоступны");
            Bitmap bitmap = HtcM10CanvasRenderer.renderClockWeatherScene(
                    context.getAssets(), scene, widthPx, heightPx, density, landscape, labels);
            views.setImageViewBitmap(R.id.m10_scene, bitmap);
            views.setViewVisibility(R.id.date, android.view.View.GONE);
            views.setViewVisibility(R.id.temperature, android.view.View.GONE);
            views.setViewVisibility(R.id.condition, android.view.View.GONE);
            views.setViewVisibility(R.id.city, android.view.View.GONE);
        } catch (IOException | JSONException | RuntimeException sceneUnavailable) {
            // Keep the clearly-labelled host fallback if a source scene cannot be loaded.
            views.setViewVisibility(R.id.m10_scene, android.view.View.GONE);
        }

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
