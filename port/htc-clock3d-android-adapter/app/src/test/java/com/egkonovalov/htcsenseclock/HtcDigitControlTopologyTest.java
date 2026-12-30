package com.egkonovalov.htcsenseclock;

import org.json.JSONObject;
import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

public class HtcDigitControlTopologyTest {
    private static HtcM10SceneAssetLoader.Control control(
            String offset, String parent, String name, String type) {
        return new HtcM10SceneAssetLoader.Control(offset, parent,
                Collections.emptyList(), name, type, null, null, false,
                new JSONObject(), new JSONObject(), Collections.emptyList(),
                Collections.emptyMap());
    }

    @Test public void indexesRepeatedTileNamesByDirectParentAndOffset() {
        List<HtcM10SceneAssetLoader.Control> controls = new ArrayList<>();
        controls.add(control("0x10", null, "bottom_0", "FxSceneContainer"));
        controls.add(control("0x20", "0x10", "timeline.first", "FxTimelineControl"));
        controls.add(control("0x30", "0x10", "timeline.second", "FxTimelineControl"));
        controls.add(control("0x40", null, "bottom_1", "FxSceneContainer"));
        controls.add(control("0x50", "0x40", "timeline.first", "FxTimelineControl"));
        HtcM10SceneAssetLoader.Scene scene = new HtcM10SceneAssetLoader.Scene(
                "clock_weather_half.m10", controls, Collections.emptyMap());

        HtcDigitControlTopology topology = HtcDigitControlTopology.inspect(scene);
        assertEquals(2, topology.layers().size());
        assertEquals(Arrays.asList("0x20"),
                topology.layers().get(0).timelineOffsets.get("timeline.first"));
        assertEquals(Arrays.asList("0x50"),
                topology.layers().get(1).timelineOffsets.get("timeline.first"));
        assertTrue(topology.hasUnambiguousTileTimelines());
        assertFalse(topology.hasCompleteLayerSet());
    }

    @Test public void ignoresNestedAndNonTimelineChildren() {
        List<HtcM10SceneAssetLoader.Control> controls = Arrays.asList(
                control("0x10", null, "top_0", "FxSceneContainer"),
                control("0x20", "0x10", "wrapper", "FxSceneContainer"),
                control("0x30", "0x20", "timeline.first", "FxTimelineControl"),
                control("0x40", "0x10", "timeline.first", "FxTextLabel"));
        HtcM10SceneAssetLoader.Scene scene = new HtcM10SceneAssetLoader.Scene(
                "clock_weather_half.m10", controls, Collections.emptyMap());
        HtcDigitControlTopology.Layer layer =
                HtcDigitControlTopology.inspect(scene).layers().get(0);
        assertFalse(layer.hasTimeline("timeline.first"));
    }

    @Test public void duplicateDirectTimelineIsReportedAsAmbiguous() {
        List<HtcM10SceneAssetLoader.Control> controls = Arrays.asList(
                control("0x10", null, "bottom_2", "FxSceneContainer"),
                control("0x20", "0x10", "timeline.center", "FxTimelineControl"),
                control("0x30", "0x10", "timeline.center", "FxTimelineControl"));
        HtcM10SceneAssetLoader.Scene scene = new HtcM10SceneAssetLoader.Scene(
                "clock_weather_half.m10", controls, Collections.emptyMap());
        HtcDigitControlTopology topology = HtcDigitControlTopology.inspect(scene);
        assertFalse(topology.hasUnambiguousTileTimelines());
    }
}
