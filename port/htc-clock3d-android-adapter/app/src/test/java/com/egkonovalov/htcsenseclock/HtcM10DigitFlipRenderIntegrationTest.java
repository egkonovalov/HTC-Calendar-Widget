package com.egkonovalov.htcsenseclock;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.content.res.AssetManager;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.junit.Assume;
import java.io.IOException;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35)
public class HtcM10DigitFlipRenderIntegrationTest {
    @Test public void originalM10MinuteFlipChangesSpritePoseAndRenderedPixels() throws Exception {
        Application app=RuntimeEnvironment.getApplication();
        AssetManager assets=app.getAssets();
        // The source-only workflow intentionally runs without extracted binary assets.
        try { assets.open("htc_m10/clock_weather_half.m10.json").close(); }
        catch(IOException notStaged) { Assume.assumeTrue("M10 runtime assets are staged in full build workflow",false); }

        HtcM10SceneAssetLoader.Scene scene=HtcM10SceneAssetLoader.load(
                assets,"clock_weather_half.m10");
        assertTrue("original minute layer topology must be complete",
                HtcDigitControlTopology.inspect(scene,ClockWeatherControlNames.MINUTE_FLIP_TIMELINE)
                        .hasCompleteLayerSet());
        bindWithContext(scene,
                new HtcDigitFlipSequence.Step(34,34,0,1.0f,60).slotState(),
                ClockWeatherControlNames.MINUTE_FLIP_TIMELINE);
        assertTrue("original hour layer topology must be complete",
                HtcDigitControlTopology.inspect(scene,ClockWeatherControlNames.HOUR_FLIP_TIMELINE)
                        .hasCompleteLayerSet());
        bindWithContext(scene,
                new HtcDigitFlipSequence.Step(12,12,0,1.0f,24).slotState(),
                ClockWeatherControlNames.HOUR_FLIP_TIMELINE);
        HtcM10TextureAssetLoader diagnosticTextures=HtcM10TextureAssetLoader.open(assets);
        logSpriteVisibility(scene,diagnosticTextures,530,344,true);
        assertNotNull("original clock scene must produce a fitted viewport",
                HtcM10CanvasRenderer.fittedStyleForScene(scene,530,344,1f,true));
        ClockWeatherControlNames names=ClockWeatherControlNames.forOrientation(true);
        Map<String,String> labels=new LinkedHashMap<>();
        labels.put(names.date,"ср, 31 дек");
        labels.put(names.cityName,"Киев");
        labels.put(names.condition,"Переменная облачность");
        labels.put(names.currentTemperature,"-3°");
        labels.put(names.infoLabel,"В 0° Н -6°");
        labels.put(names.highIndicator,"В");
        HtcM10TextureAssetLoader textures=HtcM10TextureAssetLoader.open(assets);
        HtcM10SceneAssetLoader.Control digitSprite=scene.controlAtOffset("0x74f4");
        assertNotNull("original digit sprite must exist",digitSprite);
        assertEquals("common_digit_3.png",textures.resolveKey(digitSprite.name));
        Bitmap digitTexture=textures.bitmapFor(digitSprite.name);
        assertNotNull("original digit PNG must decode",digitTexture);
        assertTrue("original digit PNG must contain visible pixels",
                nonTransparentPixels(digitTexture)>0);
        HtcM10ClockDigitRenderSink sink=new HtcM10ClockDigitRenderSink(
                assets,scene,530,344,1f,true,labels,12,34);
        assertEquals(3f,sink.digitFrameOverrides().get("0x4cf8"),0f);
        assertEquals(1f,sink.digitFrameOverrides().get("0x2a0d0"),0f);
        assertEquals("0x4cf8",HtcM10CanvasRenderer.digitTimelineForControl(
                scene,digitSprite,sink.digitFrameOverrides()));
        HtcM10HierarchyTransform.World initialWorld=HtcM10HierarchyTransform.resolve(
                scene,digitSprite,sink.sampledFrames());
        assertTrue("original digit sprite must be visible",initialWorld.visible);
        HtcM10CanvasRenderer.Style fit=HtcM10CanvasRenderer.fittedStyleForScene(
                scene,530,344,1f,true);
        HtcM10CameraMatrices camera=new HtcM10CameraMatrices(
                HtcM10DeviceCameraSetup.create(530,344));
        HtcM10HierarchyTransform.Point center=initialWorld.map(51f,34f,0f);
        float[] clip=camera.clipCoordinates(
                center.x*fit.pixelsPerM10Unit+fit.originX,
                center.y*fit.pixelsPerM10Unit+fit.originY,
                center.z*fit.pixelsPerM10Unit);
        assertTrue("digit center must be in front of camera: "+java.util.Arrays.toString(clip),
                clip[3]>0f);

        Bitmap initial=renderWithContext(sink,"initial clock frame");
        writeDiagnosticBitmap("hour-initial.png",initial);
        writeDiagnosticBitmap("minute-initial.png",initial);
        assertTrue("original clock M10 must draw visible textured content",
                nonTransparentPixels(initial)>100);

        // This is the original 3_top texture in the minute first-digit stack.
        HtcM10SceneAssetLoader.Control sprite=scene.controlAtOffset("0x74f4");
        assertNotNull("expected original minute digit sprite",sprite);
        HtcM10HierarchyTransform.World before=HtcM10HierarchyTransform.resolve(
                scene,sprite,sink.sampledFrames());

        FakeScheduler scheduler=new FakeScheduler();
        HtcClockDigitPlaybackController controller=new HtcClockDigitPlaybackController(
                scene,scheduler,sink,12,34,33L,true);
        controller.onTimeChanged(12,36); // two-step minute flip: 34 -> 35 -> 36
        scheduler.advanceTo(165L);

        Map<String,HtcM10ControlFrame> sampled=sink.sampledFrames();
        HtcM10HierarchyTransform.World during=HtcM10HierarchyTransform.resolve(
                scene,sprite,sampled);
        float rotationDelta=Math.abs(before.rotation[0]-during.rotation[0])
                +Math.abs(before.rotation[1]-during.rotation[1])
                +Math.abs(before.rotation[2]-during.rotation[2])
                +Math.abs(before.rotation[3]-during.rotation[3]);
        assertTrue("sampled original M10 flip track must rotate the actual digit sprite",
                rotationDelta>0.01f);

        Bitmap midFlip=sink.render();
        assertTrue("mid-flip render must differ from the settled digit scene",
                differentPixels(initial,midFlip)>20);
        controller.stop();
    }

