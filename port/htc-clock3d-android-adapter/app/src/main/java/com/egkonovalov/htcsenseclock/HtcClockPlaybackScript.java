package com.egkonovalov.htcsenseclock;

/**
 * Small, renderer-independent playback scripts recovered from the original
 * HtcClock3DWidget call sites. This is not a complete M10 scene renderer.
 */
public final class HtcClockPlaybackScript {
    private HtcClockPlaybackScript() {}

    /** Original DigitControl uses speed 1.0 for a two-step flip, otherwise 0.5. */
    public static float digitFlipSpeed(int flipCount) {
        return flipCount == 2 ? 1.0f : 0.5f;
    }

    /**
     * Replays the verified DigitControl sequence:
     * non-event reset at frame 0, then an event-triggering 0..10 flip.
     */
    public static boolean playDigitFlip(FusionFxControlPort port,
                                        String rootTimeline, int flipCount) {
        return playDigitFlip(port, rootTimeline, digitFlipSpeed(flipCount));
    }

    /** Executes a flip using the exact speed already selected by DigitControl. */
    public static boolean playDigitFlip(FusionFxControlPort port,
                                        String rootTimeline, float speed) {
        if (port == null || rootTimeline == null || !port.hasControl(rootTimeline)
                || !Float.isFinite(speed) || speed <= 0f) {
            return false;
        }
        port.playFrames(rootTimeline,0,0,FusionFxPlaybackMode.STOP_AT_END,
                speed,false,0,FusionFxTimeMapFunction.LINEAR);
        return playDigitFlipFromStart(port,rootTimeline,speed);
    }

    /** Start the original 0..10 tile flip after old slots and frame-zero reset are applied. */
    public static boolean playDigitFlipFromStart(FusionFxControlPort port,String tileTimeline,float speed) {
        if(port==null||tileTimeline==null||!port.hasControl(tileTimeline)
                ||!Float.isFinite(speed)||speed<=0f)return false;
        port.playFrames(tileTimeline,0,10,FusionFxPlaybackMode.STOP_AT_END,
                speed,true,0,FusionFxTimeMapFunction.LINEAR);
        return true;
    }

    /** Play the original nested minute tile animation selected by HTC DigitControl.mRoot. */
    public static boolean playMinuteFlip(FusionFxControlPort port, int flipCount) {
        return playDigitFlip(port, ClockWeatherControlNames.MINUTE_FLIP_ANIMATION, flipCount);
    }

    /** Play the original nested hour tile animation selected by HTC DigitControl.mRoot. */
    public static boolean playHourFlip(FusionFxControlPort port, int flipCount) {
        return playDigitFlip(port, ClockWeatherControlNames.HOUR_FLIP_ANIMATION, flipCount);
    }

    /** Original WeatherView selects layout from max(H-temp length, L-temp length). */
    public static String weatherTemperatureLayoutMarker(String high, String low) {
        int length = Math.max(high == null ? 0 : high.length(),
                low == null ? 0 : low.length());
        if (length <= 2) return "position_1";
        if (length == 3) return "position_2";
        // The M10 payload truncates the declared 10-char "position_3" marker to "position".
        return "position_3";
    }

    public static boolean playWeatherTemperatureLayout(FusionFxControlPort port,
                                                        String weatherTypeTimeline,
                                                        String high, String low) {
        if (port == null || weatherTypeTimeline == null
                || !port.hasControl(weatherTypeTimeline)) return false;
        port.playMarker(weatherTypeTimeline, weatherTemperatureLayoutMarker(high, low),
                FusionFxPlaybackMode.STOP_AT_END, 1.0f, true, 0,
                FusionFxTimeMapFunction.LINEAR);
        return true;
    }

    /** Original WeatherView starts the condition's In marker and optional sunny overlay. */
    public static boolean playWeatherCondition(FusionFxControlPort port,
                                               String conditionTimeline,
                                               String sunlightTimeline,
                                               boolean sunny) {
        if (port == null || conditionTimeline == null || !port.hasControl(conditionTimeline)) {
            return false;
        }
        port.playMarker(conditionTimeline, "In", FusionFxPlaybackMode.STOP_AT_END,
                1.0f, true, 0, FusionFxTimeMapFunction.LINEAR);
        if (sunny && sunlightTimeline != null && port.hasControl(sunlightTimeline)) {
            port.playMarker(sunlightTimeline, "weather_overlay_light",
                    FusionFxPlaybackMode.STOP_AT_END, 1.0f, true, 0,
                    FusionFxTimeMapFunction.LINEAR);
        }
        return true;
    }
}
