package com.egkonovalov.htcsenseclock;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** New Desire 0.1.23 weather pipeline: last-known location and Open-Meteo forecast JSON. */
public final class NewDesireWeatherProvider {
    public interface Callback { void onWeather(WeatherSnapshot snapshot); }
    static final int DEFAULT_UPDATE_INTERVAL_MINUTES=20;
    private static final String PREFS="new_desire_weather";
    private static final String KEY_CITY="city", KEY_TEMP="temp", KEY_CONDITION="condition",
            KEY_HIGH="high", KEY_LOW="low", KEY_WMO="wmo", KEY_ICON="icon", KEY_NIGHT="night",
            KEY_UPDATED="updated",
            KEY_TEMP_C="temp_c",KEY_HIGH_C="high_c",KEY_LOW_C="low_c";
    private static final ExecutorService EXECUTOR=Executors.newSingleThreadExecutor();
    private static boolean requestInFlight;
    private NewDesireWeatherProvider() {}

    public static WeatherSnapshot cached(Context context) {
        SharedPreferences p=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE);
        if (!p.contains(KEY_TEMP_C) && !p.contains(KEY_TEMP)) return WeatherSnapshot.unavailable();
        if(p.contains(KEY_TEMP_C)) {
            boolean fahrenheit=context.getSharedPreferences("weather_settings",Context.MODE_PRIVATE)
                    .getBoolean("fahrenheit",false);
            Integer high=p.contains(KEY_HIGH_C)?p.getInt(KEY_HIGH_C,Integer.MIN_VALUE):null;
            Integer low=p.contains(KEY_LOW_C)?p.getInt(KEY_LOW_C,Integer.MIN_VALUE):null;
            if(high!=null&&high==Integer.MIN_VALUE)high=null;
            if(low!=null&&low==Integer.MIN_VALUE)low=null;
            return new WeatherSnapshot(p.getString(KEY_CITY,"—"),
                    formatTemperature(p.getInt(KEY_TEMP_C,0),fahrenheit),
                    p.getString(KEY_CONDITION,"—"),formatTemperature(high,fahrenheit),
                    formatTemperature(low,fahrenheit),p.getInt(KEY_WMO,-1),
                    p.getInt(KEY_ICON,0),p.getBoolean(KEY_NIGHT,false));
        }
        return new WeatherSnapshot(p.getString(KEY_CITY,"—"),p.getString(KEY_TEMP,"—°"),
                p.getString(KEY_CONDITION,"—"),p.getString(KEY_HIGH,"—"),
                p.getString(KEY_LOW,"—"),p.getInt(KEY_WMO,-1),p.getInt(KEY_ICON,0),
                p.getBoolean(KEY_NIGHT,false));
    }

    public static synchronized void refreshIfStale(Context context, Callback callback) {
        Context app=context.getApplicationContext();
        SharedPreferences p=app.getSharedPreferences(PREFS,Context.MODE_PRIVATE);
        if(app.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED
                &&app.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED)
            return;
        long now=System.currentTimeMillis();
        int updateMinutes=updateIntervalMinutes(app.getSharedPreferences(
                "weather_settings",Context.MODE_PRIVATE).getInt("update_minutes",DEFAULT_UPDATE_INTERVAL_MINUTES));
        if(now-p.getLong(KEY_UPDATED,0L)<updateMinutes*60L*1000L || requestInFlight) return;
        requestInFlight=true;
        EXECUTOR.execute(() -> {
            final WeatherSnapshot snapshot;
            try { snapshot=load(app); }
            catch(Exception failure) { synchronized(NewDesireWeatherProvider.class) { requestInFlight=false; } return; }
            synchronized(NewDesireWeatherProvider.class) { requestInFlight=false; }
            if(callback!=null) callback.onWeather(snapshot);
        });
    }

    /** Uses the configured refresh cadence; no artificial one-hour minimum or retry cooldown. */
    static int updateIntervalMinutes(int value) {
        return value > 0 ? Math.min(value, 1440) : DEFAULT_UPDATE_INTERVAL_MINUTES;
    }

    private static WeatherSnapshot load(Context context) throws Exception {
        Location location=lastLocation(context);
        if(location==null) throw new IllegalStateException("Location permission or fix unavailable");
        String city=resolveCity(context,location);
        String query="https://api.open-meteo.com/v1/forecast?latitude="+location.getLatitude()
                +"&longitude="+location.getLongitude()
                +"&current=temperature_2m,weather_code,apparent_temperature,relative_humidity_2m,wind_speed_10m,visibility"
                +"&hourly=temperature_2m,weather_code,is_day"
                +"&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset"
                +"&forecast_days=5&timezone=auto";
        HttpURLConnection connection=(HttpURLConnection)new URL(query).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(8000);
        connection.setReadTimeout(8000);
        connection.setRequestProperty("Accept","application/json");
        try {
            int status=connection.getResponseCode();
            if(status<200||status>=300) throw new java.io.IOException("Open-Meteo HTTP "+status);
            StringBuilder body=new StringBuilder();
            try(InputStream in=connection.getInputStream();
                BufferedReader reader=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8))) {
                String line; while((line=reader.readLine())!=null) body.append(line);
            }
            JSONObject root=new JSONObject(body.toString());
            JSONObject current=root.getJSONObject("current");
            JSONObject daily=root.getJSONObject("daily");
            int wmo=current.optInt("weather_code",-1);
            boolean night=isNight(root,daily);
            int icon=NewDesireWeatherIconMap.iconId(wmo,night);
            Integer tempC=roundedInteger(current.optDouble("temperature_2m",Double.NaN));
            JSONArray highs=daily.optJSONArray("temperature_2m_max");
            JSONArray lows=daily.optJSONArray("temperature_2m_min");
            Integer highC=highs==null||highs.length()==0?null:roundedInteger(highs.optDouble(0,Double.NaN));
            Integer lowC=lows==null||lows.length()==0?null:roundedInteger(lows.optDouble(0,Double.NaN));
            boolean fahrenheit=context.getSharedPreferences("weather_settings",Context.MODE_PRIVATE)
                    .getBoolean("fahrenheit",false);
            String temp=formatTemperature(tempC,fahrenheit);
            String high=formatTemperature(highC,fahrenheit);
            String low=formatTemperature(lowC,fahrenheit);
            WeatherSnapshot snapshot=new WeatherSnapshot(city,temp,NewDesireWeatherConditionText.forIcon(context.getAssets(),icon,Locale.getDefault()),high,low,wmo,icon,night);
            SharedPreferences cache=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE);
            SharedPreferences.Editor editor=cache.edit()
                    .putString(KEY_CITY,snapshot.city).putString(KEY_TEMP,snapshot.temperature)
                    .putString(KEY_CONDITION,snapshot.condition).putString(KEY_HIGH,snapshot.high)
                    .putString(KEY_LOW,snapshot.low).putInt(KEY_WMO,wmo).putInt(KEY_ICON,icon)
                    .putBoolean(KEY_NIGHT,night).putLong(KEY_UPDATED,System.currentTimeMillis());
            if(tempC!=null)editor.putInt(KEY_TEMP_C,tempC);else editor.remove(KEY_TEMP_C);
            if(highC!=null)editor.putInt(KEY_HIGH_C,highC);else editor.remove(KEY_HIGH_C);
            if(lowC!=null)editor.putInt(KEY_LOW_C,lowC);else editor.remove(KEY_LOW_C);
            editor.apply();
            return snapshot;
        } finally { connection.disconnect(); }
    }

    private static Location lastLocation(Context context) {
        if(context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED
                &&context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED)
            return null;
        LocationManager manager=(LocationManager)context.getSystemService(Context.LOCATION_SERVICE);
        if(manager==null)return null;
        Location best=null;
        // New Desire 0.1.23 checks these providers in this exact set and
        // selects the newest fix rather than requesting a fresh location.
        String[] providers={LocationManager.NETWORK_PROVIDER,
                LocationManager.GPS_PROVIDER,LocationManager.PASSIVE_PROVIDER};
        for(String provider:providers) {
            try {
                Location candidate=manager.getLastKnownLocation(provider);
                if(candidate!=null&&(best==null||candidate.getTime()>best.getTime()))best=candidate;
            } catch(SecurityException | IllegalArgumentException ignored) {}
        }
        return best;
    }

    private static String resolveCity(Context context,Location location) {
        try {
            Geocoder geocoder=new Geocoder(context,Locale.getDefault());
            if(Geocoder.isPresent()) {
                List<Address> addresses=geocoder.getFromLocation(location.getLatitude(),location.getLongitude(),1);
                if(addresses!=null&&!addresses.isEmpty()) {
                    Address a=addresses.get(0);
                    String city=a.getLocality();
                    if(city==null||city.trim().isEmpty())city=a.getSubAdminArea();
                    if(city==null||city.trim().isEmpty())city=a.getAdminArea();
                    if(city!=null&&!city.trim().isEmpty())return city;
                }
            }
        } catch(Exception ignored) {}
        return context.getString(R.string.my_location);
    }

    private static boolean isNight(JSONObject root,JSONObject daily) {
        int offsetSeconds=root.optInt("utc_offset_seconds",0);
        LocalTime now=LocalDateTime.now(ZoneOffset.ofTotalSeconds(offsetSeconds)).toLocalTime();
        LocalTime sunrise=parseLocalTime(daily.optJSONArray("sunrise"));
        LocalTime sunset=parseLocalTime(daily.optJSONArray("sunset"));
        return isNightAt(now,sunrise,sunset);
    }

    private static LocalTime parseLocalTime(JSONArray values) {
        if(values==null||values.length()==0)return null;
        try {
            String value=values.getString(0);
            return LocalDateTime.parse(value).toLocalTime();
        } catch(Exception invalidTime) { return null; }
    }

    static boolean isNightAt(LocalTime now,LocalTime sunrise,LocalTime sunset) {
        if(sunrise!=null&&sunset!=null)
            return now.isBefore(sunrise)||!now.isBefore(sunset);
        int hour=now.getHour();
        return hour<6||hour>=20;
    }

    private static Integer roundedInteger(double value) {
        return Double.isFinite(value)?(int)Math.round(value):null;
    }

    /** Original New Desire jr3.d: round Celsius first, then convert to Fahrenheit. */
    static int displayTemperature(int celsius,boolean fahrenheit) {
        return fahrenheit?(int)Math.round(((double)celsius*9.0d/5.0d)+32.0d):celsius;
    }

    private static String formatTemperature(Integer celsius,boolean fahrenheit) {
        return celsius==null?"—°":formatTemperature(celsius.intValue(),fahrenheit);
    }

    private static String formatTemperature(int celsius,boolean fahrenheit) {
        return displayTemperature(celsius,fahrenheit)+"°";
    }


}
