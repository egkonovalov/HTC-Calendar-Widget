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
        labels.put(names.infoLabel,"В 4°  Н -1°");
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
        weatherLayout.playMarkerAtOffset(names.weatherTypeTimelineOffset,"position_3",
                FusionFxPlaybackMode.STOP_AT_END,1.0f,true,0,
                FusionFxTimeMapFunction.LINEAR);
        assertTrue("clock startup did not seed any M10 timeline frames",
                !sink.sampledFrames().isEmpty());
        assertTrue("clock startup did not bind initial digit frames",
                !sink.digitFrameOverrides().isEmpty());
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

        // A handful of surviving sprites is not a successful clock render.
        // The reference composition has the flip clock on the left and the
        // weather block on the right; require substantial pixels in both
        // halves so a clipped/mis-parented scene cannot pass on the digits alone.
        // The Canvas background is opaque, so alpha is not a content mask.
        // Compare each pixel with the same-row right-edge background sample;
        // this rejects the grey gradient while retaining real M10 texture/text.
        int leftVisible=0,rightVisible=0,lowerVisible=0;
        int minX=bitmap.getWidth(),maxX=-1;
        for(int y=0;y<bitmap.getHeight();y++) {
            int background=pixels[y*bitmap.getWidth()+bitmap.getWidth()-1];
            for(int x=0;x<bitmap.getWidth();x++) {
                int color=pixels[y*bitmap.getWidth()+x];
                int distance=Math.abs(((color>>16)&255)-((background>>16)&255))
                        +Math.abs(((color>>8)&255)-((background>>8)&255))
                        +Math.abs((color&255)-(background&255));
                if(distance<24) continue;
                if(x<bitmap.getWidth()/2) leftVisible++; else rightVisible++;
                if(y>=bitmap.getHeight()*2/3) lowerVisible++;
                minX=Math.min(minX,x);
                maxX=Math.max(maxX,x);
            }
        }
        System.out.println("HTC_COMPOSITION_PIXELS left="+leftVisible+" right="+rightVisible
                +" lower="+lowerVisible+" span="+(maxX-minX+1));
        assertTrue("HTC clock face is missing from the left half: left="+leftVisible
                        +", right="+rightVisible+", "+renderer,
                leftVisible>200);
        assertTrue("HTC weather panel is missing from the right half: left="+leftVisible
                        +", right="+rightVisible+", "+renderer,
                rightVisible>200);
        assertTrue("HTC date/condition lower band is missing: lower="+lowerVisible
                        +", "+renderer,
                lowerVisible>80);
        assertTrue("HTC composition is horizontally clipped: visible X span="
                        +(maxX-minX+1)+" of "+bitmap.getWidth(),
                maxX-minX+1>bitmap.getWidth()*0.60f);
    }
}
