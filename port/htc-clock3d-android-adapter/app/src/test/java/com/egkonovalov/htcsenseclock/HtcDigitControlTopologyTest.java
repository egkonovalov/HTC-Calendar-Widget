package com.egkonovalov.htcsenseclock;

import org.json.JSONObject;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class HtcDigitControlTopologyTest {
    private static HtcM10SceneAssetLoader.Control c(String offset,String name,String type) {
        return new HtcM10SceneAssetLoader.Control(offset,null,Collections.emptyList(),name,type,
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),Collections.emptyMap());
    }
    private static HtcM10SceneAssetLoader.Scene scene() {
        List<HtcM10SceneAssetLoader.Control> list=new ArrayList<>();
        list.add(c("0x10","timeline.flip_minu","FxTimelineControl"));
        String[] layers={"bottom_0","bottom_1","top_0","top_1"};
        for(int i=0;i<layers.length;i++) {
            long base=0x20+i*0x10;
            list.add(c("0x"+Long.toHexString(base),"timeline."+layers[i]+"_minu","FxTimelineControl"));
            list.add(c("0x"+Long.toHexString(base+1),"timeline.fir","FxTimelineControl"));
            list.add(c("0x"+Long.toHexString(base+2),"timeline.seco","FxTimelineControl"));
        }
        list.add(c("0x80","timeline.flip_ho","FxTimelineControl"));
        Map<String,HtcM10SceneAssetLoader.Control> names=new LinkedHashMap<>();
        for(HtcM10SceneAssetLoader.Control x:list) names.putIfAbsent(x.name,x);
        return new HtcM10SceneAssetLoader.Scene("clock_weather_half.m10",list,names);
    }
    @Test public void scopesFourFlattenedLayersToTheRequestedDigitRoot() {
        HtcDigitControlTopology topology=HtcDigitControlTopology.inspect(scene(),"timeline.flip_minu");
        assertEquals(4,topology.layers().size());
        assertEquals("bottom_0",topology.layers().get(0).name);
        assertEquals(Collections.singletonList("0x21"),
                topology.layers().get(0).timelineOffsets.get("timeline.first"));
        assertTrue(topology.hasCompleteLayerSet());
    }
    @Test public void refusesToInventHourLayersWhenOnlyMinuteLayersExist() {
        try {
            HtcDigitControlTopology.inspect(scene(),"timeline.flip_ho");
            fail("missing hour layers must be rejected");
        } catch(IllegalStateException expected) {
            assertTrue(expected.getMessage().contains("timeline.bottom_0_ho"));
        }
    }
}
