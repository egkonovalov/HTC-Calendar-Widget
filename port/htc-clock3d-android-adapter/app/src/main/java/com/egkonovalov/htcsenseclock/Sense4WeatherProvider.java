package com.egkonovalov.htcsenseclock;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationManager;
import android.os.Handler;
import android.os.Looper;
import android.os.Build;
import android.os.CancellationSignal;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Embedded Sense4 weather source of truth shared by the HTC app screen and widget. */
public final class Sense4WeatherProvider {
    public interface Callback { void onWeather(WeatherSnapshot snapshot); }
    private static final String PREFS="weather", JSON="forecast_json", CITY="current_city",
            UPDATED="forecast_updated";
    private static final int DEFAULT_INTERVAL_MINUTES=20;
    private static final ExecutorService EXECUTOR=Executors.newSingleThreadExecutor();
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static boolean inFlight;
    private Sense4WeatherProvider() {}

    public static Sense4Forecast cachedForecast(Context context) {
        SharedPreferences p=context.getApplicationContext().getSharedPreferences(PREFS,Context.MODE_PRIVATE);
        String json=p.getString(JSON,null);
        return json==null?null:Sense4Forecast.parse(json,p.getLong(UPDATED,0L));
    }
    public static WeatherSnapshot cached(Context context) {
        Sense4Forecast f=cachedForecast(context);
        return f==null?WeatherSnapshot.unavailable():snapshot(context,f);
    }
    public static int updateIntervalMinutes(Context context) {
        int v=context.getApplicationContext().getSharedPreferences("weather_settings",0)
                .getInt("update_minutes",DEFAULT_INTERVAL_MINUTES);
        return normalizeUpdateIntervalMinutes(v);
    }
    static int normalizeUpdateIntervalMinutes(int value) {
        return value>0?Math.min(value,1440):DEFAULT_INTERVAL_MINUTES;
    }
    public static boolean updateOnOpen(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS,0).getBoolean("update_on_open",true);
    }
    public static void refreshOnOpen(Context context,Callback callback) {
        if(updateOnOpen(context)) refreshNow(context,callback); else refreshIfStale(context,callback);
    }
    public static void refreshIfStale(Context context,Callback callback) {
        Context app=context.getApplicationContext();
        SharedPreferences p=app.getSharedPreferences(PREFS,0);
        long freshness=updateIntervalMinutes(app)*60_000L;
        if(System.currentTimeMillis()-p.getLong(UPDATED,0L)<freshness) return;
        refreshNow(app,callback);
    }
    public static synchronized void refreshNow(Context context,Callback callback) {
        final Context app=context.getApplicationContext();
        if(inFlight)return;
        if(app.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED
                &&app.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED)return;
        inFlight=true;
        EXECUTOR.execute(() -> {
            WeatherSnapshot result=null;
            try {
                Location l=lastLocation(app);
                if(l==null)throw new IllegalStateException("No location fix");
                String url=String.format(Locale.US,
                    "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f",l.getLatitude(),l.getLongitude())
                    +"&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m,wind_direction_10m,visibility,is_day"
                    +"&hourly=temperature_2m,weather_code,precipitation_probability,is_day"
                    +"&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,precipitation_probability_max"
                    +"&timezone=auto&forecast_days=6";
                HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
                c.setConnectTimeout(15000); c.setReadTimeout(20000);
                c.setRequestProperty("User-Agent","Sense4Weather/1.0 (Android)");
                try {
                    int status=c.getResponseCode();
                    if(status!=200)throw new java.io.IOException("Open-Meteo HTTP "+status);
                    try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()) {
                        byte[] buf=new byte[8192]; int n;
                        while((n=in.read(buf))>0)out.write(buf,0,n);
                        String json=out.toString(StandardCharsets.UTF_8.name());
                        Sense4Forecast f=Sense4Forecast.parse(json,System.currentTimeMillis());
                        if(f==null)throw new java.io.IOException("Invalid Sense4 forecast JSON");
                        String city=placeName(app,l);
                        app.getSharedPreferences(PREFS,0).edit().putString(JSON,json)
                                .putString(CITY,city).putLong(UPDATED,System.currentTimeMillis()).apply();
                        result=snapshot(app,f);
                    }
                } finally { c.disconnect(); }
            } catch(Exception ignored) {
                // Keep the last valid Sense4 cache; a later open/widget refresh may retry.
            }
            final WeatherSnapshot delivered=result;
            synchronized(Sense4WeatherProvider.class){inFlight=false;}
            if(callback!=null&&delivered!=null)MAIN.post(() -> callback.onWeather(delivered));
        });
    }
    public static String city(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS,0)
                .getString(CITY,context.getString(R.string.my_location));
    }
    private static Location lastLocation(Context c) {
        LocationManager lm=(LocationManager)c.getSystemService(Context.LOCATION_SERVICE);
        if(lm==null)return null;
        if(Build.VERSION.SDK_INT>=30) {
            String provider=LocationManager.NETWORK_PROVIDER;
            if(Build.VERSION.SDK_INT>=31) {
                try { if(lm.hasProvider("fused"))provider="fused"; }
                catch(RuntimeException ignored) {}
            }
            final Location[] fix=new Location[1];
            final CountDownLatch done=new CountDownLatch(1);
            CancellationSignal cancel=new CancellationSignal();
            try {
                lm.getCurrentLocation(provider,cancel,c.getMainExecutor(),location -> {
                    fix[0]=location; done.countDown();
                });
                if(!done.await(10,TimeUnit.SECONDS))cancel.cancel();
            } catch(IllegalArgumentException|InterruptedException|SecurityException ignored) {
                cancel.cancel();
                if(Thread.currentThread().isInterrupted())Thread.currentThread().interrupt();
            }
            if(fix[0]!=null)return fix[0];
        }
        Location best=null;
        for(String p:lm.getProviders(true)) {
            try {
                Location x=lm.getLastKnownLocation(p);
                if(x!=null&&(best==null||x.getTime()>best.getTime()))best=x;
            } catch(SecurityException|IllegalArgumentException ignored) {}
        }
        return best;
    }
    private static String placeName(Context c,Location l) {
        try {
            if(Geocoder.isPresent()) {
                List<Address> a=new Geocoder(c,Locale.getDefault()).getFromLocation(l.getLatitude(),l.getLongitude(),1);
                if(a!=null&&!a.isEmpty()) {
                    Address x=a.get(0);
                    String n=x.getLocality();
                    if(n==null||n.isEmpty())n=x.getSubAdminArea();
                    if(n==null||n.isEmpty())n=x.getAdminArea();
                    if(n!=null&&!n.isEmpty())return n;
                }
            }
        } catch(Exception ignored) {}
        return c.getString(R.string.my_location);
    }
    private static WeatherSnapshot snapshot(Context c,Sense4Forecast f) {
        int icon=Sense4HtcWeatherSceneMap.iconId(f.wmo,f.day);
        boolean fahrenheit=c.getSharedPreferences("weather_settings",0).getBoolean("fahrenheit",false);
        int t=round(f.temperature), i=f.todayIndex();
        String temp=degree(t,fahrenheit), high=i<f.highs.length?degree(round(f.highs[i]),fahrenheit):"—°";
        String low=i<f.lows.length?degree(round(f.lows[i]),fahrenheit):"—°";
        return new WeatherSnapshot(city(c),temp,condition(c,f.wmo,f.day),high,low,f.wmo,icon,!f.day);
    }
    static int round(double v){return Double.isNaN(v)?0:(int)Math.round(v);}
    static String degree(double c,boolean f){return Double.isNaN(c)?"—°":Math.round(f?(9.0*c/5.0)+32.0:c)+"°";}
    public static String condition(Context c,int wmo,boolean day) {
        switch(wmo) {
            case 0:return day?"Ясно":"Ясная ночь";
            case 1:return day?"Преимущественно ясно":"Преимущественно ясно";
            case 2:return day?"Переменная облачность":"Переменная облачность";
            case 3:return "Пасмурно";
            case 45:case 48:return "Туман";
            case 51:return "Слабая морось";
            case 53:return "Морось";
            case 55:return "Сильная морось";
            case 56:case 57:return "Переохлаждённая морось";
            case 61:return "Небольшой дождь";
            case 63:return "Дождь";
            case 65:return "Сильный дождь";
            case 66:case 67:return "Ледяной дождь";
            case 71:return "Небольшой снег";
            case 73:return "Снег";
            case 75:return "Сильный снег";
            case 77:return "Снежная крупа";
            case 80:return "Небольшие ливни";
            case 81:return "Ливни";
            case 82:return "Сильные ливни";
            case 85:return "Небольшой снегопад";
            case 86:return "Сильный снегопад";
            case 95:return "Гроза";
            case 96:case 99:return "Гроза с градом";
            default:return "Нет данных";
        }
    }
}
