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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** New Desire 0.1.23 weather pipeline: last-known location and Open-Meteo forecast JSON. */
public final class NewDesireWeatherProvider {
    public interface Callback { void onWeather(WeatherSnapshot snapshot); }
    private static final String PREFS="new_desire_weather";
    private static final String KEY_CITY="city", KEY_TEMP="temp", KEY_CONDITION="condition",
            KEY_HIGH="high", KEY_LOW="low", KEY_WMO="wmo", KEY_ICON="icon", KEY_NIGHT="night",
            KEY_UPDATED="updated", KEY_ATTEMPT="attempt";
    private static final ExecutorService EXECUTOR=Executors.newSingleThreadExecutor();
    private NewDesireWeatherProvider() {}

    public static WeatherSnapshot cached(Context context) {
        SharedPreferences p=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE);
        if (!p.contains(KEY_TEMP)) return WeatherSnapshot.unavailable();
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
        if(now-p.getLong(KEY_UPDATED,0L)<30L*60L*1000L) return;
        if(now-p.getLong(KEY_ATTEMPT,0L)<15L*60L*1000L) return;
        p.edit().putLong(KEY_ATTEMPT,now).apply();
        EXECUTOR.execute(() -> {
            WeatherSnapshot snapshot;
            try { snapshot=load(app); }
            catch(Exception failure) { snapshot=cached(app); }
            if(callback!=null) callback.onWeather(snapshot);
        });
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
            boolean night=isNight(current,daily);
            int icon=NewDesireWeatherIconMap.iconId(wmo,night);
            String temp=rounded(current.optDouble("temperature_2m",Double.NaN));
            JSONArray highs=daily.optJSONArray("temperature_2m_max");
            JSONArray lows=daily.optJSONArray("temperature_2m_min");
            String high=highs==null||highs.length()==0?"—":rounded(highs.optDouble(0,Double.NaN));
            String low=lows==null||lows.length()==0?"—":rounded(lows.optDouble(0,Double.NaN));
            WeatherSnapshot snapshot=new WeatherSnapshot(city,temp,conditionText(wmo),high,low,wmo,icon,night);
            context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit()
                    .putString(KEY_CITY,snapshot.city).putString(KEY_TEMP,snapshot.temperature)
                    .putString(KEY_CONDITION,snapshot.condition).putString(KEY_HIGH,snapshot.high)
                    .putString(KEY_LOW,snapshot.low).putInt(KEY_WMO,wmo).putInt(KEY_ICON,icon)
                    .putBoolean(KEY_NIGHT,night).putLong(KEY_UPDATED,System.currentTimeMillis()).apply();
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
        for(String provider:manager.getAllProviders()) {
            try {
                Location candidate=manager.getLastKnownLocation(provider);
                if(candidate!=null&&(best==null||candidate.getTime()>best.getTime()))best=candidate;
            } catch(SecurityException ignored) {}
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

    private static boolean isNight(JSONObject current,JSONObject daily) {
        JSONArray sunrise=daily.optJSONArray("sunrise"), sunset=daily.optJSONArray("sunset");
        String now=current.optString("time","");
        if(sunrise!=null&&sunset!=null&&sunrise.length()>0&&sunset.length()>0) {
            String rise=sunrise.optString(0,""), set=sunset.optString(0,"");
            if(now.length()>=16&&rise.length()>=16&&set.length()>=16) {
                String clock=now.substring(11,16);
                return clock.compareTo(rise.substring(11,16))<0||clock.compareTo(set.substring(11,16))>=0;
            }
        }
        int hour=java.time.LocalTime.now().getHour();
        return hour<6||hour>=20;
    }

    private static String rounded(double value) {
        return Double.isFinite(value)?String.valueOf(Math.round(value))+"°":"—°";
    }

    static String conditionText(int code) {
        switch(code) {
            case 0:return "Ясно"; case 1:return "Преимущественно ясно";
            case 2:return "Переменная облачность"; case 3:return "Облачно";
            case 45:case 48:return "Туман";
            case 51:case 53:case 55:return "Морось";
            case 56:case 57:return "Ледяная морось";
            case 61:return "Небольшой дождь"; case 63:return "Дождь"; case 65:return "Сильный дождь";
            case 66:case 67:return "Ледяной дождь";
            case 71:return "Небольшой снег"; case 73:return "Снег"; case 75:return "Сильный снег";
            case 77:return "Снежные зёрна";
            case 80:return "Ливень"; case 81:return "Сильный ливень"; case 82:return "Очень сильный ливень";
            case 85:case 86:return "Снегопад"; case 95:return "Гроза";
            case 96:case 99:return "Гроза с градом"; default:return "Облачность";
        }
    }
}
