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
        assertEquals(5,frames.size());
        assertEquals(0f,frames.get(0),0.001f);
        assertEquals(0f,frames.get(1),0.001f);
        assertEquals(1f,frames.get(2),0.001f);
        assertEquals(2f,frames.get(3),0.001f);
        assertEquals(2f,frames.get(4),0.001f);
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

    @Test public void markerPlaybackRunsUntilTheNextDistinctMarker() {
        List<HtcM10SceneAssetLoader.Marker> markers=java.util.Arrays.asList(
                new HtcM10SceneAssetLoader.Marker(0,31,"In",false),
                new HtcM10SceneAssetLoader.Marker(10,1,"Rest",false),
                new HtcM10SceneAssetLoader.Marker(20,21,"Out",false));
        HtcM10SceneAssetLoader.Control root=new HtcM10SceneAssetLoader.Control(
                "0x10",null,Collections.emptyList(),"s_01","FxTimelineControl",
                null,null,false,new JSONObject(),new JSONObject(),markers,Collections.emptyMap());
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene(
                "s_01.m10",Collections.singletonList(root),Collections.singletonMap(root.name,root));
        FakeScheduler scheduler=new FakeScheduler();
        List<Float> frames=new ArrayList<>();
        HtcM10TimelineExecutor player=new HtcM10TimelineExecutor(scene,scheduler,
                (name,frame,controls,done,event)->frames.add(frame),null,10);
        player.playMarker("s_01","In",FusionFxPlaybackMode.STOP_AT_END,1f,true,0,
                FusionFxTimeMapFunction.LINEAR);
        assertTrue(player.isPlaying("s_01"));
        scheduler.advanceTo(0);
        scheduler.advanceTo(50);
        assertTrue(player.isPlaying("s_01"));
        scheduler.advanceTo(100);
        assertFalse(player.isPlaying("s_01"));
        assertEquals(0f,frames.get(0),0.001f);
        assertEquals(10f,frames.get(frames.size()-1),0.001f);
    }

    @Test public void restMarkerLoopsUntilExplicitlyStopped() {
        List<HtcM10SceneAssetLoader.Marker> markers=java.util.Arrays.asList(
                new HtcM10SceneAssetLoader.Marker(0,31,"In",false),
                new HtcM10SceneAssetLoader.Marker(10,1,"Rest",false),
                new HtcM10SceneAssetLoader.Marker(20,21,"Out",false));
        HtcM10SceneAssetLoader.Control root=new HtcM10SceneAssetLoader.Control(
                "0x10",null,Collections.emptyList(),"s_01","FxTimelineControl",
                null,null,false,new JSONObject(),new JSONObject(),markers,Collections.emptyMap());
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene(
                "s_01.m10",Collections.singletonList(root),Collections.singletonMap(root.name,root));
        FakeScheduler scheduler=new FakeScheduler();
        List<Float> frames=new ArrayList<>();
        List<Boolean> completions=new ArrayList<>();
        HtcM10TimelineExecutor player=new HtcM10TimelineExecutor(scene,scheduler,
                (name,frame,controls,done,event)->{frames.add(frame);completions.add(done);},
                null,10);
        player.playMarker("s_01","Rest",FusionFxPlaybackMode.LOOPING,1f,true,0,
                FusionFxTimeMapFunction.LINEAR);
        scheduler.advanceTo(250);
        assertTrue(player.isPlaying("s_01"));
        assertTrue(frames.contains(10f));
        assertTrue(frames.contains(20f));
        assertTrue(frames.stream().anyMatch(frame->frame>10f&&frame<20f));
        assertFalse(completions.contains(true));
        player.stop("s_01");
        assertFalse(player.isPlaying("s_01"));
    }

    @Test public void sceneContainerSupportsItsOwnInAndRestMarkers() {
        List<HtcM10SceneAssetLoader.Marker> markers=java.util.Arrays.asList(
                new HtcM10SceneAssetLoader.Marker(0,31,"In",false),
                new HtcM10SceneAssetLoader.Marker(10,1,"Rest",false),
                new HtcM10SceneAssetLoader.Marker(20,21,"Out",false));
        HtcM10SceneAssetLoader.Control container=new HtcM10SceneAssetLoader.Control(
                "0x10",null,Collections.emptyList(),"scenecontainer.forecast_weather_sta",
                "FxSceneContainer",null,null,false,new JSONObject(),new JSONObject(),
                markers,Collections.emptyMap());
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene(
                "clock_weather_half.m10",Collections.singletonList(container),
                Collections.singletonMap(container.name,container));
        assertTrue(scene.timeline(container.name)==container);
        FakeScheduler scheduler=new FakeScheduler();
        HtcM10TimelineExecutor player=new HtcM10TimelineExecutor(scene,scheduler,
                (name,frame,controls,done,event)->{},null,10);
        player.playMarker(container.name,"In",FusionFxPlaybackMode.STOP_AT_END,
                1f,true,0,FusionFxTimeMapFunction.LINEAR);
        scheduler.advanceTo(100);
        assertFalse(player.isPlaying(container.name));
        player.playMarker(container.name,"Rest",FusionFxPlaybackMode.LOOPING,
                1f,true,0,FusionFxTimeMapFunction.LINEAR);
        scheduler.advanceTo(300);
        assertTrue(player.isPlaying(container.name));
    }


    @Test public void finalMarkerUsesLastAnimatedDescendantFrame() {
        HtcM10SceneAssetLoader.Marker rest=
                new HtcM10SceneAssetLoader.Marker(10,1,"Rest",false);
        HtcM10SceneAssetLoader.Control root=new HtcM10SceneAssetLoader.Control(
                "0x10",null,Collections.emptyList(),"scenecontainer.forecast_weather_sta",
                "FxSceneContainer",null,null,false,new JSONObject(),new JSONObject(),
                Collections.singletonList(rest),Collections.emptyMap());
        java.util.Map<String,HtcM10SceneAssetLoader.Property> properties=new LinkedHashMap<>();
        properties.put("Opacity",HtcM10SceneAssetLoader.Property.track(
                HtcM10DecodedTrack.scalar(new int[]{10,20,30},new float[]{0f,1f,1f}),
                null,null));
        HtcM10SceneAssetLoader.Control child=new HtcM10SceneAssetLoader.Control(
                "0x20","0x10",Collections.emptyList(),"weather_icon",
                "FxTextureControl",null,null,false,new JSONObject(),new JSONObject(),
                Collections.emptyList(),properties);
        List<HtcM10SceneAssetLoader.Control> controls=java.util.Arrays.asList(root,child);
        java.util.Map<String,HtcM10SceneAssetLoader.Control> names=new LinkedHashMap<>();
        names.put(root.name,root); names.put(child.name,child);
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene(
                "clock_weather_half.m10",controls,names);
        FakeScheduler scheduler=new FakeScheduler();
        List<Float> frames=new ArrayList<>();
        HtcM10TimelineExecutor player=new HtcM10TimelineExecutor(scene,scheduler,
                (name,frame,controlFrames,done,event)->frames.add(frame),null,10);
        player.playMarker(root.name,"Rest",FusionFxPlaybackMode.LOOPING,1f,false,0,
                FusionFxTimeMapFunction.LINEAR);
        scheduler.advanceTo(200);
        assertTrue(player.isPlaying(root.name));
        assertTrue(frames.stream().anyMatch(frame->frame>10f&&frame<=30f));
        player.stop(root.name);
    }


    @Test public void markerPlaybackCanTargetSecondTimelineWithDuplicateNameByOffset() {
        HtcM10SceneAssetLoader.Control first=new HtcM10SceneAssetLoader.Control(
                "0x10",null,Collections.emptyList(),"timeline.weather_type","FxTimelineControl",
                null,null,false,new JSONObject(),new JSONObject(),
                Collections.singletonList(new HtcM10SceneAssetLoader.Marker(2,1,"position_1",false)),
                Collections.emptyMap());
        HtcM10SceneAssetLoader.Control second=new HtcM10SceneAssetLoader.Control(
                "0x20",null,Collections.emptyList(),"timeline.weather_type","FxTimelineControl",
                null,null,false,new JSONObject(),new JSONObject(),
                java.util.Arrays.asList(
                        new HtcM10SceneAssetLoader.Marker(12,1,"position_1",false),
                        new HtcM10SceneAssetLoader.Marker(20,1,"position_2",false)),
                Collections.emptyMap());
        List<HtcM10SceneAssetLoader.Control> controls=java.util.Arrays.asList(first,second);
        java.util.Map<String,HtcM10SceneAssetLoader.Control> names=new LinkedHashMap<>();
        names.put(first.name,first);
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene(
                "clock_weather_half.m10",controls,names);
        FakeScheduler scheduler=new FakeScheduler();
        List<Float> frames=new ArrayList<>();
        HtcM10TimelineExecutor player=new HtcM10TimelineExecutor(scene,scheduler,
                (name,frame,controlFrames,done,event)->frames.add(frame),null,10);
        player.playMarkerAtOffset("0x20","position_1",FusionFxPlaybackMode.STOP_AT_END,
                1f,false,0,FusionFxTimeMapFunction.LINEAR);
        scheduler.advanceTo(0);
        assertEquals(12f,frames.get(0),0.001f);
        assertTrue(player.isPlaying("0x20"));
        scheduler.advanceTo(80);
        assertEquals(20f,frames.get(frames.size()-1),0.001f);
        assertFalse(player.isPlaying("0x20"));
    }


    @Test public void stopCancelsPlaybackStartedBySourceOffset() {
        HtcM10SceneAssetLoader.Marker marker=
                new HtcM10SceneAssetLoader.Marker(4,1,"position_1",false);
        HtcM10SceneAssetLoader.Marker next=
                new HtcM10SceneAssetLoader.Marker(24,1,"position_2",false);
        HtcM10SceneAssetLoader.Control timeline=new HtcM10SceneAssetLoader.Control(
                "0x20",null,Collections.emptyList(),"timeline.weather_type",
                "FxTimelineControl",null,null,false,new JSONObject(),new JSONObject(),
                java.util.Arrays.asList(marker,next),Collections.emptyMap());
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene(
                "clock_weather_half.m10",Collections.singletonList(timeline),
                Collections.singletonMap(timeline.name,timeline));
        FakeScheduler scheduler=new FakeScheduler();
        List<Float> frames=new ArrayList<>();
        HtcM10TimelineExecutor player=new HtcM10TimelineExecutor(scene,scheduler,
                (name,frame,controlFrames,done,event)->frames.add(frame),null,10);
        player.playMarkerAtOffset("0x20","position_1",FusionFxPlaybackMode.STOP_AT_END,
                1f,false,0,FusionFxTimeMapFunction.LINEAR);
        scheduler.advanceTo(0);
        assertTrue(player.isPlaying("0x20"));
        player.stop("0x20");
        scheduler.advanceTo(500);
        assertFalse(player.isPlaying("0x20"));
        assertEquals(4f,frames.get(0),0.001f);
        assertEquals(4f,frames.get(frames.size()-1),0.001f);
    }


    @Test public void resolvesTruncatedPositionThreeMarkerFromOriginalM10Payload() {
        List<HtcM10SceneAssetLoader.Marker> markers=java.util.Arrays.asList(
                new HtcM10SceneAssetLoader.Marker(0,1,"position_1",false),
                new HtcM10SceneAssetLoader.Marker(5,1,"position_2",false),
                new HtcM10SceneAssetLoader.Marker(10,1,"position",true));
        HtcM10SceneAssetLoader.Control timeline=new HtcM10SceneAssetLoader.Control(
                "0x20",null,Collections.emptyList(),"timeline.weather_type","FxTimelineControl",
                null,null,false,new JSONObject(),new JSONObject(),markers,Collections.emptyMap());
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene(
                "clock_weather_half.m10",Collections.singletonList(timeline),
                Collections.singletonMap(timeline.name,timeline));
        FakeScheduler scheduler=new FakeScheduler();
        List<Float> frames=new ArrayList<>();
        HtcM10TimelineExecutor player=new HtcM10TimelineExecutor(scene,scheduler,
                (name,frame,controlFrames,done,event)->frames.add(frame),null,10);
        player.playMarkerAtOffset("0x20","position_3",FusionFxPlaybackMode.STOP_AT_END,
                1f,false,0,FusionFxTimeMapFunction.LINEAR);
        scheduler.advanceTo(0);
        assertEquals(10f,frames.get(0),0.001f);
        assertFalse(player.isPlaying("0x20"));
    }

    @Test public void loopingPlaybackReemitsItsFirstFrameAtEachCycleBoundary(){
        FakeScheduler scheduler=new FakeScheduler();
        List<Float> frames=new ArrayList<>();
        HtcM10TimelineExecutor player=new HtcM10TimelineExecutor(scene(),scheduler,
                (name,frame,controls,done,event)->frames.add(frame),null,10);
        player.playFrames("timeline.flip_minu",0,2,FusionFxPlaybackMode.LOOPING,
                1f,false,0,FusionFxTimeMapFunction.LINEAR);
        scheduler.advanceTo(20);
        assertEquals(5,frames.size());
        assertEquals(0f,frames.get(0),0.001f);
        assertEquals(0f,frames.get(1),0.001f);
        assertEquals(1f,frames.get(2),0.001f);
        assertEquals(2f,frames.get(3),0.001f);
        assertEquals(0f,frames.get(4),0.001f);
        scheduler.advanceTo(30);
        assertEquals(1f,frames.get(5),0.001f);
        player.stop("timeline.flip_minu");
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
        assertEquals(1,frames.size());
        assertEquals(0f,frames.get(0),0.001f);
        assertFalse(player.isPlaying("timeline.flip_minu"));
    }
    @Test public void duplicateM10NamesRemainDistinctBySourceOffset() {
        HtcM10SceneAssetLoader.Control root=new HtcM10SceneAssetLoader.Control(
                "0x10",null,Collections.emptyList(),"timeline.flip_minu","FxTimelineControl",
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),
                Collections.emptyMap());
        HtcM10SceneAssetLoader.Control first=new HtcM10SceneAssetLoader.Control(
                "0x20","0x10",Collections.emptyList(),"tile_all_","FxTimelineControl",
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),
                Collections.emptyMap());
        HtcM10SceneAssetLoader.Control second=new HtcM10SceneAssetLoader.Control(
                "0x30","0x10",Collections.emptyList(),"tile_all_","FxTimelineControl",
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),
                Collections.emptyMap());
        List<HtcM10SceneAssetLoader.Control> controls=java.util.Arrays.asList(root,first,second);
        java.util.Map<String,HtcM10SceneAssetLoader.Control> names=new LinkedHashMap<>();
        names.put(root.name,root);
        names.put(first.name,first);
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene(
                "clock_weather_half.m10",controls,names);
        assertSame(first,scene.controlAtOffset("0x20"));
        assertSame(second,scene.controlAtOffset("0x30"));
        FakeScheduler scheduler=new FakeScheduler();
        final java.util.Map<String,HtcM10ControlFrame>[] captured=new java.util.Map[1];
        HtcM10TimelineExecutor player=new HtcM10TimelineExecutor(scene,scheduler,
                (name,frame,frames,done,event)->captured[0]=frames,null,10);
        player.playFrames(root.name,0,1,FusionFxPlaybackMode.STOP_AT_END,
                1f,false,0,FusionFxTimeMapFunction.LINEAR);
        scheduler.advanceTo(0);
        assertNotNull(captured[0]);
        assertTrue(captured[0].containsKey("0x20"));
        assertTrue(captured[0].containsKey("0x30"));
        assertEquals("0x20",captured[0].get("0x20").controlOffset);
        assertEquals("0x30",captured[0].get("0x30").controlOffset);
    }

    @Test public void nestedDigitFlipTimelineSamplesFlattenedSpriteDescendants() {
        HtcM10SceneAssetLoader.Control minute=new HtcM10SceneAssetLoader.Control(
                "0x10",null,Collections.emptyList(),"timeline.flip_minu","FxTimelineControl",
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),Collections.emptyMap());
        HtcM10SceneAssetLoader.Control playback=new HtcM10SceneAssetLoader.Control(
                "0x20","0x10",Collections.emptyList(),"timeline.tile_flip_anim_minu","FxTimelineControl",
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),Collections.emptyMap());
        java.util.Map<String,HtcM10SceneAssetLoader.Property> animated=new LinkedHashMap<>();
        animated.put("Opacity",HtcM10SceneAssetLoader.Property.track(
                HtcM10DecodedTrack.scalar(new int[]{0,10},new float[]{0f,1f}),null,null));
        HtcM10SceneAssetLoader.Control sprite=new HtcM10SceneAssetLoader.Control(
                "0x30",null,Collections.emptyList(),"digit_top","FxTextureControl",
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),animated);
        HtcM10SceneAssetLoader.Control hour=new HtcM10SceneAssetLoader.Control(
                "0x80",null,Collections.emptyList(),"timeline.flip_ho","FxTimelineControl",
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),Collections.emptyMap());
        List<HtcM10SceneAssetLoader.Control> controls=java.util.Arrays.asList(minute,playback,sprite,hour);
        java.util.Map<String,HtcM10SceneAssetLoader.Control> names=new LinkedHashMap<>();
        for(HtcM10SceneAssetLoader.Control control:controls) names.put(control.name,control);
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene(
                "clock_weather_half.m10",controls,names);
        FakeScheduler scheduler=new FakeScheduler();
        List<java.util.Map<String,HtcM10ControlFrame>> samples=new ArrayList<>();
        HtcM10TimelineExecutor player=new HtcM10TimelineExecutor(scene,scheduler,
                (name,frame,frames,done,event)->samples.add(frames),null,10);
        player.playFrames("0x20",0,10,FusionFxPlaybackMode.STOP_AT_END,
                1f,true,0,FusionFxTimeMapFunction.LINEAR);
        scheduler.advanceTo(0);
        assertFalse(samples.isEmpty());
        assertTrue("flattened sprite pose must be sampled with nested digit timeline",
                samples.get(0).containsKey("0x30"));
    }

    @Test public void sampledDigitFlipFramesDriveTheRenderedSpriteWorldRotation() {
        HtcM10SceneAssetLoader.Control outer=new HtcM10SceneAssetLoader.Control(
                "0x10",null,Collections.emptyList(),"timeline.flip_minu","FxTimelineControl",
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),Collections.emptyMap());
        HtcM10SceneAssetLoader.Control playback=new HtcM10SceneAssetLoader.Control(
                "0x20","0x10",Collections.emptyList(),"timeline.tile_flip_anim_minu","FxTimelineControl",
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),Collections.emptyMap());
        java.util.Map<String,HtcM10SceneAssetLoader.Property> flipProps=new LinkedHashMap<>();
        flipProps.put("Rotation",HtcM10SceneAssetLoader.Property.track(
                HtcM10DecodedTrack.quaternion(new int[]{0,10},
                        new float[][]{{0f,0f,0f,1f},{1f,0f,0f,0f}}),null,null));
        HtcM10SceneAssetLoader.Control flip=new HtcM10SceneAssetLoader.Control(
                "0x30","0x20",Collections.emptyList(),"tile_all_","FxTimelineControl",
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),flipProps);
        HtcM10SceneAssetLoader.Control sprite=new HtcM10SceneAssetLoader.Control(
                "0x40","0x30",Collections.emptyList(),"9_top","FxTextureControl",
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),Collections.emptyMap());
        List<HtcM10SceneAssetLoader.Control> controls=java.util.Arrays.asList(outer,playback,flip,sprite);
        java.util.Map<String,HtcM10SceneAssetLoader.Control> names=new LinkedHashMap<>();
        for(HtcM10SceneAssetLoader.Control control:controls) names.put(control.name,control);
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene(
                "clock_weather_half.m10",controls,names);
        FakeScheduler scheduler=new FakeScheduler();
        final java.util.Map<String,HtcM10ControlFrame>[] sampled=new java.util.Map[]{Collections.emptyMap()};
        HtcM10TimelineExecutor player=new HtcM10TimelineExecutor(scene,scheduler,
                (name,frame,frames,done,event)->sampled[0]=frames,null,10);
        player.playFrames("0x20",0,10,FusionFxPlaybackMode.STOP_AT_END,
                1f,true,0,FusionFxTimeMapFunction.LINEAR);
        scheduler.advanceTo(50);
        assertTrue("digit flip control must be sampled",sampled[0].containsKey("0x30"));
        HtcM10HierarchyTransform.World world=HtcM10HierarchyTransform.resolve(
                scene,sprite,sampled[0]);
        assertEquals((float)Math.sqrt(.5),world.rotation[0],1e-4f);
        assertEquals((float)Math.sqrt(.5),world.rotation[3],1e-4f);
        HtcM10HierarchyTransform.Point midpoint=world.map(0f,1f,0f);
        assertEquals(0f,midpoint.y,1e-4f);
        assertEquals(1f,midpoint.z,1e-4f);
    }

    @Test public void timelineUsesChildOffsetsWhenVisualRecordsOmitParentOffset(){
        HtcM10SceneAssetLoader.Control child=new HtcM10SceneAssetLoader.Control(
                "0x20",null,Collections.emptyList(),"weather.icon","FxImageControl",
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),
                Collections.emptyMap());
        HtcM10SceneAssetLoader.Control root=new HtcM10SceneAssetLoader.Control(
                "0x10",null,Collections.singletonList("0x20"),"timeline.weather_type",
                "FxTimelineControl",null,null,false,new JSONObject(),new JSONObject(),
                Collections.emptyList(),Collections.emptyMap());
        List<HtcM10SceneAssetLoader.Control> controls=java.util.Arrays.asList(root,child);
        java.util.Map<String,HtcM10SceneAssetLoader.Control> names=new LinkedHashMap<>();
        names.put(root.name,root); names.put(child.name,child);
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene(
                "clock_weather_half.m10",controls,names);
        FakeScheduler scheduler=new FakeScheduler();
        final java.util.Map<String,HtcM10ControlFrame>[] captured=new java.util.Map[1];
        HtcM10TimelineExecutor player=new HtcM10TimelineExecutor(scene,scheduler,
                (name,frame,frames,done,event)->captured[0]=frames,null,10);
        player.playFrames("0x10",0,1,FusionFxPlaybackMode.STOP_AT_END,
                1f,false,0,FusionFxTimeMapFunction.LINEAR);
        assertNotNull(captured[0]);
        assertTrue(captured[0].containsKey("0x20"));
    }

}