    @Test public void originalM10HourFlipChangesSpritePoseAndRenderedPixels() throws Exception {
        Application app=RuntimeEnvironment.getApplication();
        AssetManager assets=app.getAssets();
        try { assets.open("htc_m10/clock_weather_half.m10.json").close(); }
        catch(IOException notStaged) { Assume.assumeTrue("M10 runtime assets are staged in full build workflow",false); }
        HtcM10SceneAssetLoader.Scene scene=HtcM10SceneAssetLoader.load(
                assets,"clock_weather_half.m10");
        ClockWeatherControlNames names=ClockWeatherControlNames.forOrientation(true);
        Map<String,String> labels=new LinkedHashMap<>();
        labels.put(names.date,"ср, 31 дек");
        labels.put(names.cityName,"Киев");
        labels.put(names.condition,"Переменная облачность");
        labels.put(names.currentTemperature,"-3°");
        labels.put(names.infoLabel,"В 0° Н -6°");
        labels.put(names.highIndicator,"В");
        HtcM10ClockDigitRenderSink sink=new HtcM10ClockDigitRenderSink(
                assets,scene,530,344,1f,true,labels,12,34);
        Bitmap initial=sink.render();
        HtcM10SceneAssetLoader.Control sprite=scene.controlAtOffset("0x2d488");
        assertNotNull("expected original hour digit sprite",sprite);
        assertEquals("0x2a0d0",HtcM10CanvasRenderer.digitTimelineForControl(
                scene,sprite,sink.digitFrameOverrides()));
        HtcM10HierarchyTransform.World before=HtcM10HierarchyTransform.resolve(
                scene,sprite,sink.sampledFrames());

        FakeScheduler scheduler=new FakeScheduler();
        HtcClockDigitPlaybackController controller=new HtcClockDigitPlaybackController(
                scene,scheduler,sink,12,34,33L,true);
        controller.onTimeChanged(13,34);
        scheduler.advanceTo(165L);

        HtcM10HierarchyTransform.World during=HtcM10HierarchyTransform.resolve(
                scene,sprite,sink.sampledFrames());
        float rotationDelta=Math.abs(before.rotation[0]-during.rotation[0])
                +Math.abs(before.rotation[1]-during.rotation[1])
                +Math.abs(before.rotation[2]-during.rotation[2])
                +Math.abs(before.rotation[3]-during.rotation[3]);
        assertTrue("sampled original hour flip track must rotate its digit sprite",
                rotationDelta>0.01f);
        Bitmap hourMid=renderWithContext(sink,"hour mid-flip frame");
        writeDiagnosticBitmap("hour-mid-flip.png",hourMid);
        assertTrue("hour mid-flip must alter the rendered M10 image",
                differentPixels(initial,hourMid)>20);
        controller.stop();
    }

