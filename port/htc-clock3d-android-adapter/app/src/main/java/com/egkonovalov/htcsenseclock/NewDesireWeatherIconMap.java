package com.egkonovalov.htcsenseclock;

/**
 * Exact WMO weather-code to New Desire icon-id mapping recovered from
 * New Desire Launcher 0.1.23 (decompiled defpackage.ir3.g).
 *
 * These values are AccuWeather condition IDs. The same IDs select the matching
 * weather_m_XX M10 v14 scene and common_m_weather_XX image in the clock widget.
 */
public final class NewDesireWeatherIconMap {
    private NewDesireWeatherIconMap() {}

    public static String sceneAssetName(int wmoCode,boolean night) {
        return String.format(java.util.Locale.ROOT,"weather_m_%02d.m10",iconId(wmoCode,night));
    }

    public static int iconId(int wmoCode, boolean night) {
        switch (wmoCode) {
            case 0: return night ? 33 : 1;
            case 1: return night ? 34 : 2;
            case 2: return night ? 35 : 3;
            case 3: return night ? 38 : 7;
            case 45:
            case 48: return night ? 37 : 11;
            case 51:
            case 53:
            case 55:
            case 80:
            case 81:
            case 82: return night ? 39 : 12;
            case 56:
            case 57:
            case 66:
            case 67: return 26;
            case 61:
            case 63:
            case 65: return night ? 40 : 18;
            case 71:
            case 73:
            case 75: return night ? 44 : 22;
            case 77: return night ? 43 : 19;
            case 85:
            case 86: return night ? 43 : 20;
            case 95: return night ? 41 : 15;
            case 96:
            case 99: return night ? 42 : 16;
            default: return night ? 38 : 7;
        }
    }
}
