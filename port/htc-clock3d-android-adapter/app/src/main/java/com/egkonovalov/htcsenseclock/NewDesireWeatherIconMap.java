package com.egkonovalov.htcsenseclock;

/**
 * Exact WMO weather-code to New Desire icon-id mapping recovered from
 * New Desire Launcher 0.1.23 (decompiled defpackage.ir3.g).
 *
 * These values are AccuWeather condition IDs (1..54). The original HTC
 * StateResources/WeatherView consumes the same numeric condition IDs, while
 * its M10 condition-scene filenames are s_XX.m10 (not weather_m_XX.m10).
 */
public final class NewDesireWeatherIconMap {
    private NewDesireWeatherIconMap() {}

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
