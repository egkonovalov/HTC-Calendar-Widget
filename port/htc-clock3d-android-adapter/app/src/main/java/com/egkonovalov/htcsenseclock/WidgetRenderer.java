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

/** AppWidget host connected to the recovered original HTC M10 scene and digit playback. */
final class WidgetRenderer {
    private WidgetRenderer() {}
    private static final Map<Integer, AnimationSession> SESSIONS = new LinkedHashMap<>();

    static synchronized void updateAll(Context context, AppWidgetManager manager, int[] ids) {
        if (ids == null) return;
        for (int id : ids) update(context, manager, id);
    }

    static synchronized void update(Context context, AppWidgetManager manager, int widgetId) {
        AnimationSession old=SESSIONS.remove(widgetId);
        if (old!=null) old.controller.stop();
        RemoteViews views = baseViews(context, widgetId);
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
            labels.put(names.noWeather, "Погодные данные недоступны");
            int hour=java.time.LocalTime.now().getHour();
            int minute=java.time.LocalTime.now().getMinute();
            HtcM10ClockDigitRenderSink sink=new HtcM10ClockDigitRenderSink(
                    context.getAssets(),scene,widthPx,heightPx,density,landscape,labels,hour,minute);
            AnimationSession session=new AnimationSession(context.getApplicationContext(),
                    manager,widgetId,scene,sink);
            sink.setRenderListener(session::publish);
            SESSIONS.put(widgetId,session);
            Bitmap bitmap=sink.render();
            views.setImageViewBitmap(R.id.m10_scene,bitmap);
            views.setViewVisibility(R.id.date, android.view.View.GONE);
            views.setViewVisibility(R.id.temperature, android.view.View.GONE);
            views.setViewVisibility(R.id.condition, android.view.View.GONE);
            views.setViewVisibility(R.id.city, android.view.View.GONE);
            views.setViewVisibility(R.id.clock, android.view.View.GONE);
        } catch (IOException | JSONException | RuntimeException sceneUnavailable) {
            views.setViewVisibility(R.id.m10_scene, android.view.View.GONE);
        }
        manager.updateAppWidget(widgetId, views);
    }

    /** Called by the process-lifetime TIME_TICK receiver; only changed digits animate. */
    static synchronized void remove(int widgetId) {
        AnimationSession session=SESSIONS.remove(widgetId);
        if(session!=null) session.controller.stop();
    }

    static synchronized void removeAll() {
        for(AnimationSession session:SESSIONS.values()) session.controller.stop();
        SESSIONS.clear();
    }

    static synchronized void onTimeTick(Context context) {
        int hour=java.time.LocalTime.now().getHour();
        int minute=java.time.LocalTime.now().getMinute();
        for (AnimationSession session : SESSIONS.values())
            session.controller.onTimeChanged(hour,minute);
    }

    private static RemoteViews baseViews(Context context,int id) {
        RemoteViews views=new RemoteViews(context.getPackageName(),R.layout.widget_clock_weather);
        views.setOnClickPendingIntent(R.id.clock_group,clockPendingIntent(context,id));
        views.setOnClickPendingIntent(R.id.weather_group,weatherPendingIntent(context,id));
        return views;
    }

    private static PendingIntent clockPendingIntent(Context context, int id) {
        Intent intent = new Intent(AlarmClock.ACTION_SHOW_ALARMS);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(context, id * 2, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent weatherPendingIntent(Context context, int id) {
        Intent intent = new Intent("com.htc.Weather.intent.action.LOCATE").setPackage("com.htc.Weather");
        PackageManager pm = context.getPackageManager();
        if (intent.resolveActivity(pm) == null) intent = pm.getLaunchIntentForPackage("com.htc.Weather");
        if (intent == null) intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_WEATHER);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(context, id * 2 + 1, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static final class AnimationSession {
        final Context context;
        final AppWidgetManager manager;
        final int widgetId,widthPx,heightPx;
        final HtcM10SceneAssetLoader.Scene scene;
        final HtcM10ClockDigitRenderSink sink;
        final HtcClockDigitPlaybackController controller;
        AnimationSession(Context context,AppWidgetManager manager,int widgetId,
                HtcM10SceneAssetLoader.Scene scene,HtcM10ClockDigitRenderSink sink) {
            this.context=context; this.manager=manager; this.widgetId=widgetId;
            this.scene=scene; this.sink=sink;
            Bundle options=manager.getAppWidgetOptions(widgetId);
            float density=context.getResources().getDisplayMetrics().density;
            widthPx=Math.max(1,Math.round(Math.max(1,options.getInt(
                    AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,250))*density));
            heightPx=Math.max(1,Math.round(Math.max(1,options.getInt(
                    AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,120))*density));
            controller=new HtcClockDigitPlaybackController(scene,new AndroidHandlerScheduler(),
                    sink,sink.completedHour(),sink.completedMinute(),33L);
        }
        void publish() {
            Bitmap bitmap=sink.render();
            RemoteViews views=baseViews(context,widgetId);
            views.setImageViewBitmap(R.id.m10_scene,bitmap);
            views.setViewVisibility(R.id.date,android.view.View.GONE);
            views.setViewVisibility(R.id.temperature,android.view.View.GONE);
            views.setViewVisibility(R.id.condition,android.view.View.GONE);
            views.setViewVisibility(R.id.city,android.view.View.GONE);
            views.setViewVisibility(R.id.clock,android.view.View.GONE);
            manager.updateAppWidget(widgetId,views);
        }
    }
}
