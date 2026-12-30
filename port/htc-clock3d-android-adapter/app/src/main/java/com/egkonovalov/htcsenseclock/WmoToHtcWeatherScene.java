package com.egkonovalov.htcsenseclock;

/**
 * Maps New Desire's Open-Meteo WMO weather code to the HTC weather scene
 * embedded in the legacy M10 v2 HtcWeather3DWidget assets. These condition scenes
 * are separate from the newer M10 v14 clock/weather parent scenes; cross-version
 * scene-container compatibility must be verified before runtime integration.
 *
 * WeatherView in the original HTC APK constructs Port/s_XX.m10, resolves
 * timeline.s_XX, and starts its "In" marker. These are not weather_m_XX files.
 */
public final class WmoToHtcWeatherScene {
    private WmoToHtcWeatherScene() {}

    /** Returns the HTC weather condition scene ID (1..44). */
    public static int sceneId(int wmoCode, boolean night) {
        return NewDesireWeatherIconMap.iconId(wmoCode, night);
    }

    /** Exact HTC asset basename used by WeatherView: Port/s_XX.m10. */
    public static String assetName(int wmoCode, boolean night) {
        return String.format(java.util.Locale.ROOT, "s_%02d.m10",
                sceneId(wmoCode, night));
    }

    /** Full asset path within the APK's assets directory. */
    public static String assetPath(int wmoCode, boolean night) {
        return "Port/" + assetName(wmoCode, night);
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
