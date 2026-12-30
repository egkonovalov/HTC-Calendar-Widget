package com.egkonovalov.htcsenseclock;

import org.json.JSONObject;
import org.junit.Test;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import static org.junit.Assert.*;

public class HtcM10TimelineExecutorTest {
    private static final class FakeScheduler implements HtcM10TimelineExecutor.Scheduler {
        long now;
        final List<Entry> queue=new ArrayList<>();
        @Override public long nowMillis(){ return now; }
        @Override public void postDelayed(Runnable task,long delay){
            queue.add(new Entry(now+Math.max(0,delay),task));
        }
        @Override public void remove(Runnable task){
            queue.removeIf(entry->entry.task==task);
        }
        void advanceTo(long time){
            while(true){
                Entry next=null;
                for(Entry e:queue) if(e.at<=time && (next==null || e.at<next.at)) next=e;
                if(next==null) break;
                queue.remove(next); now=next.at; next.task.run();
            }
            now=time;
        }
        static final class Entry {
            final long at; final Runnable task;
            Entry(long at,Runnable task){this.at=at;this.task=task;}
        }
    }

    private static HtcM10SceneAssetLoader.Scene scene(){
        HtcM10SceneAssetLoader.Control root=new HtcM10SceneAssetLoader.Control(
                "0x10",null,Collections.emptyList(),"timeline.flip_minu",
                "FxTimelineControl",null,null,false,new JSONObject(),new JSONObject(),
                Collections.emptyList(),Collections.emptyMap());
        return new HtcM10SceneAssetLoader.Scene("clock_weather_half.m10",
                Collections.singletonList(root),Collections.singletonMap(root.name,root));
    }

    @Test public void executesEveryFrameAndSignalsCompletionOnlyAtEnd(){
        FakeScheduler scheduler=new FakeScheduler();
        List<Float> frames=new ArrayList<>();
        List<Boolean> completion=new ArrayList<>();
        HtcM10TimelineExecutor player=new HtcM10TimelineExecutor(scene(),scheduler,
                (name,frame,controls,done,event)->{frames.add(frame);completion.add(done);},
                (name,event)->assertEquals("timeline.flip_minu",name),10);
        player.playFrames("timeline.flip_minu",0,2,FusionFxPlaybackMode.STOP_AT_END,
                1f,true,0,FusionFxTimeMapFunction.LINEAR);
        assertTrue(player.isPlaying("timeline.flip_minu"));
        scheduler.advanceTo(0);
        scheduler.advanceTo(10);
        assertTrue(player.isPlaying("timeline.flip_minu"));
        scheduler.advanceTo(20);
        assertFalse(player.isPlaying("timeline.flip_minu"));
        assertEquals(0f,frames.get(0),0.001f);
        assertEquals(1f,frames.get(1),0.001f);
        assertEquals(2f,frames.get(frames.size()-1),0.001f);
        assertTrue(completion.get(completion.size()-1));
    }

    @Test public void markerPlaybackUsesRecoveredMarkerFrame(){
        HtcM10SceneAssetLoader.Marker marker=new HtcM10SceneAssetLoader.Marker(7,1,"Flip",false);
        HtcM10SceneAssetLoader.Control root=new HtcM10SceneAssetLoader.Control(
                "0x10",null,Collections.emptyList(),"timeline.flip_minu","FxTimelineControl",
                null,null,false,new JSONObject(),new JSONObject(),Collections.singletonList(marker),
                Collections.emptyMap());
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene(
                "clock_weather_half.m10",Collections.singletonList(root),
                Collections.singletonMap(root.name,root));
        FakeScheduler scheduler=new FakeScheduler();
        List<Float> frames=new ArrayList<>();
        HtcM10TimelineExecutor player=new HtcM10TimelineExecutor(scene,scheduler,
                (name,frame,controls,done,event)->frames.add(frame),null,10);
        player.playMarker(root.name,"Flip",FusionFxPlaybackMode.STOP_AT_END,1f,true,0,
                FusionFxTimeMapFunction.LINEAR);
        assertEquals(7f,frames.get(0),0.001f);
    }

    @Test public void stopCancelsPendingPlayback(){
        FakeScheduler scheduler=new FakeScheduler();
        List<Float> frames=new ArrayList<>();
        HtcM10TimelineExecutor player=new HtcM10TimelineExecutor(scene(),scheduler,
                (name,frame,controls,done,event)->frames.add(frame),null,10);
        player.playFrames("timeline.flip_minu",0,10,FusionFxPlaybackMode.STOP_AT_END,
                1f,false,0,FusionFxTimeMapFunction.LINEAR);
        player.stop("timeline.flip_minu");
        scheduler.advanceTo(1000);
        assertTrue(frames.isEmpty());
        assertFalse(player.isPlaying("timeline.flip_minu"));
    }
}
