package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import static org.junit.Assert.*;

public class HtcM10ControlFrameTest {
    private HtcM10SceneAssetLoader.Control control() {
        Map<String, HtcM10SceneAssetLoader.Property> properties = new LinkedHashMap<>();
        properties.put("Opacity", HtcM10SceneAssetLoader.Property.track(
                HtcM10DecodedTrack.scalar(new int[]{0, 10}, new float[]{0f, 1f}), null, null));
        properties.put("Position", HtcM10SceneAssetLoader.Property.track(
                HtcM10DecodedTrack.vector3(new int[]{0, 10},
                        new float[][]{{1f, 2f, 3f}, {11f, 12f, 13f}}), null, null));
        properties.put("Rotation", HtcM10SceneAssetLoader.Property.track(
                HtcM10DecodedTrack.quaternion(new int[]{0, 10},
                        new float[][]{{0f, 0f, 0f, 1f}, {0f, 1f, 0f, 0f}}), null, null));
        properties.put("StaticFlag", HtcM10SceneAssetLoader.Property.value(Boolean.TRUE));
        return new HtcM10SceneAssetLoader.Control("0x10", null, Collections.emptyList(),
                "timeline.test", "FxTimelineControl", null, null, false,
                new org.json.JSONObject(), new org.json.JSONObject(),
                Collections.emptyList(), properties);
    }

    @Test public void evaluatesScalarVectorQuaternionAndPreservesStaticValues() {
        Map<String, FusionFxTimeMapFunction> easing = new LinkedHashMap<>();
        easing.put("Opacity", FusionFxTimeMapFunction.LINEAR);
        easing.put("Position", FusionFxTimeMapFunction.LINEAR);
        easing.put("Rotation", FusionFxTimeMapFunction.LINEAR);
        HtcM10ControlFrame state = HtcM10ControlFrame.evaluate(control(), 5f, easing);
        assertEquals(.5f, state.floats("Opacity")[0], 1e-6f);
        assertArrayEquals(new float[]{6f, 7f, 8f}, state.floats("Position"), 1e-6f);
        assertEquals((float)Math.sqrt(.5), state.floats("Rotation")[1], 1e-6f);
        assertEquals(Boolean.TRUE, state.value("StaticFlag"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void animatedPropertyRequiresExplicitEasing() {
        HtcM10ControlFrame.evaluate(control(), 5f, Collections.emptyMap());
    }

    @Test public void sampledArraysAreDefensivelyCopied() {
        Map<String, FusionFxTimeMapFunction> easing = new LinkedHashMap<>();
        easing.put("Opacity", FusionFxTimeMapFunction.LINEAR);
        easing.put("Position", FusionFxTimeMapFunction.LINEAR);
        easing.put("Rotation", FusionFxTimeMapFunction.LINEAR);
        HtcM10ControlFrame state = HtcM10ControlFrame.evaluate(control(), 5f, easing);
        float[] value = state.floats("Position");
        value[0] = 999f;
        assertEquals(6f, state.floats("Position")[0], 1e-6f);
    }
}
