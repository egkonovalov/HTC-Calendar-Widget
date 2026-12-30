package com.egkonovalov.htcsenseclock;

/**
 * Maps New Desire's Open-Meteo WMO weather code to the original animated HTC
 * s_XX condition scenes from HtcWeather3DWidget. These M10 v2 scenes contain the
 * layered weather effects and In/Rest/Out timeline; same-release weather_m_XX
 * M10 v14 files are static forecast/loading thumbnails, not animation scenes.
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
