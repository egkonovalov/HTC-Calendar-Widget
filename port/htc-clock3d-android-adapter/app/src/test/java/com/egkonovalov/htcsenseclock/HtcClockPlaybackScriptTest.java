package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.*;

public class HtcClockPlaybackScriptTest {
    private static final class RecordingPort implements FusionFxControlPort {
        final List<String> calls = new ArrayList<>();
        @Override public boolean hasControl(String name) { return name != null; }
        @Override public void setText(String name, CharSequence text) {}
        @Override public void setVisible(String name, boolean visible) {}
        @Override public void setFrame(String name, float frame) {}
        @Override public void playMarker(String name, String marker,
                FusionFxPlaybackMode mode, float speed, boolean trigger,
                int delay, FusionFxTimeMapFunction map) {
            calls.add("marker:" + name + ":" + marker + ":" + mode + ":" + speed + ":" + trigger + ":" + map);
        }
        @Override public void playFrames(String name, int start, int end,
                FusionFxPlaybackMode mode, float speed, boolean trigger,
                int delay, FusionFxTimeMapFunction map) {
            calls.add("frames:" + name + ":" + start + ":" + end + ":" + mode + ":" + speed + ":" + trigger + ":" + map);
        }
        @Override public void playWithName(String name, String playbackName,
                int start, int end, FusionFxPlaybackMode mode, float speed,
                boolean trigger, int delay, FusionFxTimeMapFunction map) {}
        @Override public boolean isPlaying(String name) { return false; }
        @Override public void stop(String name) {}
    }

    @Test public void digitFlipMatchesOriginalResetThenPlaySequence() {
        RecordingPort port = new RecordingPort();
        assertTrue(HtcClockPlaybackScript.playDigitFlip(port, ClockWeatherControlNames.MINUTE_TILE_FLIP_TIMELINE, 2));
        assertEquals(1.0f, HtcClockPlaybackScript.digitFlipSpeed(2), 0.0f);
        assertEquals(0.5f, HtcClockPlaybackScript.digitFlipSpeed(1), 0.0f);
        assertEquals(Arrays.asList(
                "frames:timeline.tile_flip_anim_minu:0:0:STOP_AT_END:1.0:false:LINEAR",
                "frames:timeline.tile_flip_anim_minu:0:10:STOP_AT_END:1.0:true:LINEAR"
        ), port.calls);
    }

    @Test public void minuteAndHourHelpersUseExactM10RootTimelineNames() {
        RecordingPort minute = new RecordingPort();
        assertTrue(HtcClockPlaybackScript.playMinuteFlip(minute, 1));
        assertTrue(minute.calls.get(0).startsWith(
                "frames:" + ClockWeatherControlNames.MINUTE_TILE_FLIP_TIMELINE + ":0:0:"));
        assertTrue(minute.calls.get(1).startsWith(
                "frames:" + ClockWeatherControlNames.MINUTE_TILE_FLIP_TIMELINE + ":0:10:"));

        RecordingPort hour = new RecordingPort();
        assertTrue(HtcClockPlaybackScript.playHourFlip(hour, 2));
        assertTrue(hour.calls.get(0).startsWith(
                "frames:" + ClockWeatherControlNames.HOUR_TILE_FLIP_TIMELINE + ":0:0:"));
        assertTrue(hour.calls.get(1).startsWith(
                "frames:" + ClockWeatherControlNames.HOUR_TILE_FLIP_TIMELINE + ":0:10:"));
    }

    @Test public void digitLayoutMatchesOriginalSingleDoubleAnd24HourRules() {
        HtcDigitLayoutState single = HtcDigitLayoutState.forNumber(7, 60);
        assertEquals(0, single.tensFrame);
        assertEquals(7, single.onesFrame);
        assertTrue(single.showCenterDigit);
        assertFalse(single.showDoubleDigits);

        HtcDigitLayoutState doubleDigits = HtcDigitLayoutState.forNumber(23, 60);
        assertEquals(2, doubleDigits.tensFrame);
        assertEquals(3, doubleDigits.onesFrame);
        assertTrue(doubleDigits.showDoubleDigits);
        assertFalse(doubleDigits.showCenterDigit);

        HtcDigitLayoutState hour = HtcDigitLayoutState.forNumber(3, 24);
        assertEquals(0, hour.tensFrame);
        assertEquals(3, hour.onesFrame);
        assertTrue(hour.showDoubleDigits);
    }

    @Test public void temperatureLayoutUsesLongestHighLowString() {
        assertEquals("position_1", HtcClockPlaybackScript.weatherTemperatureLayoutMarker("8", "-2"));
        assertEquals("position_2", HtcClockPlaybackScript.weatherTemperatureLayoutMarker("12", "-15"));
        assertEquals("position_3", HtcClockPlaybackScript.weatherTemperatureLayoutMarker("100", "-120"));
    }

    @Test public void weatherConditionStartsInAndSunnyOverlayOnlyWhenNeeded() {
        RecordingPort sunny = new RecordingPort();
        assertTrue(HtcClockPlaybackScript.playWeatherCondition(
                sunny, "timeline.s_01", "timeline.sunlight", true));
        assertEquals(2, sunny.calls.size());
        assertTrue(sunny.calls.get(0).contains(":In:"));
        assertTrue(sunny.calls.get(1).contains(":weather_overlay_light:"));

        RecordingPort cloudy = new RecordingPort();
        assertTrue(HtcClockPlaybackScript.playWeatherCondition(
                cloudy, "timeline.s_04", "timeline.sunlight", false));
        assertEquals(1, cloudy.calls.size());
    }
}
