package com.egkonovalov.htcsenseclock;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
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
    private static final Map<Integer, WeatherSnapshot> PENDING_WEATHER = new LinkedHashMap<>();
    private static final String TAG = "HtcSenseWidget";

    static synchronized void updateAll(Context context, AppWidgetManager manager, int[] ids) {
        if (ids == null) return;
        for (int id : ids) {
            try { update(context, manager, id); }
            catch (RuntimeException failure) {
                Log.e(TAG, "Widget update failed before RemoteViews publication; publishing safe fallback", failure);
                publishFallback(context, manager, id, WeatherSnapshot.unavailable());
            }
        }
        try {
            Sense4WeatherProvider.refreshIfStale(context, snapshot ->
                    publishWeatherSnapshot(context, manager, ids, snapshot));
        } catch (RuntimeException failure) {
            Log.e(TAG, "Sense4 refresh scheduling failed; clock fallback remains visible", failure);
        }
    }

    static synchronized void update(Context context, AppWidgetManager manager, int widgetId) {
        WeatherSnapshot snapshot;
        try { snapshot = Sense4WeatherProvider.cached(context); }
        catch (RuntimeException failure) {
            Log.e(TAG, "Unable to read Sense4 cache; showing clock and no-weather state", failure);
            snapshot = WeatherSnapshot.unavailable();
        }
        update(context, manager, widgetId, snapshot);
    }

    private static void publishFallback(Context context, AppWidgetManager manager,
            int widgetId, WeatherSnapshot weather) {
        try {
            RemoteViews views = baseViews(context, widgetId);
            views.setViewVisibility(R.id.m10_scene, android.view.View.GONE);
            views.setViewVisibility(R.id.clock, android.view.View.VISIBLE);
            views.setViewVisibility(R.id.date, android.view.View.VISIBLE);
            views.setViewVisibility(R.id.temperature, android.view.View.VISIBLE);
            views.setViewVisibility(R.id.condition, android.view.View.VISIBLE);
            views.setViewVisibility(R.id.city, android.view.View.VISIBLE);
            views.setTextViewText(R.id.temperature, weather.temperature);
            views.setTextViewText(R.id.condition, weather.condition);
            views.setTextViewText(R.id.city, weather.city);
            manager.updateAppWidget(widgetId, views);
        } catch (RuntimeException publicationFailure) {
            Log.e(TAG, "Even fallback RemoteViews publication failed", publicationFailure);
        }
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
        // The recovered HTC Sense clock is required to stay 24-hour HH:mm,
        // independent of the Android system's user-facing time preference.
        boolean twentyFourHour=true;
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
                String suffix=landscape?"_l":"_p";
                labels.put("textlabel.weatherclock_tempHi"+suffix,weather.high);
                labels.put("textlabel.weatherclock_templow"+suffix,weather.low);
                labels.put("textlabel.weatherclock_L"+suffix,"Н");
                labels.put("textlabel.temp_H"+suffix,weather.high+" / "+weather.low);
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
            // Original HTC WeatherView explicitly toggles each weather label
            // through FxTextLabel.setVisibility(); M10 frame-zero visibility
            // is not the runtime widget state. Reproduce that state before the
            // first RemoteViews bitmap is published.
            sink.setControlVisible(names.date,true);
            sink.setControlVisible(names.cityName,true);
            if(weather.wmoCode>=0) {
                sink.setControlVisible(names.condition,true);
                sink.setControlVisible(names.currentTemperature,true);
                sink.setControlVisible(names.infoLabel,false);
                sink.setControlVisible(names.highIndicator,true);
                sink.setControlVisible("textlabel.weatherclock_L"+(landscape?"_l":"_p"),true);
                sink.setControlVisible("textlabel.weatherclock_tempHi"+(landscape?"_l":"_p"),true);
                sink.setControlVisible("textlabel.weatherclock_templow"+(landscape?"_l":"_p"),true);
                sink.setControlVisible("textlabel.temp_H"+(landscape?"_l":"_p"),true);
                sink.setControlVisible(names.noWeather,false);
            } else {
                sink.setControlVisible(names.noWeather,true);
                sink.setControlVisible(names.condition,false);
                sink.setControlVisible(names.currentTemperature,false);
                sink.setControlVisible(names.infoLabel,false);
                sink.setControlVisible(names.highIndicator,false);
                sink.setControlVisible("textlabel.weatherclock_L"+(landscape?"_l":"_p"),false);
                sink.setControlVisible("textlabel.weatherclock_tempHi"+(landscape?"_l":"_p"),false);
                sink.setControlVisible("textlabel.weatherclock_templow"+(landscape?"_l":"_p"),false);
                sink.setControlVisible("textlabel.temp_H"+(landscape?"_l":"_p"),false);
            }
            HtcM10SceneAssetLoader.Scene conditionScene=null;
            if(weather.wmoCode>=0) {
                try {
                    // The clock's v14 forecast container uses the matching static
                    // weather_m_XX scene, not the legacy animated Port/s_XX weather-widget scene.
                    String conditionAsset=Sense4HtcWeatherSceneMap.sceneAssetName(
                            weather.wmoCode,!weather.night);
                    conditionScene=HtcM10SceneAssetLoader.loadWeatherConditionScene(
                            context.getAssets(),conditionAsset);
                    sink.setConditionScene(conditionScene);
                    // The icon's FxDynamicImage reaches full opacity at frame 30.
                    // It is a static loaded icon; do not play the unrelated legacy "In"/sunlight timelines.
                    sink.setConditionSceneFrames(HtcM10ConditionSceneRenderer.staticFrameOverrides(
                            conditionScene,30f));
                } catch(IOException|JSONException conditionSceneUnavailable) {
                    // Keep weather text even when the original M10 condition scene is unavailable.
                }
            }
            AnimationSession session=new AnimationSession(context.getApplicationContext(),
                    manager,widgetId,scene,sink,conditionScene,names.date,
                    names.weatherTypeTimelineOffset,names.currentTemperature,
                    initialHour24,initialMinute,twentyFourHour);
            java.util.List<String> missingTextures=sink.missingTextureControls();
            if(!missingTextures.isEmpty()) {
                Log.w(TAG,"M10 scene has "+missingTextures.size()
                        +" unresolved texture controls: "+missingTextures.subList(
                                0,Math.min(20,missingTextures.size())));
            }
            sink.setRenderListener(session::publish);
            SESSIONS.put(widgetId,session);
            session.playForecastContainerIntro();
            session.applyWeatherLayout(weather);
            Bitmap bitmap=requireVisibleBitmap(sink.render(),widthPx,heightPx);
            views.setImageViewBitmap(R.id.m10_scene,bitmap);
            views.setViewVisibility(R.id.date,android.view.View.GONE);
            views.setViewVisibility(R.id.temperature,android.view.View.GONE);
            views.setViewVisibility(R.id.condition,android.view.View.GONE);
            views.setViewVisibility(R.id.city,android.view.View.GONE);
            views.setViewVisibility(R.id.clock,android.view.View.GONE);
        } catch(IOException|JSONException|RuntimeException sceneUnavailable) {
            Log.e(TAG, "Original HTC M10 scene could not be loaded/rendered; using visible clock fallback", sceneUnavailable);
            AnimationSession failedSession=SESSIONS.remove(widgetId);
            if(failedSession!=null) failedSession.stop();
            views.setViewVisibility(R.id.m10_scene,android.view.View.GONE);
            views.setViewVisibility(R.id.clock,android.view.View.VISIBLE);
            views.setViewVisibility(R.id.date,android.view.View.VISIBLE);
            views.setViewVisibility(R.id.temperature,android.view.View.VISIBLE);
            views.setViewVisibility(R.id.condition,android.view.View.VISIBLE);
            views.setViewVisibility(R.id.city,android.view.View.VISIBLE);
            views.setTextViewText(R.id.temperature,weather.temperature);
            views.setTextViewText(R.id.condition,weather.condition+" · "+weather.dailyRange());
            views.setTextViewText(R.id.city,weather.city);
        }
        manager.updateAppWidget(widgetId,views);
    }

    static synchronized void remove(int widgetId) {
        AnimationSession session=SESSIONS.remove(widgetId);
        if(session!=null)session.stop();
        PENDING_WEATHER.remove(widgetId);
    }
    static synchronized void removeAll() {
        for(AnimationSession session:SESSIONS.values())session.stop();
        SESSIONS.clear();
        PENDING_WEATHER.clear();
    }
    static synchronized void onDateChanged(Context context) {
        AppWidgetManager manager=AppWidgetManager.getInstance(context);
        int[] ids=manager.getAppWidgetIds(new android.content.ComponentName(
                context,HtcSenseClockWidgetProvider.class));
        String date=new SimpleDateFormat("EEE, d MMM",Locale.getDefault()).format(new Date());
        for(int id:ids) {
            AnimationSession session=SESSIONS.get(id);
            if(session==null) update(context,manager,id);
            else {
                // The date broadcast is a calendar-only fast path. Do not
                // feed a new time into DigitControl here: that would stop and
                // restart its active M10 timeline at midnight. The regular
                // minute tick updates the digits independently.
                session.sink.setTextLabel(session.dateControl,date);
            }
        }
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
            else {
                session.controller.onTimeChanged(hour,minute);
                // Keep the date label in step with local calendar time. The
                // DATE_CHANGED broadcast is the midnight fast path; this tick
                // also repairs missed broadcasts without waiting for weather refresh.
                session.sink.setTextLabel(session.dateControl,
                        new SimpleDateFormat("EEE, d MMM",Locale.getDefault()).format(new Date()));
                WeatherSnapshot pending=PENDING_WEATHER.get(id);
                if(pending!=null&&!WeatherRefreshGate.shouldDefer(
                        session.controller.isHourAnimating(),session.controller.isMinuteAnimating())) {
                    PENDING_WEATHER.remove(id);
                    update(context,manager,id,pending);
                }
            }
        }
        if(ids.length>0) Sense4WeatherProvider.refreshIfStale(context,snapshot ->
                publishWeatherSnapshot(context,manager,ids,snapshot));
    }

    private static synchronized void publishWeatherSnapshot(Context context,
            AppWidgetManager manager,int[] requestedIds,WeatherSnapshot snapshot) {
        if(requestedIds==null||snapshot==null)return;
        int[] currentIds=manager.getAppWidgetIds(new android.content.ComponentName(
                context,HtcSenseClockWidgetProvider.class));
        for(int id:requestedIds) {
            boolean stillPresent=false;
            for(int currentId:currentIds)if(currentId==id){stillPresent=true;break;}
            if(!stillPresent) {
                PENDING_WEATHER.remove(id);
                continue;
            }
            AnimationSession session=SESSIONS.get(id);
            if(session!=null&&WeatherRefreshGate.shouldDefer(
                    session.controller.isHourAnimating(),session.controller.isMinuteAnimating())) {
                PENDING_WEATHER.put(id,snapshot);
            } else {
                PENDING_WEATHER.remove(id);
                update(context,manager,id,snapshot);
            }
        }
    }

    private static Bitmap requireVisibleBitmap(Bitmap bitmap,int expectedWidth,int expectedHeight)
            throws IOException {
        if(bitmap==null||bitmap.isRecycled())
            throw new IOException("M10 renderer returned a null or recycled Bitmap");
        int width=bitmap.getWidth(),height=bitmap.getHeight();
        if(width<=0||height<=0||(expectedWidth>0&&width!=expectedWidth)
                ||(expectedHeight>0&&height!=expectedHeight))
            throw new IOException("M10 Bitmap has invalid dimensions: "+width+"x"+height
                    +", expected "+expectedWidth+"x"+expectedHeight);
        int[] pixels=new int[width*height];
        bitmap.getPixels(pixels,0,width,0,0,width,height);
        int visible=0,nearWhite=0,minX=width,minY=height,maxX=-1,maxY=-1;
        java.util.HashSet<Integer> distinctColors=new java.util.HashSet<>();
        for(int y=0;y<height;y++) for(int x=0;x<width;x++) {
            int color=pixels[y*width+x];
            int alpha=android.graphics.Color.alpha(color);
            if(alpha>8) {
                visible++;
                if(alpha>220
                        &&android.graphics.Color.red(color)>242
                        &&android.graphics.Color.green(color)>242
                        &&android.graphics.Color.blue(color)>242) nearWhite++;
                if(distinctColors.size()<8) distinctColors.add(color);
                if(x<minX)minX=x;
                if(x>maxX)maxX=x;
                if(y<minY)minY=y;
                if(y>maxY)maxY=y;
            }
        }
        if(visible<12||maxX-minX<2||maxY-minY<2)
            throw new IOException("M10 renderer returned an effectively transparent frame: "
                    +visible+" visible pixels in "+width+"x"+height);
        if(distinctColors.size()<4)
            throw new IOException("M10 renderer returned a nearly uniform blank rectangle: "
                    +distinctColors.size()+" distinct visible colors in "+width+"x"+height);
        // The native HTC clock/weather scene is a transparent composition of
        // textured sprites and labels, not an opaque white panel. A nearly
        // full-frame white bitmap is the known failure mode seen on-device;
        // reject it so RemoteViews publishes the readable clock fallback
        // instead of covering the widget with a blank white rectangle.
        if(visible>0&&nearWhite>=visible*0.90d)
            throw new IOException("M10 renderer returned a white blank frame: "
                    +nearWhite+"/"+visible+" near-white pixels in "+width+"x"+height);
        Log.i(TAG,"M10 frame validated: "+width+"x"+height+", visiblePixels="+visible
                +", distinctColors="+distinctColors.size()
                +", bounds=["+minX+","+minY+".."+maxX+","+maxY+"]");
        return bitmap;
    }

    /** Select the visible neutral pose from the original weather parent opacity track. */
    static HtcM10SceneAssetLoader.Control weatherTypeParent(
            HtcM10SceneAssetLoader.Scene scene,String weatherControlName) {
        if(scene==null||weatherControlName==null)return null;
        HtcM10SceneAssetLoader.Control current=scene.control(weatherControlName);
        int guard=0;
        while(current!=null&&guard++<=scene.controls.size()) {
            if(ClockWeatherControlNames.WEATHER_TYPE_PARENT.equals(current.name))return current;
            HtcM10SceneAssetLoader.Control parent=HtcM10HierarchyTransform.inferredParent(scene,current);
            if(parent==null&&current.parentOffset!=null)parent=scene.controlAtOffset(current.parentOffset);
            current=parent;
        }
        return null;
    }

    static HtcM10SceneAssetLoader.Control tiltTimelineForWeather(
            HtcM10SceneAssetLoader.Scene scene,String weatherControlName) {
        if(scene==null)return null;
        // FxWeatherControls resolves timeline.tiltanim by scene-wide name lookup
        // (getDescendants), not by walking upward from Clock_weather_type.
        // The recovered M10 export can omit the reverse owner edge, so ancestry
        // lookup alone incorrectly leaves the entire weather branch at opacity 0.
        HtcM10SceneAssetLoader.Control tilt=scene.timeline(ClockWeatherControlNames.TILT_TIMELINE);
        if(tilt!=null)return tilt;
        HtcM10SceneAssetLoader.Control current=weatherTypeParent(scene,weatherControlName);
        int guard=0;
        while(current!=null&&guard++<=scene.controls.size()) {
            if(ClockWeatherControlNames.TILT_TIMELINE.equals(current.name)&&current.isTimeline())
                return current;
            HtcM10SceneAssetLoader.Control parent=HtcM10HierarchyTransform.inferredParent(scene,current);
            if(parent==null&&current.parentOffset!=null)parent=scene.controlAtOffset(current.parentOffset);
            current=parent;
        }
        return null;
    }

    static float initialTiltFrame(HtcM10SceneAssetLoader.Scene scene) {
        return initialTiltFrame(scene,ClockWeatherControlNames.forOrientation(true).currentTemperature);
    }

    static float initialTiltFrame(HtcM10SceneAssetLoader.Scene scene,String weatherControlName) {
        if(scene==null)return 0f;
        HtcM10SceneAssetLoader.Control parent=weatherTypeParent(scene,weatherControlName);
        HtcM10SceneAssetLoader.Property opacity=parent==null?null:parent.property("Opacity");
        if(opacity==null||opacity.track==null)return 0f;
        int[] keyframes=opacity.track.frames();
        float selected=keyframes.length==0?0f:keyframes[0];
        float maximum=-Float.MAX_VALUE;
        for(int frame:keyframes) {
            float value=opacity.track.sampleScalar(frame,FusionFxTimeMapFunction.LINEAR);
            if(value>maximum) {
                maximum=value;
                selected=frame;
            }
        }
        return selected;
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
        Intent intent=new Intent(context,io.github.neptaligonzalez7.weather4.WeatherActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(context,id*2+1,intent,
                PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }

    private static final class AnimationSession {
        final Context context; final AppWidgetManager manager; final int widgetId;
        final HtcM10ClockDigitRenderSink sink;
        final HtcM10SceneAssetLoader.Scene scene;
        final HtcClockDigitPlaybackController controller;
        final HtcM10TimelineExecutor weatherLayout;
        HtcM10TimelineExecutor forecastContainerTimeline;
        final HtcM10SceneAssetLoader.Scene conditionScene;
        final String dateControl;
        final String weatherLayoutTimelineOffset;
        final String weatherParentControlName;
        final String forecastContainerOffset;
        boolean pendingWeatherApplyPosted;
        AnimationSession(Context context,AppWidgetManager manager,int widgetId,
                HtcM10SceneAssetLoader.Scene scene,HtcM10ClockDigitRenderSink sink,
                HtcM10SceneAssetLoader.Scene conditionScene,String dateControl,String weatherLayoutTimelineOffset,
                String weatherParentControlName,int initialHour24,int initialMinute,
                boolean twentyFourHour) {
            this.context=context;this.manager=manager;this.widgetId=widgetId;this.sink=sink;
            this.scene=scene;
            this.conditionScene=conditionScene;
            this.dateControl=dateControl;
            this.weatherLayoutTimelineOffset=weatherLayoutTimelineOffset;
            this.weatherParentControlName=weatherParentControlName;
            HtcM10SceneAssetLoader.Control forecastContainer=
                    scene.control(ClockWeatherControlNames.FORECAST_CONTAINER);
            this.forecastContainerOffset=forecastContainer==null?null:forecastContainer.offset;
            AndroidHandlerScheduler scheduler=new AndroidHandlerScheduler();
            controller=new HtcClockDigitPlaybackController(scene,scheduler,
                    sink,initialHour24,initialMinute,33L,twentyFourHour);
            weatherLayout=new HtcM10TimelineExecutor(scene,scheduler,
                    (name,frame,controls,completed,event)->sink.onTimelineFrame(
                            name,frame,controls,completed,event),null,33L);
            // HTC's WeatherClock.doTiltChanged() continuously samples the
            // ancestor timeline.tiltan. Without its initial pose the parent
            // Clock_weather_type keeps opacity=0 and hides every weather label.
            HtcM10SceneAssetLoader.Control weatherParent=weatherTypeParent(
                    scene,weatherParentControlName);
            float weatherPose=initialTiltFrame(scene,weatherParentControlName);
            // Apply the exact active Clock_weather_type branch first. Some
            // flattened M10 exports omit the reverse child edge from tiltan,
            // so sampling only the ancestor timeline can leave this node at
            // its hidden frame-zero opacity.
            if(weatherParent!=null) weatherLayout.setControlFrameAtOffset(
                    weatherParent.offset,weatherPose);
            HtcM10SceneAssetLoader.Control tilt=tiltTimelineForWeather(scene,weatherParentControlName);
            if(tilt!=null) weatherLayout.setFrameAtOffset(tilt.offset,weatherPose);
            // The v14 weather_m_XX child is a static icon scene. Its loaded
            // frame is sampled once by HtcM10ConditionSceneRenderer above.
            // The parent FxSceneContainer owns the In/Rest transition and its
            // animated position/scale tracks; replay those on the parent scene.
            forecastContainerTimeline=new HtcM10TimelineExecutor(scene,scheduler,
                    (name,frame,controls,completed,event)-> {
                        sink.onTimelineFrame(name,frame,controls,completed,event);
                        if(completed&&forecastContainerOffset!=null
                                &&forecastContainerOffset.equals(name)) {
                            forecastContainerTimeline.playMarkerAtOffset(forecastContainerOffset,
                                    "Rest",FusionFxPlaybackMode.LOOPING,1.0f,false,0,
                                    FusionFxTimeMapFunction.LINEAR);
                        }
                    },null,33L);
        }
        void playForecastContainerIntro() {
            if(conditionScene==null||forecastContainerOffset==null)return;
            forecastContainerTimeline.playMarkerAtOffset(forecastContainerOffset,
                    "In",FusionFxPlaybackMode.STOP_AT_END,1.0f,true,0,
                    FusionFxTimeMapFunction.LINEAR);
        }
        void applyWeatherLayout(WeatherSnapshot weather) {
            String marker=HtcClockPlaybackScript.weatherTemperatureLayoutMarker(
                    weather.high,weather.low);
            weatherLayout.playMarkerAtOffset(weatherLayoutTimelineOffset,
                    marker,FusionFxPlaybackMode.STOP_AT_END,1.0f,true,0,
                    FusionFxTimeMapFunction.LINEAR);

            // Preserve the two independent HTC weather poses in the flattened
            // M10 export. The tilt pose controls Clock_weather_type opacity;
            // the nested weather_type marker controls the label arrangement.
            // Sampling only the parent leaves the nested timeline at frame zero.
            HtcM10SceneAssetLoader.Control weatherParent=weatherTypeParent(
                    scene,weatherParentControlName);
            if(weatherParent!=null) {
                float pose=initialTiltFrame(scene,weatherParentControlName);
                weatherLayout.setControlFrameAtOffset(weatherParent.offset,pose);
            }
            float layoutFrame="position_1".equals(marker)?0f:
                    "position_2".equals(marker)?5f:10f;
            weatherLayout.setControlFrameAtOffset(weatherLayoutTimelineOffset,layoutFrame);
        }

        void stop() {
            controller.stop();
            weatherLayout.stop(weatherLayoutTimelineOffset);
            if(forecastContainerTimeline!=null&&forecastContainerOffset!=null)
                forecastContainerTimeline.stop(forecastContainerOffset);
        }
        void publish() {
            Bitmap bitmap;
            try {
                bitmap=requireVisibleBitmap(sink.render(),-1,-1);
            } catch(IOException|RuntimeException invalidFrame) {
                Log.e(TAG,"M10 animation produced an invalid frame; restoring visible fallback",invalidFrame);
                if(SESSIONS.get(widgetId)==this) SESSIONS.remove(widgetId);
                stop();
                WeatherSnapshot cached;
                try { cached=Sense4WeatherProvider.cached(context); }
                catch(RuntimeException unavailable) { cached=WeatherSnapshot.unavailable(); }
                publishFallback(context,manager,widgetId,cached);
                return;
            }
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
            schedulePendingWeatherApply(this);
        }
    }

    /**
     * A digit-complete frame is published after the sequence marks itself idle.
     * Apply deferred weather on the main queue, outside the M10 playback callback,
     * rather than waiting for the next minute tick.
     */
    private static synchronized void schedulePendingWeatherApply(AnimationSession session) {
        if (session == null || session.pendingWeatherApplyPosted
                || WeatherRefreshGate.shouldDefer(
                        session.controller.isHourAnimating(),
                        session.controller.isMinuteAnimating())
                || !PENDING_WEATHER.containsKey(session.widgetId)) return;
        session.pendingWeatherApplyPosted = true;
        new Handler(Looper.getMainLooper()).post(() -> {
            synchronized (WidgetRenderer.class) {
                session.pendingWeatherApplyPosted = false;
                if (SESSIONS.get(session.widgetId) != session) return;
                WeatherSnapshot pending = PENDING_WEATHER.get(session.widgetId);
                if (pending == null || WeatherRefreshGate.shouldDefer(
                        session.controller.isHourAnimating(),
                        session.controller.isMinuteAnimating())) return;
                PENDING_WEATHER.remove(session.widgetId);
                update(session.context, session.manager, session.widgetId, pending);
            }
        });
    }
}
