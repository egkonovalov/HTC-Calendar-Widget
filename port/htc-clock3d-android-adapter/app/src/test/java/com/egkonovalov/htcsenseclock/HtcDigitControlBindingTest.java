package com.egkonovalov.htcsenseclock;

import org.json.JSONObject;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class HtcDigitControlBindingTest {
    private static HtcM10SceneAssetLoader.Control c(String offset,String name,String type) {
        return new HtcM10SceneAssetLoader.Control(offset,null,Collections.emptyList(),name,type,
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),Collections.emptyMap());
    }
    private static HtcM10SceneAssetLoader.Scene scene(boolean omitFirst) {
        List<HtcM10SceneAssetLoader.Control> list=new ArrayList<>();
        list.add(c("0x10","timeline.flip_minu","FxTimelineControl"));
        list.add(new HtcM10SceneAssetLoader.Control("0x15","0x10",Collections.emptyList(),
                ClockWeatherControlNames.MINUTE_FLIP_ANIMATION,"FxTimelineControl",null,null,false,
                new JSONObject(),new JSONObject(),Collections.emptyList(),Collections.emptyMap()));
        addGroup(list,"_minu",0x20L,omitFirst);
        list.add(c("0x80","timeline.flip_ho","FxTimelineControl"));
        list.add(new HtcM10SceneAssetLoader.Control("0x85","0x80",Collections.emptyList(),
                ClockWeatherControlNames.HOUR_FLIP_ANIMATION,"FxTimelineControl",null,null,false,
                new JSONObject(),new JSONObject(),Collections.emptyList(),Collections.emptyMap()));
        addGroup(list,"_ho",0x90L,false);
        list.add(c("0x100","Clock_weather_type","FxSceneContainer"));
        Map<String,HtcM10SceneAssetLoader.Control> names=new LinkedHashMap<>();
        for(HtcM10SceneAssetLoader.Control x:list) names.putIfAbsent(x.name,x);
        return new HtcM10SceneAssetLoader.Scene("clock_weather_half.m10",list,names);
    }
    private static void addGroup(List<HtcM10SceneAssetLoader.Control> list,String suffix,long start,boolean omitFirst) {
        String[] names={"bottom_0","bottom_1","top_0","top_1"};
        for(int i=0;i<4;i++) {
            long base=start+i*0x10;
            list.add(c("0x"+Long.toHexString(base),"timeline."+names[i]+suffix,"FxTimelineControl"));
            if(!(omitFirst&&i==0)) list.add(c("0x"+Long.toHexString(base+1),"timeline.fir","FxTimelineControl"));
            list.add(c("0x"+Long.toHexString(base+2),"timeline.seco","FxTimelineControl"));
            if(i<2) list.add(c("0x"+Long.toHexString(base+3),"timeline.am_pm","FxTimelineControl"));
        }
    }
    private HtcDigitSlotState state() {
        return new HtcDigitFlipSequence.Step(8,9,1,0.5f,60).slotState();
    }
    @Test public void bindsTheFourOriginalDigitControlSlotsInSmaliOrder() {
        HtcDigitControlBinding b=HtcDigitControlBinding.bind(scene(false),state(),"timeline.flip_minu");
        assertEquals(4,b.slots().size());
        assertEquals("0x20",b.slot(0).layerOffset);
        assertEquals("0x30",b.slot(1).layerOffset);
        assertEquals("0x40",b.slot(2).layerOffset);
        assertEquals("0x50",b.slot(3).layerOffset);
        assertEquals("0x21",b.slot(0).timelines.first);
        assertEquals("0x22",b.slot(0).timelines.second);
    }
    @Test public void exportsFramesAndPreservesM10VisibilityWhenCenterIsAbsent() {
        HtcDigitControlBinding b=HtcDigitControlBinding.bind(scene(false),state(),"timeline.flip_minu");
        assertEquals(8,b.frameOverrides().size());
        assertEquals(Float.valueOf(0f),b.frameOverrides().get("0x21"));
        assertEquals(Float.valueOf(9f),b.frameOverrides().get("0x22"));
        assertTrue("center timeline is absent in this M10 variant",
                b.visibilityOverrides().isEmpty());
    }
    @Test public void amPmStateMatchesOriginalFourLayerVisibilityAndFrames() {
        HtcDigitControlBinding b=HtcDigitControlBinding.bind(scene(false),state(),"timeline.flip_ho");
        assertEquals(2,b.amPmFrameOverrides(0).size());
        assertTrue(b.amPmFrameOverrides(0).values().stream().allMatch(v->v==0f));
        assertTrue(b.amPmFrameOverrides(1).values().stream().allMatch(v->v==1f));
        assertTrue(b.amPmVisibilityOverrides(0).values().stream().allMatch(Boolean::booleanValue));
        assertTrue(b.amPmVisibilityOverrides(1).values().stream().allMatch(Boolean::booleanValue));
        assertTrue(b.amPmFrameOverrides(-1).isEmpty());
        assertTrue(b.amPmVisibilityOverrides(-1).values().stream().noneMatch(Boolean::booleanValue));
    }

    @Test public void minuteAndHourGroupsResolveIndependently() {
        HtcDigitControlBinding minute=HtcDigitControlBinding.bind(scene(false),state(),"timeline.flip_minu");
        HtcDigitControlBinding hour=HtcDigitControlBinding.bind(scene(false),
                new HtcDigitFlipSequence.Step(7,8,1,0.5f,24).slotState(),"timeline.flip_ho");
        assertEquals("0x20",minute.slot(0).layerOffset);
        assertEquals("0x90",hour.slot(0).layerOffset);
    }
    @Test public void rejectsMissingRequiredFirstTimelineInsteadOfGuessing() {
        try {
            HtcDigitControlBinding.bind(scene(true),state(),"timeline.flip_minu");
            fail("missing first timeline must be rejected");
        } catch(IllegalStateException expected) {
            assertTrue(expected.getMessage().contains("incomplete"));
        }
    }
}
