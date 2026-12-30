package com.egkonovalov.htcsenseclock;

import org.json.JSONObject;
import org.junit.Test;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import static org.junit.Assert.*;

public class HtcM10CanvasRendererTest {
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

    @Test public void mergesOnlyWhenIncomingFrameMapExists() {
        Map<String,HtcM10ControlFrame> renderFrames = new LinkedHashMap<>();
        HtcM10CanvasRenderer.mergeFrameOverrides(renderFrames, null);
        assertTrue(renderFrames.isEmpty());
    }
}
