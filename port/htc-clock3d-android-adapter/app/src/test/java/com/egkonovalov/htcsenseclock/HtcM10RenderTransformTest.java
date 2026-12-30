package com.egkonovalov.htcsenseclock;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import static org.junit.Assert.*;

public class HtcM10RenderTransformTest {
    private HtcM10SceneAssetLoader.Control makeControl(Map<String,HtcM10SceneAssetLoader.Property> props) {
        return new HtcM10SceneAssetLoader.Control("0x1", null, Collections.emptyList(),
                "textlabel.test", "FxTextLabel", null, null, false,
                new JSONObject(), new JSONObject(), Collections.emptyList(), props);
    }

    @Test public void resolvesStaticSceneXYScaleOpacityAndLayerWithoutGuessingDp() throws Exception {
        Map<String,HtcM10SceneAssetLoader.Property> props = new LinkedHashMap<>();
        props.put("Position", HtcM10SceneAssetLoader.Property.value(new JSONArray("[161,77]")));
        props.put("Scale", HtcM10SceneAssetLoader.Property.value(new JSONArray("[1,0.5]")));
        props.put("Opacity", HtcM10SceneAssetLoader.Property.value(0.75));
        props.put("Visible", HtcM10SceneAssetLoader.Property.value(Boolean.FALSE));
        props.put("Layer", HtcM10SceneAssetLoader.Property.value(4));
        HtcM10RenderTransform t = HtcM10RenderTransform.resolve(makeControl(props), null);
        assertEquals(161f,t.x,0f); assertEquals(77f,t.y,0f);
        assertEquals(1f,t.scaleX,0f); assertEquals(.5f,t.scaleY,0f);
        assertEquals(.75f,t.opacity,0f); assertFalse(t.visible); assertEquals(4,t.layer);
        assertTrue(t.hasPosition); assertTrue(t.hasScale);
    }

    @Test public void absentPropertiesUseNeutralDefaults() {
        HtcM10RenderTransform t = HtcM10RenderTransform.resolve(makeControl(Collections.emptyMap()), null);
        assertEquals(0f,t.x,0f); assertEquals(0f,t.y,0f);
        assertEquals(1f,t.scaleX,0f); assertEquals(1f,t.scaleY,0f);
        assertEquals(1f,t.opacity,0f); assertTrue(t.visible);
        assertFalse(t.hasPosition); assertFalse(t.hasOpacity);
    }

    @Test public void animatedPositionAndOpacityUseSampledFrame() {
        Map<String,HtcM10SceneAssetLoader.Property> props = new LinkedHashMap<>();
        props.put("Position", HtcM10SceneAssetLoader.Property.track(
                HtcM10DecodedTrack.vector3(new int[]{0,10},
                        new float[][]{{0,10,100},{20,30,200}}), null, null));
        props.put("Opacity", HtcM10SceneAssetLoader.Property.track(
                HtcM10DecodedTrack.scalar(new int[]{0,10},new float[]{0,1}), null, null));
        HtcM10SceneAssetLoader.Control c=makeControl(props);
        Map<String,FusionFxTimeMapFunction> easing=new LinkedHashMap<>();
        easing.put("Position",FusionFxTimeMapFunction.LINEAR);
        easing.put("Opacity",FusionFxTimeMapFunction.LINEAR);
        HtcM10ControlFrame frame=HtcM10ControlFrame.evaluate(c,5,easing);
        HtcM10RenderTransform t=HtcM10RenderTransform.resolve(c,frame);
        assertEquals(10f,t.x,0f); assertEquals(20f,t.y,0f);
        assertEquals(.5f,t.opacity,1e-6f);
    }

    @Test(expected=IllegalArgumentException.class)
    public void rejectsFrameFromDifferentControl() {
        Map<String,HtcM10SceneAssetLoader.Property> props=Collections.emptyMap();
        HtcM10SceneAssetLoader.Control a=makeControl(props);
        HtcM10SceneAssetLoader.Control b=new HtcM10SceneAssetLoader.Control("0x2",null,
                Collections.emptyList(),"other","FxTextLabel",null,null,false,
                new JSONObject(),new JSONObject(),Collections.emptyList(),props);
        HtcM10RenderTransform.resolve(a,HtcM10ControlFrame.evaluate(b,0,Collections.emptyMap()));
    }
}
