package com.egkonovalov.htcsenseclock;

import org.json.JSONObject;
import org.junit.Test;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

public class HtcClockDigitPlaybackControllerTest {
    private static final class FakeScheduler implements HtcM10TimelineExecutor.Scheduler {
        long now;
        final List<Runnable> tasks=new ArrayList<>();
        @Override public long nowMillis(){return now;}
        @Override public void postDelayed(Runnable task,long delay){if(delay==0) task.run(); else tasks.add(task);}
        @Override public void remove(Runnable task){tasks.remove(task);}
    }

    private static HtcM10SceneAssetLoader.Scene scene() {
        HtcM10SceneAssetLoader.Control minute=new HtcM10SceneAssetLoader.Control(
                "0x10",null,Collections.emptyList(),ClockWeatherControlNames.MINUTE_FLIP_TIMELINE,
                "FxTimelineControl",null,null,false,new JSONObject(),new JSONObject(),
                Collections.emptyList(),Collections.emptyMap());
        HtcM10SceneAssetLoader.Control minuteTile=new HtcM10SceneAssetLoader.Control(
                "0x11",minute.offset,Collections.emptyList(),ClockWeatherControlNames.MINUTE_FLIP_ANIMATION,
                "FxTimelineControl",null,null,false,new JSONObject(),new JSONObject(),
                Collections.emptyList(),Collections.emptyMap());
        HtcM10SceneAssetLoader.Control hour=new HtcM10SceneAssetLoader.Control(
                "0x20",null,Collections.emptyList(),ClockWeatherControlNames.HOUR_FLIP_TIMELINE,
                "FxTimelineControl",null,null,false,new JSONObject(),new JSONObject(),
                Collections.emptyList(),Collections.emptyMap());
        HtcM10SceneAssetLoader.Control hourTile=new HtcM10SceneAssetLoader.Control(
                "0x21",hour.offset,Collections.emptyList(),ClockWeatherControlNames.HOUR_FLIP_ANIMATION,
                "FxTimelineControl",null,null,false,new JSONObject(),new JSONObject(),
                Collections.emptyList(),Collections.emptyMap());
        java.util.Map<String,HtcM10SceneAssetLoader.Control> names=new java.util.LinkedHashMap<>();
        names.put(minute.name,minute);names.put(minuteTile.name,minuteTile);
        names.put(hour.name,hour);names.put(hourTile.name,hourTile);
        return new HtcM10SceneAssetLoader.Scene("clock_weather_half.m10",
                java.util.Arrays.asList(minute,minuteTile,hour,hourTile),names);
    }

    @Test public void wallClockChangeSelectsOneOrTwoOriginalDigitSteps() {
        FakeScheduler scheduler=new FakeScheduler();
        List<String> steps=new ArrayList<>();
        List<Float> frames=new ArrayList<>();
        HtcClockDigitPlaybackController controller=new HtcClockDigitPlaybackController(
                scene(),scheduler,new HtcClockDigitPlaybackController.Sink() {
            @Override public void onDigitStep(String component,HtcDigitFlipSequence.Step step) {
                steps.add(component+":"+step.fromNumber+">"+step.toNumber+":"+step.playbackSpeed);
            }
            @Override public void onTimelineFrame(String timeline,float frame,
                    java.util.Map<String,HtcM10ControlFrame> controls,boolean completed,boolean event) {
                frames.add(frame);
            }
            @Override public void onDigitComplete(String component,int value) {}
        },8,9,16);

        controller.onTimeChanged(8,10); // 09 -> 10 changes both digit positions.
        assertEquals(1,steps.size());
        assertEquals("minute:9>9:1.0",steps.get(0));
        assertTrue(controller.isMinuteAnimating());
        assertFalse(controller.isHourAnimating());

        FakeScheduler nextScheduler=new FakeScheduler();
        steps.clear();
        HtcClockDigitPlaybackController nextController=new HtcClockDigitPlaybackController(
                scene(),nextScheduler,new HtcClockDigitPlaybackController.Sink() {
            @Override public void onDigitStep(String component,HtcDigitFlipSequence.Step step) {
                steps.add(component+":"+step.fromNumber+">"+step.toNumber+":"+step.playbackSpeed);
            }
            @Override public void onTimelineFrame(String timeline,float frame,
                    java.util.Map<String,HtcM10ControlFrame> controls,boolean completed,boolean event) {}
            @Override public void onDigitComplete(String component,int value) {}
        },8,10,16);
        nextController.onTimeChanged(8,11); // 10 -> 11 changes only the ones position.
        assertEquals(1,steps.size());
        assertEquals("minute:10>11:0.5",steps.get(0));
        assertEquals(8,nextController.lastHour());
        assertEquals(11,nextController.lastMinute());
    }

    @Test public void hourAndMinuteUseSeparateOriginalRootTimelines() {
        FakeScheduler scheduler=new FakeScheduler();
        List<String> roots=new ArrayList<>();
        HtcClockDigitPlaybackController controller=new HtcClockDigitPlaybackController(
                scene(),scheduler,new HtcClockDigitPlaybackController.Sink() {
            @Override public void onDigitStep(String component,HtcDigitFlipSequence.Step step) {}
            @Override public void onTimelineFrame(String timeline,float frame,
                    java.util.Map<String,HtcM10ControlFrame> controls,boolean completed,boolean event) {
                if(!roots.contains(timeline)) roots.add(timeline);
            }
            @Override public void onDigitComplete(String component,int value) {}
        },9,59,16);
        controller.onTimeChanged(10,0);
        assertTrue(roots.contains("0x11"));
        assertTrue(roots.contains("0x21"));
        assertEquals(10,controller.lastHour());
        assertEquals(0,controller.lastMinute());
    }

    @Test public void changedDigitCountIsBasedOnTensAndOnes() {
        assertEquals(1,HtcClockDigitPlaybackController.changedDigitCount(12,13));
        assertEquals(2,HtcClockDigitPlaybackController.changedDigitCount(9,10));
        assertEquals(2,HtcClockDigitPlaybackController.changedDigitCount(59,0));
        assertEquals(0,HtcClockDigitPlaybackController.changedDigitCount(17,17));
    }
}
