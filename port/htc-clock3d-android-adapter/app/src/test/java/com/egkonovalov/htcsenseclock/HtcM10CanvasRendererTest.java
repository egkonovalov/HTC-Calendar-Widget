package com.egkonovalov.htcsenseclock;

import org.json.JSONObject;
import org.junit.Test;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import static org.junit.Assert.*;

public class HtcM10CanvasRendererTest {


    @Test public void unknownNativeFontCorrectionIsDisabledInsteadOfBorrowingShadowDistance()
            throws Exception {
        android.graphics.Paint.FontMetrics metrics=new android.graphics.Paint.FontMetrics();
        metrics.ascent=-10f;
        metrics.descent=3f;
        float baseline=HtcM10CanvasRenderer.nativeVerticalPositionAdjustment(
                metrics,1,0,20f,0f,0,false,13f);
        assertEquals(0f,baseline,0f);
    }

    @Test public void authoredRootViewportUsesClockSceneDimensionsNotRosieContainerPadding()
            throws org.json.JSONException {
        Map<String,HtcM10SceneAssetLoader.Property> properties=new LinkedHashMap<>();
        properties.put("Dimensions",HtcM10SceneAssetLoader.Property.value(
                new org.json.JSONArray("[530,344]")));
        properties.put("Position",HtcM10SceneAssetLoader.Property.value(
                new org.json.JSONArray("[265,172,0]")));
        properties.put("Scale",HtcM10SceneAssetLoader.Property.value(
                new org.json.JSONArray("[1,1,1]")));
        HtcM10SceneAssetLoader.Control root=new HtcM10SceneAssetLoader.Control(
                "0x10",null,Collections.emptyList(),"timeline.tiltanim","FxTimelineControl",
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),properties);
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene(
                "clock_weather.m10",Collections.singletonList(root),
                Collections.singletonMap(root.name,root));
        float[] bounds=HtcM10CanvasRenderer.rootSceneViewportBounds(scene,Collections.emptyMap());
        assertNotNull(bounds);
        assertArrayEquals(new float[]{0f,0f,530f,344f},bounds,1e-4f);
    }

    @Test public void preservesAnimatedParentControlFramesForTextureHierarchy() {
        HtcM10SceneAssetLoader.Control parent = new HtcM10SceneAssetLoader.Control(
                "0x474c", "0x421c", Collections.emptyList(), "til", "unmapped",
                null, null, false, new JSONObject(), new JSONObject(),
                Collections.emptyList(), Collections.emptyMap());
        HtcM10ControlFrame sampledParent = HtcM10ControlFrame.evaluate(
                parent, 5f, Collections.emptyMap());
        Map<String,HtcM10ControlFrame> incoming = new LinkedHashMap<>();
        incoming.put(parent.offset, sampledParent);
        Map<String,HtcM10ControlFrame> renderFrames = new LinkedHashMap<>();

        HtcM10CanvasRenderer.mergeFrameOverrides(renderFrames, incoming);

        assertSame(sampledParent, renderFrames.get("0x474c"));
        assertEquals(5f, renderFrames.get("0x474c").frame, 0f);
    }

    @Test public void mergedParentQuaternionMovesTexturedChildVertex() {
        float half=(float)Math.sqrt(.5);
        Map<String,HtcM10SceneAssetLoader.Property> flipProperties=new LinkedHashMap<>();
        flipProperties.put("Rotation",HtcM10SceneAssetLoader.Property.track(
                HtcM10DecodedTrack.quaternion(new int[]{0},new float[][]{{half,0,0,half}}),
                null,null));
        HtcM10SceneAssetLoader.Control root=new HtcM10SceneAssetLoader.Control(
                "0x10",null,Collections.singletonList("0x20"),"root","unmapped",
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),Collections.emptyMap());
        HtcM10SceneAssetLoader.Control flip=new HtcM10SceneAssetLoader.Control(
                "0x20","0x10",Collections.singletonList("0x30"),"til","unmapped",
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),flipProperties);
        HtcM10SceneAssetLoader.Control layer=new HtcM10SceneAssetLoader.Control(
                "0x30","0x20",Collections.singletonList("0x40"),"timeline.first","FxTimelineControl",
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),Collections.emptyMap());
        HtcM10SceneAssetLoader.Control sprite=new HtcM10SceneAssetLoader.Control(
                "0x40","0x30",Collections.emptyList(),"9_top","unmapped",
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),Collections.emptyMap());
        java.util.List<HtcM10SceneAssetLoader.Control> controls=java.util.Arrays.asList(root,flip,layer,sprite);
        Map<String,HtcM10SceneAssetLoader.Control> byName=new LinkedHashMap<>();
        Map<String,HtcM10SceneAssetLoader.Control> byOffset=new LinkedHashMap<>();
        for(HtcM10SceneAssetLoader.Control control:controls) {
            byName.put(control.name,control);
            byOffset.put(control.offset,control);
        }
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene(
                "clock_weather_half.m10",controls,byName,byOffset);
        HtcM10ControlFrame sampled=HtcM10ControlFrame.evaluate(
                flip,0f,Collections.singletonMap("Rotation",FusionFxTimeMapFunction.LINEAR));
        Map<String,HtcM10ControlFrame> incoming=new LinkedHashMap<>();
        incoming.put(flip.offset,sampled);
        Map<String,HtcM10ControlFrame> renderFrames=new LinkedHashMap<>();
        HtcM10CanvasRenderer.mergeFrameOverrides(renderFrames,incoming);

        HtcM10HierarchyTransform.World world=HtcM10HierarchyTransform.resolve(scene,sprite,renderFrames);
        HtcM10HierarchyTransform.Point point=world.map(0f,1f,0f);
        assertEquals(0f,point.y,1e-5f);
        assertEquals(1f,point.z,1e-5f);
    }

    @Test public void mergesOnlyWhenIncomingFrameMapExists() {
        Map<String,HtcM10ControlFrame> renderFrames = new LinkedHashMap<>();
        HtcM10CanvasRenderer.mergeFrameOverrides(renderFrames, null);
        assertTrue(renderFrames.isEmpty());
    }

    @Test public void digitTextureRoutesToItsMinuteLayerTimelineFrame() {
        java.util.List<HtcM10SceneAssetLoader.Control> controls=new java.util.ArrayList<>();
        Map<String,HtcM10SceneAssetLoader.Control> byName=new LinkedHashMap<>();
        Map<String,HtcM10SceneAssetLoader.Control> byOffset=new LinkedHashMap<>();
        addControl(controls,byName,byOffset,"0x10","timeline.flip_minu","FxTimelineControl");
        addControl(controls,byName,byOffset,"0x20","timeline.bottom_0_minu","FxTimelineControl");
        addControl(controls,byName,byOffset,"0x30","timeline.first","FxTimelineControl");
        addControl(controls,byName,byOffset,"0x35","9_top","FxTextureControl");
        addControl(controls,byName,byOffset,"0x40","timeline.bottom_1_minu","FxTimelineControl");
        addControl(controls,byName,byOffset,"0x50","timeline.first","FxTimelineControl");
        addControl(controls,byName,byOffset,"0x80","timeline.flip_ho","FxTimelineControl");
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene(
                "clock_weather_half.m10",controls,byName,byOffset);
        Map<String,Float> frames=new LinkedHashMap<>();
        frames.put("0x30",7f);
        frames.put("0x50",2f);
        assertEquals("0x30",HtcM10CanvasRenderer.digitTimelineForControl(
                scene,byOffset.get("0x35"),frames));
    }

    private static void addControl(java.util.List<HtcM10SceneAssetLoader.Control> controls,
            Map<String,HtcM10SceneAssetLoader.Control> byName,
            Map<String,HtcM10SceneAssetLoader.Control> byOffset,
            String offset,String name,String nativeClass) {
        HtcM10SceneAssetLoader.Control control=new HtcM10SceneAssetLoader.Control(
                offset,null,Collections.emptyList(),name,nativeClass,null,null,false,
                new JSONObject(),new JSONObject(),Collections.emptyList(),Collections.emptyMap());
        controls.add(control);
        byName.put(name,control);
        byOffset.put(offset,control);
    }
    @Test public void digitTexturePrefersExplicitParentOverFlattenedSourceOrder() {
        java.util.List<HtcM10SceneAssetLoader.Control> controls=new java.util.ArrayList<>();
        Map<String,HtcM10SceneAssetLoader.Control> byName=new LinkedHashMap<>();
        Map<String,HtcM10SceneAssetLoader.Control> byOffset=new LinkedHashMap<>();
        addControl(controls,byName,byOffset,"0x10","timeline.flip_minu","FxTimelineControl");
        addControl(controls,byName,byOffset,"0x20","timeline.bottom_0_minu","FxTimelineControl");
        addControl(controls,byName,byOffset,"0x30","timeline.first","FxTimelineControl");
        addControl(controls,byName,byOffset,"0x40","timeline.second","FxTimelineControl");
        HtcM10SceneAssetLoader.Control sprite=new HtcM10SceneAssetLoader.Control(
                "0x50","0x30",Collections.emptyList(),"9_top","FxTextureControl",
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),Collections.emptyMap());
        controls.add(sprite); byName.put(sprite.name,sprite); byOffset.put(sprite.offset,sprite);
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene(
                "clock_weather_half.m10",controls,byName,byOffset);
        Map<String,Float> frames=new LinkedHashMap<>();
        frames.put("0x30",7f);
        frames.put("0x40",2f);
        assertEquals("0x30",HtcM10CanvasRenderer.digitTimelineForControl(scene,sprite,frames));
    }

    @Test public void routesEveryOriginalMinuteDigitFaceToItsOwnTimeline() {
        java.util.List<HtcM10SceneAssetLoader.Control> controls=new java.util.ArrayList<>();
        Map<String,HtcM10SceneAssetLoader.Control> byName=new LinkedHashMap<>();
        Map<String,HtcM10SceneAssetLoader.Control> byOffset=new LinkedHashMap<>();
        addControl(controls,byName,byOffset,"0x3778","timeline.flip_minu","FxTimelineControl");
        String[][] faces={
                {"0x421c","timeline.top_0_minu","0x4cf8","0x5298","0x8bd8","0x917c"},
                {"0xd068","timeline.top_1_minu","0xdb58","0xe0f8","0x11a38","0x11fdc"},
                {"0x15e88","timeline.bottom_0_minu","0x169a8","0x16f48","0x1a888","0x1ae2c"},
                {"0x1f430","timeline.bottom_1_minu","0x1ff24","0x204c4","0x23e04","0x243a8"}
        };
        Map<String,Float> frames=new LinkedHashMap<>();
        for(int i=0;i<faces.length;i++) {
            String[] f=faces[i];
            addControl(controls,byName,byOffset,f[0],f[1],"FxTimelineControl");
            addControl(controls,byName,byOffset,f[2],"timeline.first","FxTimelineControl");
            addControl(controls,byName,byOffset,f[3],"9_top","FxTextureControl");
            addControl(controls,byName,byOffset,f[4],"timeline.second","FxTimelineControl");
            addControl(controls,byName,byOffset,f[5],"9_top","FxTextureControl");
            frames.put(f[2],(float)(i+1));
            frames.put(f[4],(float)(i+5));
        }
        addControl(controls,byName,byOffset,"0x28a6c","timeline.flip_ho","FxTimelineControl");
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene(
                "clock_weather_half.m10",controls,byName,byOffset);
        for(int i=0;i<faces.length;i++) {
            String[] f=faces[i];
            assertEquals("first face in "+f[1],f[2],
                    HtcM10CanvasRenderer.digitTimelineForControl(scene,byOffset.get(f[3]),frames));
            assertEquals("second face in "+f[1],f[4],
                    HtcM10CanvasRenderer.digitTimelineForControl(scene,byOffset.get(f[5]),frames));
        }
    }

}
