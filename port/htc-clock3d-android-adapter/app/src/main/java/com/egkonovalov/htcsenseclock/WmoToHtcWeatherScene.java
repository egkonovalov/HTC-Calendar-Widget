package com.egkonovalov.htcsenseclock;

/**
 * Converts Open-Meteo WMO codes to the original HTC weather scene IDs.
 *
 * The mapping logic is recovered from New Desire 0.1.23 (ir3.g). Its output
 * IDs use the AccuWeather icon numbering scheme. The HTC resource archive
 * contains matching assets named weather_m_XX.m10 for every ID emitted here.
 */
public final class WmoToHtcWeatherScene {
    private WmoToHtcWeatherScene() {}

    /** Returns the HTC weather_m_XX scene ID (1..44), not a New Desire drawable. */
    public static int sceneId(int wmoCode, boolean night) {
        return NewDesireWeatherIconMap.iconId(wmoCode, night);
    }

    /** Stable asset basename for the recovered HTC scene ID. */
    public static String assetName(int wmoCode, boolean night) {
        return String.format(java.util.Locale.ROOT, "weather_m_%02d.m10",
                sceneId(wmoCode, night));
    }
}
