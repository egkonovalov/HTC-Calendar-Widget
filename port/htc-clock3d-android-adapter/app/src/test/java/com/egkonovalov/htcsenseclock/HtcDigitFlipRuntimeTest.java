package com.egkonovalov.htcsenseclock;

import org.json.JSONObject;
import org.junit.Test;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

public class HtcDigitFlipRuntimeTest {
    private static final class FakeScheduler implements HtcM10TimelineExecutor.Scheduler {
        long now;
        final List<Entry> queue=new ArrayList<>();
        @Override public long nowMillis(){return now;}
        @Override public void postDelayed(Runnable task,long delay){queue.add(new Entry(now+delay,task));}
        @Override public void remove(Runnable task){queue.removeIf(e->e.task==task);}
        void advance(long target){
            while(true){
                Entry next=null;
                for(Entry e:queue) if(e.at<=target&&(next==null||e.at<next.at)) next=e;
                if(next==null) break;
                queue.remove(next); now=next.at; next.task.run();
            }
            now=target;
        }
        static final class Entry { final long at; final Runnable task; Entry(long a,Runnable r){at=a;task=r;} }
    }
    private static HtcM10SceneAssetLoader.Scene scene(){
        HtcM10SceneAssetLoader.Control root=new HtcM10SceneAssetLoader.Control(
                "0x10",null,Collections.emptyList(),ClockWeatherControlNames.MINUTE_FLIP_TIMELINE,
                "FxTimelineControl",null,null,false,new JSONObject(),new JSONObject(),
                Collections.emptyList(),Collections.emptyMap());
        HtcM10SceneAssetLoader.Control tile=new HtcM10SceneAssetLoader.Control(
                "0x20",root.offset,Collections.emptyList(),
                ClockWeatherControlNames.MINUTE_TILE_FLIP_TIMELINE,"FxTimelineControl",
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),
                Collections.emptyMap());
        List<HtcM10SceneAssetLoader.Control> controls=java.util.Arrays.asList(root,tile);
        java.util.Map<String,HtcM10SceneAssetLoader.Control> names=new java.util.LinkedHashMap<>();
        names.put(root.name,root);names.put(tile.name,tile);
        return new HtcM10SceneAssetLoader.Scene("clock_weather_half.m10",controls,names);
    }

    @Test public void twoStepRequestRunsTwoRootAnimationsAndCompletes(){
        FakeScheduler scheduler=new FakeScheduler();
        List<Integer> steps=new ArrayList<>(), completed=new ArrayList<>();
        List<String> frameTimelines=new ArrayList<>();
        HtcDigitFlipRuntime runtime=new HtcDigitFlipRuntime(scene(),scheduler,
                (name,frame,controls,done,event)->frameTimelines.add(name),
                new HtcDigitFlipRuntime.DigitStateSink(){
                    @Override public void onDigitStep(HtcDigitFlipSequence.Step step){steps.add(step.toNumber);}
                    @Override public void onDigitComplete(int value){completed.add(value);}
                },ClockWeatherControlNames.MINUTE_FLIP_TIMELINE,12,60,10);
        assertTrue(runtime.setNumber(15,2));
        assertEquals(Collections.singletonList(14),steps);
        scheduler.advance(100);
        assertEquals(java.util.Arrays.asList(14,15),steps);
        scheduler.advance(200);
        assertEquals(Collections.singletonList(15),completed);
        assertFalse(runtime.isRunning());
        assertFalse(frameTimelines.isEmpty());
        assertTrue(frameTimelines.stream().allMatch("0x20"::equals));
    }
}
