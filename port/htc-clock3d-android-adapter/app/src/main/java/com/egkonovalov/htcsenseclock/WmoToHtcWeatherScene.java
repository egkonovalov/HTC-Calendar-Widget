package com.egkonovalov.htcsenseclock;

/**
 * Maps New Desire's WMO weather code to the matching same-release HTC M10 v14
 * weather_m_XX scene. The clock widget's parent control is explicitly named
 * forecast_weather_sta; each weather_m scene contains its medium-size condition
 * icon and its loading-state timeline.
 */
public final class WmoToHtcWeatherScene {
    private WmoToHtcWeatherScene() {}

    /** Returns the HTC weather condition scene ID (1..44). */
    public static int sceneId(int wmoCode, boolean night) {
        return NewDesireWeatherIconMap.iconId(wmoCode, night);
    }

    /** Exact same-release HTC M10 v14 asset basename. */
    public static String assetName(int wmoCode, boolean night) {
        return String.format(java.util.Locale.ROOT, "weather_m_%02d.m10",
                sceneId(wmoCode, night));
    }

    /** Full asset path within the APK's assets directory. */
    public static String assetPath(int wmoCode, boolean night) {
        return "htc_m10_weather/" + assetName(wmoCode, night) + ".json";
    }

    /** Timeline control name used by the original widget when timeline support is enabled. */
    public static String timelineName(int wmoCode, boolean night) {
        return String.format(java.util.Locale.ROOT, "weather_m_%02d",
                sceneId(wmoCode, night));
    }

    /** Original condition-scene entry marker. */
    public static String entryMarker() {
        return "In";
    }
}
