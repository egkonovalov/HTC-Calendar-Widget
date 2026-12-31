package com.egkonovalov.htcsenseclock;

import org.json.JSONObject;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

/** Fixture offsets are taken from the decoded original clock_weather_half.m10. */
public class HtcDigitControlTopologyTest {
    private static HtcM10SceneAssetLoader.Control c(String offset,String name,String type) {
        return new HtcM10SceneAssetLoader.Control(offset,null,Collections.emptyList(),name,type,
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),Collections.emptyMap());
    }
    private static HtcM10SceneAssetLoader.Control childTimeline(String offset,String parent,String name) {
        return new HtcM10SceneAssetLoader.Control(offset,parent,Collections.emptyList(),name,
                "FxTimelineControl",null,null,false,new JSONObject(),new JSONObject(),
                Collections.emptyList(),Collections.emptyMap());
    }
    private static HtcM10SceneAssetLoader.Scene actualScene() {
        List<HtcM10SceneAssetLoader.Control> list=new ArrayList<>();
        list.add(c("0x3778","timeline.flip_minu","FxTimelineControl"));
        list.add(childTimeline("0x3cb8","0x3778","timeline.tile_flip_anim_minu"));
        add(list,"timeline.top_0_minu","0x421c","0x4cf8","0x8bd8");
        add(list,"timeline.top_1_minu","0xd068","0xdb58","0x11a38");
        add(list,"timeline.bottom_0_minu","0x15e88","0x169a8","0x1a888");
        add(list,"timeline.bottom_1_minu","0x1f430","0x1ff24","0x23e04");
        list.add(c("0x28a6c","timeline.flip_ho","FxTimelineControl"));
        list.add(childTimeline("0x28fa4","0x28a6c","timeline.tile_flip_anim_ho"));
        add(list,"timeline.top_0_ho","0x29504","0x2a0d0","0x2dff4");
        add(list,"timeline.top_1_ho","0x324cc","0x330ac","0x36fd0");
        add(list,"timeline.bottom_0_ho","0x3b468","0x3c044","0x3ff64");
        add(list,"timeline.bottom_1_ho","0x45bcc","0x467b0","0x4a6d0");
        list.add(c("0x43e90","timeline.am_","FxTimelineControl"));
        list.add(c("0x4e5fc","timeline.am_","FxTimelineControl"));
        list.add(c("0x503f8","Clock_weather_type","FxSceneContainer"));
        Map<String,HtcM10SceneAssetLoader.Control> names=new LinkedHashMap<>();
        for(HtcM10SceneAssetLoader.Control x:list) names.putIfAbsent(x.name,x);
        return new HtcM10SceneAssetLoader.Scene("clock_weather_half.m10",list,names);
    }
    private static void add(List<HtcM10SceneAssetLoader.Control> list,String layer,
            String layerOffset,String firstOffset,String secondOffset) {
        list.add(c(layerOffset,layer,"FxTimelineControl"));
        list.add(c(firstOffset,"timeline.fir","FxTimelineControl"));
        list.add(c(secondOffset,"timeline.seco","FxTimelineControl"));
    }
    @Test public void mapsMinuteSlotsToTheActualM10SourceOffsets() {
        HtcDigitControlTopology t=HtcDigitControlTopology.inspect(actualScene(),"timeline.flip_minu");
        assertTrue(t.hasCompleteLayerSet());
        Map<String,HtcDigitControlTopology.Layer> byName=new LinkedHashMap<>();
        for(HtcDigitControlTopology.Layer layer:t.layers()) byName.put(layer.name,layer);
        assertEquals("0x15e88",byName.get("bottom_0").offset);
        assertEquals(Collections.singletonList("0x169a8"),
                byName.get("bottom_0").timelineOffsets.get("timeline.first"));
        assertEquals(Collections.singletonList("0x1a888"),
                byName.get("bottom_0").timelineOffsets.get("timeline.second"));
        assertEquals("0x421c",byName.get("top_0").offset);
        assertEquals("0x3cb8",t.playbackTimelineOffset());
    }
    @Test public void mapsHourSlotsAndKeepsAmPmAsAnOptionalDescendant() {
        HtcDigitControlTopology t=HtcDigitControlTopology.inspect(actualScene(),"timeline.flip_ho");
        assertTrue(t.hasCompleteLayerSet());
        Map<String,HtcDigitControlTopology.Layer> byName=new LinkedHashMap<>();
        for(HtcDigitControlTopology.Layer layer:t.layers()) byName.put(layer.name,layer);
        assertEquals("0x3b468",byName.get("bottom_0").offset);
        assertEquals(Collections.singletonList("0x3c044"),
                byName.get("bottom_0").timelineOffsets.get("timeline.first"));
        assertEquals(Collections.singletonList("0x3ff64"),
                byName.get("bottom_0").timelineOffsets.get("timeline.second"));
        assertEquals(Collections.singletonList("0x43e90"),
                byName.get("bottom_0").timelineOffsets.get("timeline.am_pm"));
        assertEquals("0x28fa4",t.playbackTimelineOffset());
    }
}
