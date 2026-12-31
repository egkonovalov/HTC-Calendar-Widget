package com.egkonovalov.htcsenseclock;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.text.format.DateFormat;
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
        NewDesireWeatherProvider.refreshIfStale(context, snapshot -> {
            synchronized (WidgetRenderer.class) {
                for(int id:ids) update(context,manager,id,snapshot);
            }
        });
    }

    static synchronized void update(Context context, AppWidgetManager manager, int widgetId) {
        update(context,manager,widgetId,NewDesireWeatherProvider.cached(context));
    }

    private static synchronized void update(Context context, AppWidgetManager manager,
            int widgetId, WeatherSnapshot weather) {
        AnimationSession old=SESSIONS.remove(widgetId);
        if (old!=null) old.stop();
        RemoteViews views=baseViews(context,widgetId);
        Bundle options=manager.getAppWidgetOptions(widgetId);
        int widthDp=Math.max(1,options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,250));
        int heightDp=Math.max(1,options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,120));
        float density=context.getResources().getDisplayMetrics().density;
        int widthPx=Math.max(1,Math.round(widthDp*density));
        int heightPx=Math.max(1,Math.round(heightDp*density));
        boolean landscape=widthDp>heightDp;
        java.time.LocalTime initialTime=java.time.LocalTime.now();
        int initialHour24=initialTime.getHour();
        int initialMinute=initialTime.getMinute();
        boolean twentyFourHour=DateFormat.is24HourFormat(context);
        int initialDisplayHour=HtcClockDigitPlaybackController.displayHour(initialHour24,twentyFourHour);
        try {
            HtcM10SceneAssetLoader.Scene scene=HtcM10SceneAssetLoader.load(
                    context.getAssets(),"clock_weather_half.m10");
            ClockWeatherControlNames names=ClockWeatherControlNames.forOrientation(landscape);
            Map<String,String> labels=new LinkedHashMap<>();
            labels.put(names.date,new SimpleDateFormat("EEE, d MMM",Locale.getDefault()).format(new Date()));
            if(weather.wmoCode>=0) {
                labels.put(names.cityName,weather.city);
                labels.put(names.condition,weather.condition);
                labels.put(names.currentTemperature,weather.temperature);
                labels.put(names.infoLabel,weather.dailyRange());
                labels.put(names.highIndicator,"В");
            } else {
                // The original scene has a dedicated no-weather label. Do not
                // draw placeholder temperatures/condition text over that state.
                labels.put(names.noWeather,weather.condition);
                if(!"—".equals(weather.city)) labels.put(names.cityName,weather.city);
            }
            HtcM10ClockDigitRenderSink sink=new HtcM10ClockDigitRenderSink(
                    context.getAssets(),scene,widthPx,heightPx,density,landscape,labels,
                    initialDisplayHour,initialMinute);
            HtcM10SceneAssetLoader.Scene conditionScene=null;
            if(weather.wmoCode>=0) {
                try {
                    String conditionAsset=WmoToHtcWeatherScene.assetName(weather.wmoCode,weather.night);
                    conditionScene=HtcM10SceneAssetLoader.loadOriginalClockWeatherScene(
                            context.getAssets(),conditionAsset);
                    sink.setConditionScene(conditionScene);
                } catch(IOException|JSONException conditionSceneUnavailable) {
                    // Keep weather text even when the original M10 condition scene is unavailable.
                }
            }
            AnimationSession session=new AnimationSession(context.getApplicationContext(),
                    manager,widgetId,scene,sink,conditionScene,
                    names.weatherTypeTimelineOffset,initialHour24,initialMinute,twentyFourHour);
            sink.setRenderListener(session::publish);
            SESSIONS.put(widgetId,session);
            session.applyWeatherLayout(weather);
            session.playConditionIntro();
            Bitmap bitmap=sink.render();
            views.setImageViewBitmap(R.id.m10_scene,bitmap);
            views.setViewVisibility(R.id.date,android.view.View.GONE);
            views.setViewVisibility(R.id.temperature,android.view.View.GONE);
            views.setViewVisibility(R.id.condition,android.view.View.GONE);
            views.setViewVisibility(R.id.city,android.view.View.GONE);
            views.setViewVisibility(R.id.clock,android.view.View.GONE);
        } catch(IOException|JSONException|RuntimeException sceneUnavailable) {
            views.setViewVisibility(R.id.m10_scene,android.view.View.GONE);
            views.setTextViewText(R.id.temperature,weather.temperature);
            views.setTextViewText(R.id.condition,weather.condition+" · "+weather.dailyRange());
            views.setTextViewText(R.id.city,weather.city);
        }
        manager.updateAppWidget(widgetId,views);
    }

    static synchronized void remove(int widgetId) {
        AnimationSession session=SESSIONS.remove(widgetId);
        if(session!=null)session.stop();
    }
    static synchronized void removeAll() {
        for(AnimationSession session:SESSIONS.values())session.stop();
        SESSIONS.clear();
    }
    static synchronized void onTimeTick(Context context) {
        int hour=java.time.LocalTime.now().getHour(), minute=java.time.LocalTime.now().getMinute();
        AppWidgetManager manager=AppWidgetManager.getInstance(context);
        int[] ids=manager.getAppWidgetIds(new android.content.ComponentName(
                context,HtcSenseClockWidgetProvider.class));
        // A process restart clears the in-memory animation sessions. Recreate
        // any missing session from the current wall clock instead of leaving
        // the RemoteViews bitmap frozen until the next 30-minute widget update.
        for(int id:ids) {
            AnimationSession session=SESSIONS.get(id);
            if(session==null) update(context,manager,id);
            else session.controller.onTimeChanged(hour,minute);
        }
        if(ids.length>0) NewDesireWeatherProvider.refreshIfStale(context,snapshot -> {
            synchronized (WidgetRenderer.class) {
                for(int id:ids) update(context,manager,id,snapshot);
            }
        });
    }
    private static RemoteViews baseViews(Context context,int id) {
        RemoteViews views=new RemoteViews(context.getPackageName(),R.layout.widget_clock_weather);
        views.setOnClickPendingIntent(R.id.clock_hitbox,clockPendingIntent(context,id));
        views.setOnClickPendingIntent(R.id.weather_hitbox,weatherPendingIntent(context,id));
        return views;
    }
    private static PendingIntent clockPendingIntent(Context context,int id) {
        Intent intent=new Intent(AlarmClock.ACTION_SHOW_ALARMS);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(context,id*2,intent,
                PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    private static PendingIntent weatherPendingIntent(Context context,int id) {
        Intent intent=new Intent(context,HtcWeatherSetupActivity.class);
        return PendingIntent.getActivity(context,id*2+1,intent,
                PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }

    private static final class AnimationSession {
        final Context context; final AppWidgetManager manager; final int widgetId;
        final HtcM10ClockDigitRenderSink sink;
        final HtcClockDigitPlaybackController controller;
        final HtcM10TimelineExecutor weatherLayout;
        final HtcM10TimelineExecutor conditionSceneTimeline;
        final HtcM10SceneAssetLoader.Scene conditionScene;
        final String weatherLayoutTimelineOffset;
        AnimationSession(Context context,AppWidgetManager manager,int widgetId,
                HtcM10SceneAssetLoader.Scene scene,HtcM10ClockDigitRenderSink sink,
                HtcM10SceneAssetLoader.Scene conditionScene,String weatherLayoutTimelineOffset,
                int initialHour24,int initialMinute,
                boolean twentyFourHour) {
            this.context=context;this.manager=manager;this.widgetId=widgetId;this.sink=sink;
            this.conditionScene=conditionScene;
            this.weatherLayoutTimelineOffset=weatherLayoutTimelineOffset;
            AndroidHandlerScheduler scheduler=new AndroidHandlerScheduler();
            controller=new HtcClockDigitPlaybackController(scene,scheduler,
                    sink,initialHour24,initialMinute,33L,twentyFourHour);
            weatherLayout=new HtcM10TimelineExecutor(scene,scheduler,
                    (name,frame,controls,completed,event)->sink.onTimelineFrame(
                            name,frame,controls,completed,event),null,33L);
            conditionSceneTimeline=conditionScene==null?null:new HtcM10TimelineExecutor(
                    conditionScene,scheduler,
                    (name,frame,controls,completed,event)->sink.setConditionSceneFrames(controls),
                    null,33L);
        }
        void applyWeatherLayout(WeatherSnapshot weather) {
            String marker=HtcClockPlaybackScript.weatherTemperatureLayoutMarker(
                    weather.high,weather.low);
            weatherLayout.playMarkerAtOffset(weatherLayoutTimelineOffset,
                    marker,FusionFxPlaybackMode.STOP_AT_END,1.0f,true,0,
                    FusionFxTimeMapFunction.LINEAR);
        }
        void playConditionIntro() {
            if(conditionSceneTimeline==null)return;
            conditionSceneTimeline.playSceneMarker(WmoToHtcWeatherScene.entryMarker(),
                    FusionFxPlaybackMode.STOP_AT_END,1.0f,true,0,
                    FusionFxTimeMapFunction.LINEAR);
            // HTC WeatherView.setSunAnimate() starts this separate overlay only
            // for condition 1 (clear daytime); it is not part of the scene's "In" marker.
            if(conditionScene!=null && "s_01.m10".equals(conditionScene.fileName)
                    && context.getSharedPreferences("weather_settings",Context.MODE_PRIVATE)
                            .getBoolean("weather_animation",true)) {
                conditionSceneTimeline.playMarker("sunlight","weather_overlay_light",
                        FusionFxPlaybackMode.STOP_AT_END,1.0f,false,0,
                        FusionFxTimeMapFunction.LINEAR);
            }
        }
        void stop() {
            controller.stop();
            weatherLayout.stop(weatherLayoutTimelineOffset);
            if(conditionSceneTimeline!=null)
                conditionSceneTimeline.stopAll();
        }
        void publish() {
            Bitmap bitmap=sink.render();
            HtcM10SceneHitTester.Bounds weatherBounds=sink.weatherHitboxBounds();
            RemoteViews views=baseViews(context,widgetId);
            views.setImageViewBitmap(R.id.m10_scene,bitmap);
            if(android.os.Build.VERSION.SDK_INT>=31&&weatherBounds!=null) {
                float padding=6f*context.getResources().getDisplayMetrics().density;
                int left=Math.max(0,(int)Math.floor(weatherBounds.left-padding));
                int top=Math.max(0,(int)Math.floor(weatherBounds.top-padding));
                int right=Math.min(bitmap.getWidth(),(int)Math.ceil(weatherBounds.right+padding));
                int bottom=Math.min(bitmap.getHeight(),(int)Math.ceil(weatherBounds.bottom+padding));
                if(right>left&&bottom>top) {
                    views.setViewLayoutWidth(R.id.weather_hitbox,right-left,android.util.TypedValue.COMPLEX_UNIT_PX);
                    views.setViewLayoutHeight(R.id.weather_hitbox,bottom-top,android.util.TypedValue.COMPLEX_UNIT_PX);
                    views.setViewLayoutMargin(R.id.weather_hitbox,RemoteViews.MARGIN_LEFT,left,android.util.TypedValue.COMPLEX_UNIT_PX);
                    views.setViewLayoutMargin(R.id.weather_hitbox,RemoteViews.MARGIN_TOP,top,android.util.TypedValue.COMPLEX_UNIT_PX);
                    views.setViewVisibility(R.id.weather_hitbox,android.view.View.VISIBLE);
                } else views.setViewVisibility(R.id.weather_hitbox,android.view.View.GONE);
            } else views.setViewVisibility(R.id.weather_hitbox,android.view.View.GONE);
            views.setViewVisibility(R.id.date,android.view.View.GONE);
            views.setViewVisibility(R.id.temperature,android.view.View.GONE);
            views.setViewVisibility(R.id.condition,android.view.View.GONE);
            views.setViewVisibility(R.id.city,android.view.View.GONE);
            views.setViewVisibility(R.id.clock,android.view.View.GONE);
            manager.updateAppWidget(widgetId,views);
        }
    }
}