    private static void logSpriteVisibility(HtcM10SceneAssetLoader.Scene scene,
                                            HtcM10TextureAssetLoader textures,
                                            int width,int height,boolean landscape) throws Exception {
        HtcM10CanvasRenderer.Style style=HtcM10CanvasRenderer.fittedStyleForScene(
                scene,width,height,1f,landscape);
        HtcM10CameraMatrices camera=new HtcM10CameraMatrices(
                HtcM10DeviceCameraSetup.create(width,height));
        int keyed=0,visible=0,bounded=0,inside=0;
        String sample="";
        Map<String,HtcM10ControlFrame> frames=new LinkedHashMap<>();
        for(HtcM10SceneAssetLoader.Control control:scene.controls) {
            if(textures.resolveKey(control.name)==null) continue;
            keyed++;
            HtcM10HierarchyTransform.World world=HtcM10HierarchyTransform.resolve(scene,control,frames);
            if(!world.visible||world.opacity<=0f) continue;
            visible++;
            HtcM10TextureRenderer.SpriteBounds bounds=HtcM10TextureRenderer.bounds(scene,control,frames);
            if(bounds==null) continue;
            bounded++;
            HtcM10HierarchyTransform.Point center=world.map(0f,0f,0f);
            HtcM10CameraMatrices.ProjectedPoint projected=camera.project(
                    center.x*style.pixelsPerM10Unit+style.originX,
                    center.y*style.pixelsPerM10Unit+style.originY,
                    center.z*style.pixelsPerM10Unit);
            if(projected.insideClipVolume) inside++;
            if(sample.isEmpty()) sample=control.name+" bounds="+bounds.left+","+bounds.top+","+bounds.right+","+bounds.bottom
                    +" world="+center.x+","+center.y+","+center.z+" clip="+projected.x+","+projected.y+","+projected.depth;
        }
        System.out.println("HTC_M10_RENDER_DIAGNOSTICS textures="+textures.assetPaths().size()
                +" keyed="+keyed+" visible="+visible+" bounded="+bounded+" centerInside="+inside
                +" style="+(style==null?"null":style.pixelsPerM10Unit+","+style.originX+","+style.originY)
                +" camera="+java.util.Arrays.toString(camera.cameraPosition())+" sample="+sample);
    }

    private static void writeDiagnosticBitmap(String name,Bitmap bitmap) {
        try {
            File directory=new File("build/reports/clock-render-diagnostics");
            if(!directory.exists()&&!directory.mkdirs()) throw new IOException("cannot create "+directory);
            File file=new File(directory,name);
            try(FileOutputStream output=new FileOutputStream(file)) {
                if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,output))
                    throw new IOException("PNG compression failed for "+name);
            }
        } catch(IOException failure) {
            throw new AssertionError("cannot save render diagnostic "+name,failure);
        }
    }

    private static Bitmap renderWithContext(HtcM10ClockDigitRenderSink sink,String phase) {
        try {
            return sink.render();
        } catch (RuntimeException failure) {
            throw new AssertionError("M10 render failed during " + phase + ": "
                    + failure.getClass().getName() + ": " + failure.getMessage(),failure);
        }
    }

    private static void bindWithContext(HtcM10SceneAssetLoader.Scene scene,
                                         HtcDigitSlotState state,String root) {
        try {
            HtcDigitControlBinding.bind(scene,state,root);
        } catch (RuntimeException failure) {
            throw new AssertionError("DigitControl bind failed for " + root + ": "
                    + failure.getClass().getName() + ": " + failure.getMessage(),failure);
        }
    }

    private static int nonTransparentPixels(Bitmap bitmap) {
        int count=0;
        for(int y=0;y<bitmap.getHeight();y++) for(int x=0;x<bitmap.getWidth();x++)
            if(Color.alpha(bitmap.getPixel(x,y))>0) count++;
        return count;
    }

    private static int differentPixels(Bitmap a,Bitmap b) {
        assertEquals(a.getWidth(),b.getWidth()); assertEquals(a.getHeight(),b.getHeight());
        int count=0;
        for(int y=0;y<a.getHeight();y++) for(int x=0;x<a.getWidth();x++)
            if(a.getPixel(x,y)!=b.getPixel(x,y)) count++;
        return count;
    }

    private static final class FakeScheduler implements HtcM10TimelineExecutor.Scheduler {
        private static final class Item {
            final long at; final Runnable task;
            Item(long at,Runnable task){this.at=at;this.task=task;}
        }
        private final List<Item> queue=new ArrayList<>();
        private long now;
        @Override public long nowMillis(){return now;}
        @Override public void postDelayed(Runnable task,long delayMillis) {
            queue.add(new Item(now+Math.max(0L,delayMillis),task));
        }
        @Override public void remove(Runnable task) {
            queue.removeIf(item->item.task==task);
        }
        void advanceTo(long target) {
            int guard=0;
            while(true) {
                int best=-1;
                for(int i=0;i<queue.size();i++)
                    if(best<0||queue.get(i).at<queue.get(best).at)best=i;
                if(best<0||queue.get(best).at>target)break;
                if(++guard>2000)throw new AssertionError("animation scheduler did not settle");
                Item next=queue.remove(best);
                now=next.at;
                next.task.run();
            }
            now=target;
        }
    }
}
