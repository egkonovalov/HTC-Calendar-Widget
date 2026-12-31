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

    private static HtcClockDigitPlaybackController controller(
            FakeScheduler scheduler,List<String> steps,List<String> roots,
            int initialHour,int initialMinute) {
        return new HtcClockDigitPlaybackController(scene(),scheduler,
                new HtcClockDigitPlaybackController.Sink() {
            @Override public void onDigitStep(String component,HtcDigitFlipSequence.Step step) {
                steps.add(component+":"+step.fromNumber+">"+step.toNumber+":"+step.playbackSpeed);
            }
            @Override public void onTimelineFrame(String timeline,float frame,
                    java.util.Map<String,HtcM10ControlFrame> controls,boolean completed,boolean event) {
                if(roots!=null&&!roots.contains(timeline))roots.add(timeline);
            }
            @Override public void onDigitComplete(String component,int value) {}
        },initialHour,initialMinute,16);
    }

    @Test public void everyMinuteUsesOriginalTwoStepSpeedOneSequence() {
        FakeScheduler scheduler=new FakeScheduler();
        List<String> steps=new ArrayList<>();
        HtcClockDigitPlaybackController controller=controller(scheduler,steps,null,8,10);

        controller.onTimeChanged(8,11); // Original setDestNumber(11, 2).
        assertEquals(Collections.singletonList("minute:10>10:1.0"),steps);
        assertTrue(controller.isMinuteAnimating());
        assertFalse(controller.isHourAnimating());
        assertEquals(8,controller.lastHour());
        assertEquals(11,controller.lastMinute());
    }

    @Test public void minuteTensBoundaryStillUsesTwoStepSequence() {
        FakeScheduler scheduler=new FakeScheduler();
        List<String> steps=new ArrayList<>();
        HtcClockDigitPlaybackController controller=controller(scheduler,steps,null,8,9);

        controller.onTimeChanged(8,10); // Original first step is 09 -> 09, then 09 -> 10.
        assertEquals(Collections.singletonList("minute:9>9:1.0"),steps);
        assertTrue(controller.isMinuteAnimating());
    }

    @Test public void everyHourUsesOneStepEvenWhenBothDigitsChange() {
        FakeScheduler scheduler=new FakeScheduler();
        List<String> steps=new ArrayList<>();
        HtcClockDigitPlaybackController controller=controller(scheduler,steps,null,9,59);

        controller.onTimeChanged(10,59); // Original setDestNumber(10), default flipCount=1.
        assertEquals(Collections.singletonList("hour:9>10:0.5"),steps);
        assertFalse(controller.isMinuteAnimating());
        assertTrue(controller.isHourAnimating());
        assertEquals(10,controller.lastHour());
    }

    @Test public void twelveHourModeUsesTwelveHourGlyphsAndAmPmState() {
        FakeScheduler scheduler=new FakeScheduler();
        List<String> steps=new ArrayList<>();
        List<Integer> amPm=new ArrayList<>();
        HtcClockDigitPlaybackController controller=new HtcClockDigitPlaybackController(
                scene(),scheduler,new HtcClockDigitPlaybackController.Sink() {
            @Override public void onDigitStep(String component,HtcDigitFlipSequence.Step step) {
                steps.add(component+":"+step.fromNumber+">"+step.toNumber+":"+step.playbackSpeed);
            }
            @Override public void onAmPmChanged(int value) { amPm.add(value); }
            @Override public void onTimelineFrame(String timeline,float frame,
                    java.util.Map<String,HtcM10ControlFrame> controls,boolean completed,boolean event) {}
            @Override public void onDigitComplete(String component,int value) {}
        },0,59,16,false);

        assertEquals(12,HtcClockDigitPlaybackController.displayHour(0,false));
        assertEquals(12,HtcClockDigitPlaybackController.displayHour(12,false));
        assertEquals(1,HtcClockDigitPlaybackController.displayHour(13,false));
        assertEquals(0,amPm.get(0).intValue());

        controller.onTimeChanged(13,0);
        assertEquals(1,amPm.get(1).intValue());
        assertEquals("hour:12>1:0.5",steps.get(0));
        controller.onTimeChanged(0,0);
        assertEquals(0,amPm.get(2).intValue());
        assertEquals("hour:1>12:0.5",steps.get(1));
    }

    @Test public void hourAndMinuteUseSeparateOriginalRootTimelines() {
        FakeScheduler scheduler=new FakeScheduler();
        List<String> steps=new ArrayList<>();
        List<String> roots=new ArrayList<>();
        HtcClockDigitPlaybackController controller=controller(scheduler,steps,roots,9,59);

        controller.onTimeChanged(10,0);
        assertTrue(roots.contains("0x11"));
        assertTrue(roots.contains("0x21"));
        assertEquals(10,controller.lastHour());
        assertEquals(0,controller.lastMinute());
    }
}
