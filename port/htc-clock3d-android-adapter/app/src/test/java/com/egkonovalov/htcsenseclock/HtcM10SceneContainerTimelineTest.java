package com.egkonovalov.htcsenseclock;

import org.json.JSONObject;
import org.junit.Test;
import java.util.Collections;
import java.util.LinkedHashMap;
import static org.junit.Assert.*;

public class HtcM10SceneContainerTimelineTest {
    private HtcM10SceneAssetLoader.Control control(String nativeClass) {
        return new HtcM10SceneAssetLoader.Control(
                "0x1", null, Collections.emptyList(), "scenecontainer.test",
                nativeClass, null, null, false, new JSONObject(), new JSONObject(),
                Collections.emptyList(), new LinkedHashMap<>());
    }

    @Test public void sceneContainerIsTimelineCapable() {
        assertTrue(control("FxSceneContainer").isTimeline());
    }

    @Test public void cellSceneContainerIsTimelineCapable() {
        assertTrue(control("FxCellSceneContainer").isTimeline());
    }

    @Test public void ordinaryTextLabelIsNotTimeline() {
        assertFalse(control("FxTextLabel").isTimeline());
    }
}
