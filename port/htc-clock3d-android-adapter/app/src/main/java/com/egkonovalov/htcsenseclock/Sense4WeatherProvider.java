package com.egkonovalov.htcsenseclock;

import android.content.Context;

/**
 * Thin adapter over the original Sense4 Store. It deliberately contains no
 * independent forecast cache or network client: the Sense4 app owns weather data.
 */
public final class Sense4WeatherProvider {
    public interface Callback { void onWeather(WeatherSnapshot snapshot); }
    private static final int REFRESH_MINUTES = 20;
    private Sense4WeatherProvider() {}

    public static Sense4Forecast cachedForecast(Context context) {
        io.github.neptaligonzalez7.weather4.Sense4WidgetBridge.ForecastData data =
                io.github.neptaligonzalez7.weather4.Sense4WidgetBridge.forecast(context);
        return data == null ? null : Sense4Forecast.parse(data.json, data.fetchedAt);
    }

    public static WeatherSnapshot cached(Context context) {
        WeatherSnapshot snapshot =
                io.github.neptaligonzalez7.weather4.Sense4WidgetBridge.cached(context);
        return snapshot == null ? WeatherSnapshot.unavailable() : snapshot;
    }

    public static int updateIntervalMinutes(Context context) {
        return REFRESH_MINUTES;
    }

    public static boolean updateOnOpen(Context context) {
        return io.github.neptaligonzalez7.weather4.Sense4WidgetBridge.updateOnOpen(context);
    }

    public static void refreshOnOpen(Context context, Callback callback) {
        if (updateOnOpen(context)) refreshNow(context, callback);
        else refreshIfStale(context, callback);
    }

    public static void refreshIfStale(Context context, Callback callback) {
        Sense4Forecast forecast = cachedForecast(context);
        if (forecast == null || System.currentTimeMillis() - forecast.fetchedAt
                >= REFRESH_MINUTES * 60_000L) {
            refreshNow(context, callback);
        }
    }

    public static void refreshNow(Context context, Callback callback) {
        io.github.neptaligonzalez7.weather4.Sense4WidgetBridge.requestRefresh(context);
        if (callback != null) {
            WeatherSnapshot current = cached(context);
            callback.onWeather(current);
        }
    }

    public static String city(Context context) {
        return io.github.neptaligonzalez7.weather4.Sense4WidgetBridge.city(context);
    }
}
