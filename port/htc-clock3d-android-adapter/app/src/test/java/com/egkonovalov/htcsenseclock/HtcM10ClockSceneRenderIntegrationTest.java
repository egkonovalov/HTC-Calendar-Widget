package com.egkonovalov.htcsenseclock;

import android.content.Context;
import android.graphics.Bitmap;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.Assert.assertTrue;

/** Exercises the real packaged HTC M10 clock scene, textures and Canvas renderer. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class HtcM10ClockSceneRenderIntegrationTest {
    @Test public void originalClockSceneProducesVisibleTexturedPixels() throws Exception {
        Context context=RuntimeEnvironment.getApplication();
        HtcM10SceneAssetLoader.Scene scene=HtcM10SceneAssetLoader.load(
                context.getAssets(),"clock_weather_half.m10");
        ClockWeatherControlNames names=ClockWeatherControlNames.forOrientation(true);
        Map<String,String> labels=new LinkedHashMap<>();
        labels.put(names.date,"Чт, 1 янв");
        labels.put(names.cityName,"Киев");
        labels.put(names.condition,"Ясно");
        labels.put(names.currentTemperature,"+3°");
        labels.put("textlabel.weatherclock_tempHi_l","4°");
        labels.put("textlabel.weatherclock_templow_l","-1°");
        labels.put("textlabel.weatherclock_L_l","Н");
        labels.put("textlabel.temp_H_l","В 4°  Н -1°");
        labels.put(names.highIndicator,"В");

        HtcM10ClockDigitRenderSink sink=new HtcM10ClockDigitRenderSink(
                context.getAssets(),scene,530,344,1f,true,labels,10,8);
        // Reproduce real widget startup: DigitControl runtimes seed their
        // nested tile-flip timelines before the first bitmap is drawn.
        HtcM10TimelineExecutor.Scheduler scheduler=new HtcM10TimelineExecutor.Scheduler() {
            @Override public long nowMillis() { return 0L; }
            @Override public void postDelayed(Runnable task,long delayMillis) { /* deterministic: no animation */ }
            @Override public void remove(Runnable task) { }
        };
        HtcClockDigitPlaybackController clock=new HtcClockDigitPlaybackController(
                scene,scheduler,sink,10,8,16L,true);
        // Mirror the real widget's weather-layout startup. The marker's first
        // pose must be applied synchronously before RemoteViews receives its
        // first bitmap, not only on a later Handler callback.
        HtcM10TimelineExecutor weatherLayout=new HtcM10TimelineExecutor(
                scene,scheduler,(name,frame,controls,completed,event)->
                        sink.onTimelineFrame(name,frame,controls,completed,event),null,33L);
        HtcM10SceneAssetLoader.Control selectedWeatherParent=WidgetRenderer.weatherTypeParent(
                scene,names.currentTemperature);
        float weatherPose=WidgetRenderer.initialTiltFrame(scene,names.currentTemperature);
        System.out.println("HTC_WEATHER_PARENT name="+names.currentTemperature
                +" parent="+(selectedWeatherParent==null?"missing":selectedWeatherParent.name+"@"+selectedWeatherParent.offset)
                +" pose="+weatherPose);
        if(selectedWeatherParent!=null) {
            HtcM10SceneAssetLoader.Property parentOpacity=selectedWeatherParent.property("Opacity");
            StringBuilder values=new StringBuilder();
            if(parentOpacity!=null&&parentOpacity.track!=null) {
                for(int frame:parentOpacity.track.frames())
                    values.append(frame).append('=').append(parentOpacity.track.sampleScalar(
                            frame,FusionFxTimeMapFunction.LINEAR)).append(';');
            }
            System.out.println("HTC_WEATHER_PARENT_TRACK offset="+selectedWeatherParent.offset
                    +" opacity="+(parentOpacity==null?"missing":parentOpacity.track==null?"static":values));
            weatherLayout.setControlFrameAtOffset(selectedWeatherParent.offset,weatherPose);
            HtcM10HierarchyTransform.World parentWorld=HtcM10HierarchyTransform.resolve(
                    scene,selectedWeatherParent,sink.sampledFrames());
            System.out.println("HTC_WEATHER_PARENT_WORLD opacity="+parentWorld.opacity
                    +" visible="+parentWorld.visible+" sampled="+sink.sampledFrames().keySet());
        }
        HtcM10SceneAssetLoader.Control tiltTimeline=WidgetRenderer.tiltTimelineForWeather(
                scene,names.currentTemperature);
        if(tiltTimeline!=null) {
            System.out.println("HTC_TILT_PARENT offset="+tiltTimeline.offset
                    +" frame="+weatherPose+" markers="+tiltTimeline.markers.size());
            weatherLayout.setFrameAtOffset(tiltTimeline.offset,weatherPose);
        } else System.out.println("HTC_TILT_PARENT missing");
        HtcM10SceneAssetLoader.Control weatherTimeline=scene.controlAtOffset(names.weatherTypeTimelineOffset);
        if(weatherTimeline!=null) {
            StringBuilder markers=new StringBuilder();
            for(HtcM10SceneAssetLoader.Marker marker:weatherTimeline.markers)
                markers.append(marker.name).append('@').append(marker.frame)
                        .append(marker.truncated?"(truncated)":"").append(';');
            System.out.println("HTC_WEATHER_LAYOUT_TIMELINE offset="+weatherTimeline.offset
                    +" markers="+markers+" children="+weatherTimeline.childOffsets.size());
        } else System.out.println("HTC_WEATHER_LAYOUT_TIMELINE missing offset="+names.weatherTypeTimelineOffset);
        int weatherTrackCount=0;
        for(HtcM10SceneAssetLoader.Control control:scene.controls) {
            if(weatherTrackCount>=45)break;
            if(!control.name.toLowerCase(java.util.Locale.ROOT).contains("weather")
                    ||!HtcM10TextureNameResolver.looksLikeTextureControl(control.name))continue;
            HtcM10SceneAssetLoader.Property opacity=control.property("Opacity");
            if(opacity==null||opacity.track==null)continue;
            StringBuilder track=new StringBuilder();
            for(int frame:opacity.track.frames())
                track.append(frame).append('=').append(opacity.track.sampleScalar(
                        frame,FusionFxTimeMapFunction.LINEAR)).append(';');
            System.out.println("HTC_WEATHER_TEXTURE name="+control.name+" offset="+control.offset
                    +" parent="+control.parentOffset+" opacity="+track);
            weatherTrackCount++;
        }
        weatherLayout.playMarkerAtOffset(names.weatherTypeTimelineOffset,"position_3",
                FusionFxPlaybackMode.STOP_AT_END,1.0f,true,0,
                FusionFxTimeMapFunction.LINEAR);
        // Mirror the production weather-condition scene binding as well as the
        // weather text/layout. The HTC clock's icon is a separate M10 scene.
        HtcM10SceneAssetLoader.Scene conditionScene=HtcM10SceneAssetLoader.loadWeatherConditionScene(
                context.getAssets(),Sense4HtcWeatherSceneMap.sceneAssetName(0,false));
        sink.setConditionScene(conditionScene);
        sink.setConditionSceneFrames(HtcM10ConditionSceneRenderer.staticFrameOverrides(
                conditionScene,30f));
        // The production AnimationSession also plays the forecast FxSceneContainer
        // "In" marker before publishing the first stable widget frame. Drive that
        // timeline to completion here; the no-op clock scheduler above deliberately
        // leaves digit flips at their initial pose and must not leave the weather
        // container at its frame-zero (hidden) pose.
        HtcM10SceneAssetLoader.Control forecastContainer=scene.control(
                ClockWeatherControlNames.FORECAST_CONTAINER);
        if(forecastContainer!=null) {
            HtcM10TimelineExecutor.Scheduler weatherScheduler=new HtcM10TimelineExecutor.Scheduler() {
                private long now;
                @Override public long nowMillis() { return now; }
                @Override public void postDelayed(Runnable task,long delayMillis) {
                    now+=Math.max(1L,delayMillis);
                    task.run();
                }
                @Override public void remove(Runnable task) { }
            };
            HtcM10TimelineExecutor forecastTimeline=new HtcM10TimelineExecutor(
                    scene,weatherScheduler,(name,frame,controls,completed,event)->
                            sink.onTimelineFrame(name,frame,controls,completed,event),null,33L);
            forecastTimeline.playMarkerAtOffset(forecastContainer.offset,"In",
                    FusionFxPlaybackMode.STOP_AT_END,1.0f,false,0,
                    FusionFxTimeMapFunction.LINEAR);
        }
        // Match production ordering: the forecast-container intro is played
        // before AnimationSession.applyWeatherLayout(). Reassert the two exact
        // weather poses after that scene-container callback, which can otherwise
        // leave the flattened parent/timeline chain at frame zero.
        if(selectedWeatherParent!=null)
            weatherLayout.setControlFrameAtOffset(selectedWeatherParent.offset,weatherPose);
        weatherLayout.setControlFrameAtOffset(names.weatherTypeTimelineOffset,10f);

        // Mirror WeatherView.setWeatherViewVisibility(true) from HTC's original
        // FxWeatherControls startup; M10-authored initial Visible flags are not
        // the live weather widget state.
        sink.setControlVisible(names.date,true);
        sink.setControlVisible(names.cityName,true);
        sink.setControlVisible(names.condition,true);
        sink.setControlVisible(names.currentTemperature,true);
        sink.setControlVisible(names.infoLabel,false);
        sink.setControlVisible("textlabel.weatherclock_tempHi_l",true);
        sink.setControlVisible("textlabel.weatherclock_templow_l",true);
        sink.setControlVisible("textlabel.weatherclock_L_l",true);
        sink.setControlVisible("textlabel.temp_H_l",true);
        sink.setControlVisible(names.highIndicator,true);
        sink.setControlVisible(names.noWeather,false);
        assertTrue("clock startup did not seed any M10 timeline frames",
                !sink.sampledFrames().isEmpty());
        assertTrue("clock startup did not bind initial digit frames",
                !sink.digitFrameOverrides().isEmpty());
        assertTrue("weather parent was incorrectly assigned a digit timeline",
                HtcM10CanvasRenderer.digitTimelineForControl(
                        scene,selectedWeatherParent,sink.digitFrameOverrides())==null);
        HtcM10SceneAssetLoader.Control landscapeWeatherLabel=scene.control(names.currentTemperature);
        assertTrue("weather label was incorrectly assigned a digit timeline",
                HtcM10CanvasRenderer.digitTimelineForControl(
                        scene,landscapeWeatherLabel,sink.digitFrameOverrides())==null);
        HtcM10SceneAssetLoader.Control infoTimeline=scene.timeline(ClockWeatherControlNames.INFO_TIMELINE);
        if(infoTimeline!=null) {
            StringBuilder markers=new StringBuilder();
            for(HtcM10SceneAssetLoader.Marker marker:infoTimeline.markers)
                markers.append(marker.name).append('@').append(marker.frame)
                        .append(marker.truncated?"(truncated)":"").append(';');
            System.out.println("HTC_INFO_TIMELINE offset="+infoTimeline.offset+" markers="+markers);
        } else System.out.println("HTC_INFO_TIMELINE missing");
        HtcM10SceneAssetLoader.Control tiltTimelineDiagnostics=scene.timeline(ClockWeatherControlNames.TILT_TIMELINE);
        if(tiltTimelineDiagnostics!=null) {
            StringBuilder tiltMarkers=new StringBuilder();
            for(HtcM10SceneAssetLoader.Marker marker:tiltTimelineDiagnostics.markers)
                tiltMarkers.append(marker.name).append('@').append(marker.frame).append(';');
            System.out.println("HTC_TILT_TIMELINE offset="+tiltTimelineDiagnostics.offset+" markers="+tiltMarkers);
        } else System.out.println("HTC_TILT_TIMELINE missing");
        HtcM10SceneAssetLoader.Control weatherParent=scene.control(ClockWeatherControlNames.WEATHER_TYPE_PARENT);
        if(weatherParent!=null) {
            HtcM10SceneAssetLoader.Property opacity=weatherParent.property("Opacity");
            if(opacity!=null&&opacity.track!=null) {
                StringBuilder track=new StringBuilder();
                for(int frame:opacity.track.frames())
                    track.append(frame).append('=').append(opacity.track.sampleScalar(
                            frame,FusionFxTimeMapFunction.LINEAR)).append(';');
                System.out.println("HTC_WEATHER_PARENT offset="+weatherParent.offset
                        +" opacityTrack="+track);
            }
        }
        for(String labelName:new String[]{names.date,names.cityName,names.condition,
                names.currentTemperature,names.infoLabel,names.noWeather}) {
            HtcM10SceneAssetLoader.Control label=scene.control(labelName);
            if(label==null) { System.out.println("HTC_LABEL missing="+labelName); continue; }
            StringBuilder chain=new StringBuilder();
            HtcM10SceneAssetLoader.Control current=label;
            int guard=0;
            while(current!=null&&guard++<8) {
                HtcM10ControlFrame sampled=sink.sampledFrames().get(current.offset);
                HtcM10RenderTransform local=null;
                try { local=HtcM10RenderTransform.resolve(current,sampled); }
                catch(IllegalArgumentException ignored) { }
                chain.append(current.name).append('@').append(current.offset)
                        .append("[parent=").append(current.parentOffset)
                        .append(",opacity=").append(local==null?"ERR":local.opacity)
                        .append(",animated=").append(current.property("Opacity")!=null
                                &&current.property("Opacity").isAnimated()).append("] <- ");
                HtcM10SceneAssetLoader.Control parent=HtcM10HierarchyTransform.inferredParent(scene,current);
                if(parent==null&&current.parentOffset!=null) parent=scene.controlAtOffset(current.parentOffset);
                current=parent;
            }
            try {
                HtcM10HierarchyTransform.World world=HtcM10HierarchyTransform.resolve(
                        scene,label,sink.sampledFrames());
                System.out.println("HTC_LABEL name="+labelName+" worldOpacity="+world.opacity
                        +" visible="+world.visible+" layer="+world.layer+" chain="+chain);
            } catch(IllegalArgumentException failure) {
                System.out.println("HTC_LABEL name="+labelName+" resolveError="+failure
                        +" chain="+chain);
            }
        }
        // Trace the exact opacity/frame inheritance for a few digit sprites.
        int tracedDigitSprites=0;
        for(HtcM10SceneAssetLoader.Control sprite:scene.controls) {
            if(!sprite.name.matches("[0-9]_(top|bottom)")||tracedDigitSprites++>=6) continue;
            StringBuilder chain=new StringBuilder();
            HtcM10SceneAssetLoader.Control node=sprite;
            int guard=0;
            while(node!=null&&guard++<8) {
                HtcM10ControlFrame sampled=sink.sampledFrames().get(node.offset);
                HtcM10RenderTransform local=null;
                try { local=HtcM10RenderTransform.resolve(node,sampled); }
                catch(IllegalArgumentException ignored) { }
                chain.append(node.name).append('@').append(node.offset)
                        .append("{frame=").append(sampled==null?"none":"sampled")
                        .append(",opacity=").append(local==null?"ERR":local.opacity).append("} <- ");
                HtcM10SceneAssetLoader.Control parent=HtcM10HierarchyTransform.inferredParent(scene,node);
                if(parent==null&&node.parentOffset!=null) parent=scene.controlAtOffset(node.parentOffset);
                node=parent;
            }
            System.out.println("HTC_DIGIT_CHAIN sprite="+sprite.name+" offset="+sprite.offset
                    +" selectedFrames="+sink.digitFrameOverrides()+" chain="+chain);
        }
        // Report the actual render-time world state for the weather panel and labels.
        for(String targetName:new String[]{"clock_weather_panel_l.pn","clock_weather_panel.pn",
                names.date,names.cityName,names.condition,names.currentTemperature}) {
            HtcM10SceneAssetLoader.Control target=scene.control(targetName);
            if(target==null) { System.out.println("HTC_WEATHER_NODE missing="+targetName); continue; }
            try {
                HtcM10HierarchyTransform.World world=HtcM10HierarchyTransform.resolve(
                        scene,target,sink.sampledFrames(),sink.visibilityOverrides());
                HtcM10ControlFrame sampled=sink.sampledFrames().get(target.offset);
                System.out.println("HTC_WEATHER_NODE name="+targetName+" offset="+target.offset
                        +" sampled="+(sampled!=null)+" world="+world.x+","+world.y+","+world.z
                        +" layer="+world.layer+" opacity="+world.opacity+" visible="+world.visible);
            } catch(RuntimeException failure) {
                System.out.println("HTC_WEATHER_NODE_ERROR name="+targetName+" error="+failure);
            }
        }
        Bitmap bitmap=sink.render();
        assertTrue("M10 renderer returned no bitmap",bitmap!=null&&!bitmap.isRecycled());
        // Preserve the actual failing frame in the CI artifact so a blank
        // result can be diagnosed visually instead of inferred from a count.
        java.io.File diagnostics=new java.io.File("build/outputs/clock-render-diagnostics");
        if(!diagnostics.exists()&&!diagnostics.mkdirs())
            throw new java.io.IOException("Cannot create render diagnostics directory");
        try(java.io.FileOutputStream out=new java.io.FileOutputStream(
                new java.io.File(diagnostics,"original-clock-weather-render.png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG,100,out);
        }
        int[] pixels=new int[bitmap.getWidth()*bitmap.getHeight()];
        bitmap.getPixels(pixels,0,bitmap.getWidth(),0,0,bitmap.getWidth(),bitmap.getHeight());
        int visible=0;
        java.util.HashSet<Integer> colors=new java.util.HashSet<>();
        for(int color:pixels) {
            if((color>>>24)>8) {
                visible++;
                if(colors.size()<64) colors.add(color);
            }
        }
        assertTrue("Original HTC M10 scene rendered too few visible pixels: "+visible
                        +" rendererDiagnostics="+HtcM10TextureRenderer.diagnosticSummary(),
                visible>1000);
        assertTrue("Original HTC M10 scene lacks textured/color detail: "+colors.size(),
                colors.size()>8);
        String renderer=HtcM10TextureRenderer.diagnosticSummary();
        System.out.println("HTC_RENDER_DIAGNOSTICS="+renderer);
        java.util.regex.Matcher drawn=java.util.regex.Pattern.compile("drawCalls=(\\d+)").matcher(renderer);
        int drawCalls=drawn.find()?Integer.parseInt(drawn.group(1)):0;
        assertTrue("Original HTC scene did not draw its textured surfaces: "+renderer,
                drawCalls>=10);

        // Grey gradient/background pixels are not scene content. Count only
        // bright glyph/texture pixels or genuinely chromatic weather artwork.
        // The previous same-row edge comparison counted the gradient itself and
        // allowed a single clipped digit to pass as a complete clock/weather UI.
        int leftContent=0,rightContent=0,lowerContent=0;
        int minX=bitmap.getWidth(),maxX=-1;
        for(int y=0;y<bitmap.getHeight();y++) {
            for(int x=0;x<bitmap.getWidth();x++) {
                int color=pixels[y*bitmap.getWidth()+x];
                int red=(color>>16)&255,green=(color>>8)&255,blue=color&255;
                int brightest=Math.max(red,Math.max(green,blue));
                int darkest=Math.min(red,Math.min(green,blue));
                boolean scenePixel=brightest>=205 || brightest-darkest>=22;
                if(!scenePixel) continue;
                if(x<bitmap.getWidth()/2) leftContent++; else rightContent++;
                if(y>=bitmap.getHeight()*2/3) lowerContent++;
                minX=Math.min(minX,x);
                maxX=Math.max(maxX,x);
            }
        }
        System.out.println("HTC_COMPOSITION_CONTENT left="+leftContent+" right="+rightContent
                +" lower="+lowerContent+" span="+(maxX-minX+1));
        assertTrue("HTC clock face is missing from the left half: left="+leftContent
                        +", right="+rightContent+", "+renderer,
                leftContent>200);
        assertTrue("HTC weather panel is missing from the right half: left="+leftContent
                        +", right="+rightContent+", "+renderer,
                rightContent>200);
        assertTrue("HTC date/condition lower band is missing: lower="+lowerContent
                        +", "+renderer,
                lowerContent>80);
        assertTrue("HTC composition is horizontally clipped: visible X span="
                        +(maxX-minX+1)+" of "+bitmap.getWidth(),
                maxX-minX+1>bitmap.getWidth()*0.60f);
    }
}
