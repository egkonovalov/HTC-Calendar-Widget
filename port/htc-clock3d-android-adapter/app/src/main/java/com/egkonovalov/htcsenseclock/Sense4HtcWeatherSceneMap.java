package com.egkonovalov.htcsenseclock;

/** Sense4 Weather Conditions.accu mapping adapted to the original HTC M10 weather scenes. */
public final class Sense4HtcWeatherSceneMap {
    private Sense4HtcWeatherSceneMap() {}
    public static int iconId(int wmo,boolean day) {
        switch(wmo) {
            case 0:return day?1:33;
            case 1:return day?2:34;
            case 2:return day?3:35;
            case 3:return day?7:38;
            case 45:case 48:return 11;
            case 51:case 53:case 55:case 61:return day?12:39;
            case 56:case 57:case 66:case 67:return 26;
            case 63:case 65:return day?18:40;
            case 71:return day?19:43;
            case 73:case 75:case 77:return day?22:44;
            case 80:return day?14:39;
            case 81:case 82:return day?12:40;
            case 85:return day?21:43;
            case 86:return day?22:44;
            case 95:return day?15:41;
            case 96:case 99:return day?16:42;
            default:return day?1:33;
        }
    }
    public static String sceneAssetName(int wmo,boolean day) {
        return String.format(java.util.Locale.ROOT,"weather_m_%02d.m10",iconId(wmo,day));
    }
}
