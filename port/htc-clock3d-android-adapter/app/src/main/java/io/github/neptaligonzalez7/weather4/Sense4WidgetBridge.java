package io.github.neptaligonzalez7.weather4;

import android.content.Context;
import android.app.AppWidgetManager;
import android.content.ComponentName;
import com.egkonovalov.htcsenseclock.R;

import com.egkonovalov.htcsenseclock.HtcSenseClockWidgetProvider;
import com.egkonovalov.htcsenseclock.Sense4HtcWeatherSceneMap;
import com.egkonovalov.htcsenseclock.WeatherSnapshot;

import java.util.List;

/** Public bridge that exposes the original Sense4 Store to the HTC clock widget. */
public final class Sense4WidgetBridge {
    private Sense4WidgetBridge() {}

    public static final class ForecastData {
        public final String json;
        public final long fetchedAt;
        ForecastData(String json, long fetchedAt) {
            this.json = json;
            this.fetchedAt = fetchedAt;
        }
    }

    private static City selectedCity(Store store) {
        List<City> cities = store.cities();
        if (cities.isEmpty()) return null;
        int index = store.prefs.getInt("index", 0);
        index = Math.max(0, Math.min(index, cities.size() - 1));
        return cities.get(index);
    }

    public static ForecastData forecast(Context context) {
        Store store = new Store(context);
        City city = selectedCity(store);
        if (city == null) return null;
        Forecast forecast = store.cached(city);
        return forecast == null ? null : new ForecastData(forecast.json, forecast.fetchedAt);
    }

    public static WeatherSnapshot cached(Context context) {
        Store store = new Store(context);
        City city = selectedCity(store);
        if (city == null) return null;
        Forecast f = store.cached(city);
        if (f == null) return null;
        boolean fahrenheit = store.fahrenheit();
        int today = f.today();
        String temperature = Units.round(f.temp, fahrenheit) + Units.unit(fahrenheit);
        String high = today < f.dMax.length ? Units.degrees(f.dMax[today], fahrenheit) : "—°";
        String low = today < f.dMin.length ? Units.degrees(f.dMin[today], fahrenheit) : "—°";
        String condition = Conditions.describe(context, f.wmo, f.day);
        int icon = Sense4HtcWeatherSceneMap.iconId(f.wmo, f.day);
        return new WeatherSnapshot(city.name, temperature, condition, high, low,
                f.wmo, icon, !f.day);
    }

    public static String city(Context context) {
        Store store = new Store(context);
        City city = selectedCity(store);
        return city == null ? context.getString(R.string.addcity_empty) : city.name;
    }

    public static boolean updateOnOpen(Context context) {
        return new Store(context).updateOnOpen();
    }

    public static void requestRefresh(Context context) {
        WeatherWidgets.refreshSoon(context.getApplicationContext());
    }

    /** Refresh HTC after the original Sense4 cache or city selection changes. */
    public static void updateHtcWidget(Context context) {
        HtcSenseClockWidgetProvider.refreshFromSense4(context.getApplicationContext());
    }
}
