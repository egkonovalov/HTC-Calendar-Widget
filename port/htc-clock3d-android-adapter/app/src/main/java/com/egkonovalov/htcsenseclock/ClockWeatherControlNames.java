package com.egkonovalov.htcsenseclock;

/**
 * Exact control IDs recovered from clock_weather_half.m10 and
 * clock_weather_small.m10 (M10 v14). Do not substitute the older
 * unsuffixed names used by the legacy HTC Java helper.
 */
public final class ClockWeatherControlNames {
    public static final String CLOCK_HITBOX = "button.clock.hitb";
    public static final String WEATHER_HITBOX = "button.weather.hitb";
    public static final String TILT_TIMELINE = "timeline.tiltan";
    public static final String MINUTE_FLIP_TIMELINE = "timeline.flip_minu";
    public static final String MINUTE_FLIP_ANIMATION = "timeline.tile_flip_anim_minu";
    public static final String HOUR_FLIP_TIMELINE = "timeline.flip_ho";
    public static final String HOUR_FLIP_ANIMATION = "timeline.tile_flip_anim_ho";
    public static final String WEATHER_TYPE_PARENT = "Clock_weather_type";
    public static final String INFO_TIMELINE = "timeline.info";
    public static final String WEATHER_TYPE_TIMELINE = "timeline.weather_type";
    public static final String FORECAST_CONTAINER = "scenecontainer.forecast_weather_sta";

    public final String infoLabel;
    public final String cityName;
    public final String condition;
    public final String noWeather;
    public final String date;
    public final String currentTemperature;
    public final String highIndicator;
    /** Exact M10 source offset; the timeline name is duplicated across orientations. */
    public final String weatherTypeTimelineOffset;

    private ClockWeatherControlNames(String suffix) {
        infoLabel = "textlabel.info" + suffix;
        cityName = "textlabel.weatherclock_cityname" + suffix;
        condition = "textlabel.weatherclock_weather" + suffix;
        noWeather = "textlabel.weatherclock_noweather" + suffix;
        date = "textlabel.weatherclock_date" + suffix;
        currentTemperature = "textlabel.weatherclock_todaytemp" + suffix;
        highIndicator = "textlabel.weatherclock_H" + suffix;
        weatherTypeTimelineOffset = "_l".equals(suffix) ? "0x52348" : "0x599f4";
    }

    public static ClockWeatherControlNames forOrientation(boolean landscape) {
        return new ClockWeatherControlNames(landscape ? "_l" : "_p");
    }
}
