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
        try {
            HtcM10SceneAssetLoader.Scene scene=HtcM10SceneAssetLoader.load(
                    context.getAssets(),"clock_weather_half.m10");
            ClockWeatherControlNames names=ClockWeatherControlNames.forOrientation(landscape);
            Map<String,String> labels=new LinkedHashMap<>();
            labels.put(names.date,new SimpleDateFormat("EEE, d MMM",Locale.getDefault()).format(new Date()));
            labels.put(names.cityName,weather.city);
            labels.put(names.condition,weather.condition);
            labels.put(names.currentTemperature,weather.temperature);
            labels.put(names.infoLabel,weather.dailyRange());
            labels.put(names.highIndicator,"В");
            if(weather.wmoCode<0) labels.put(names.noWeather,"Погодные данные недоступны");
            HtcM10ClockDigitRenderSink sink=new HtcM10ClockDigitRenderSink(
                    context.getAssets(),scene,widthPx,heightPx,density,landscape,labels,
                    java.time.LocalTime.now().getHour(),java.time.LocalTime.now().getMinute());
            HtcM10SceneAssetLoader.Scene conditionScene=null;
            if(weather.wmoCode>=0) {
                try {
                    String conditionAsset=WmoToHtcWeatherScene.assetName(weather.wmoCode,weather.night);
                    conditionScene=HtcM10SceneAssetLoader.loadWeatherConditionScene(
                            context.getAssets(),conditionAsset);
                    sink.setConditionScene(conditionScene);
                } catch(IOException|JSONException conditionSceneUnavailable) {
                    // Keep weather text even when a legacy M10 condition scene is unavailable.
                }
            }
            AnimationSession session=new AnimationSession(context.getApplicationContext(),
                    manager,widgetId,scene,sink,conditionScene);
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
        for(AnimationSession session:SESSIONS.values())session.controller.onTimeChanged(hour,minute);
        AppWidgetManager manager=AppWidgetManager.getInstance(context);
        int[] ids=manager.getAppWidgetIds(new android.content.ComponentName(
                context,HtcSenseClockWidgetProvider.class));
        if(ids.length>0) NewDesireWeatherProvider.refreshIfStale(context,snapshot -> {
            synchronized (WidgetRenderer.class) {
                for(int id:ids) update(context,manager,id,snapshot);
            }
        });
    }
    private static RemoteViews baseViews(Context context,int id) {
        RemoteViews views=new RemoteViews(context.getPackageName(),R.layout.widget_clock_weather);
        views.setOnClickPendingIntent(R.id.clock_group,clockPendingIntent(context,id));
        views.setOnClickPendingIntent(R.id.weather_group,weatherPendingIntent(context,id));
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
        final HtcM10TimelineExecutor conditionTimeline;
        final String conditionRoot;
        AnimationSession(Context context,AppWidgetManager manager,int widgetId,
                HtcM10SceneAssetLoader.Scene scene,HtcM10ClockDigitRenderSink sink,
                HtcM10SceneAssetLoader.Scene conditionScene) {
            this.context=context;this.manager=manager;this.widgetId=widgetId;this.sink=sink;
            AndroidHandlerScheduler scheduler=new AndroidHandlerScheduler();
            controller=new HtcClockDigitPlaybackController(scene,scheduler,
                    sink,sink.completedHour(),sink.completedMinute(),33L);
            weatherLayout=new HtcM10TimelineExecutor(scene,scheduler,
                    (name,frame,controls,completed,event)->sink.onTimelineFrame(
                            name,frame,controls,completed,event),null,33L);
            conditionRoot=conditionScene==null?null:conditionPlaybackRoot(conditionScene);
            conditionTimeline=conditionScene==null?null:new HtcM10TimelineExecutor(
                    conditionScene,scheduler,
                    (name,frame,controls,completed,event)->
                            onConditionTimelineFrame(name,controls,completed),
                    null,33L);
        }
        private static String conditionPlaybackRoot(HtcM10SceneAssetLoader.Scene scene) {
            String sceneName=scene.fileName.replace(".m10","");
            HtcM10SceneAssetLoader.Control root=scene.timeline(sceneName);
            if(root==null)return sceneName;
            int guard=0;
            while(root.parentOffset!=null&&guard++<scene.controls.size()) {
                HtcM10SceneAssetLoader.Control parent=scene.controlAtOffset(root.parentOffset);
                if(parent==null||!parent.isTimeline())break;
                root=parent;
            }
            return root.name;
        }
        void applyWeatherLayout(WeatherSnapshot weather) {
            String marker=HtcClockPlaybackScript.weatherTemperatureLayoutMarker(
                    weather.high,weather.low);
            weatherLayout.playMarker(ClockWeatherControlNames.WEATHER_TYPE_TIMELINE,
                    marker,FusionFxPlaybackMode.STOP_AT_END,1.0f,true,0,
                    FusionFxTimeMapFunction.LINEAR);
        }
        void playConditionIntro() {
            if(conditionTimeline!=null&&conditionRoot!=null)
                conditionTimeline.playMarker(conditionRoot,"In",FusionFxPlaybackMode.STOP_AT_END,
                        1.0f,true,0,FusionFxTimeMapFunction.LINEAR);
        }
        void onConditionTimelineFrame(String name,
                Map<String,HtcM10ControlFrame> controls,boolean completed) {
            sink.onConditionTimelineFrame(controls);
            if(completed&&conditionTimeline!=null&&conditionRoot!=null
                    &&conditionRoot.equals(name)) {
                conditionTimeline.playMarker(conditionRoot,"Rest",FusionFxPlaybackMode.LOOPING,
                        1.0f,true,0,FusionFxTimeMapFunction.LINEAR);
            }
        }
        void stop() {
            controller.stop();
            weatherLayout.stop(ClockWeatherControlNames.WEATHER_TYPE_TIMELINE);
            if(conditionTimeline!=null&&conditionRoot!=null)conditionTimeline.stop(conditionRoot);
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
