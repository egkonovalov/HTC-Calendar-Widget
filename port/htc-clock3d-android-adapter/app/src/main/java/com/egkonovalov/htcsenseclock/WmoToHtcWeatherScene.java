package com.egkonovalov.htcsenseclock;

/**
 * Maps New Desire's Open-Meteo WMO weather code to the same-release HTC M10 v14
 * weather condition scenes extracted from com.htc.widget3d.weather.
 *
 * The 44 weather_m_XX scenes share the M10 v14 format with clock_weather_half.m10
 * and are rendered inside the matching v14 forecast-weather scene container.
 */
public final class WmoToHtcWeatherScene {
    private WmoToHtcWeatherScene() {}

    /** Returns the HTC weather condition scene ID (1..44). */
    public static int sceneId(int wmoCode, boolean night) {
        return NewDesireWeatherIconMap.iconId(wmoCode, night);
    }

    /** Exact HTC asset basename used by WeatherView: Port/s_XX.m10. */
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
