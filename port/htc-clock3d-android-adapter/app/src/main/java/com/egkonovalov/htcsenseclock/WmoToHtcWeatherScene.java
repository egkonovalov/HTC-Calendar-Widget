package com.egkonovalov.htcsenseclock;

/**
 * Maps New Desire's WMO weather code to the original HTC clock widget's M10 v2
 * s_XX scene. These are the exact assets loaded by WeatherView.setTodayImage().
 */
public final class WmoToHtcWeatherScene {
    private WmoToHtcWeatherScene() {}

    /** Returns the HTC weather condition scene ID (1..44). */
    public static int sceneId(int wmoCode, boolean night) {
        return NewDesireWeatherIconMap.iconId(wmoCode, night);
    }

    /** Exact same-release HTC M10 v14 asset basename. */
    public static String assetName(int wmoCode, boolean night) {
        return String.format(java.util.Locale.ROOT, "s_%02d.m10",
                sceneId(wmoCode, night));
    }

    /** Full asset path within the APK's assets directory. */
    public static String assetPath(int wmoCode, boolean night) {
        return "htc_m10_weather_clock/" + assetName(wmoCode, night) + ".json";
    }

    /** Timeline control name used by the original widget when timeline support is enabled. */
    public static String timelineName(int wmoCode, boolean night) {
        return String.format(java.util.Locale.ROOT, "timeline.s_%02d",
                sceneId(wmoCode, night));
    }

    /** Original condition-scene entry marker. */
    public static String entryMarker() {
        return "In";
    }
}
