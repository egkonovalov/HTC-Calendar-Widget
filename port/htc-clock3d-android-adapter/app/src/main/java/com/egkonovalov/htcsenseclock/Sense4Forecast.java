package com.egkonovalov.htcsenseclock;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Sense4 Weather forecast model: the same current/hourly/daily fields as Forecast.java. */
public final class Sense4Forecast {
    public final String rawJson,currentTime;
    public final long fetchedAt;
    public final double temperature,feelsLike,windKmh,visibilityM;
    public final int humidity,windDirection,wmo;
    public final boolean day;
    public final String[] dates,hourTimes,sunrise,sunset;
    public final double[] highs,lows,hourTemps;
    public final int[] dailyWmo,dailyPrecip,hourWmo,hourPrecip;
    public final boolean[] hourDay;

    private Sense4Forecast(String json,long fetchedAt) throws JSONException {
        rawJson=json; this.fetchedAt=fetchedAt;
        JSONObject root=new JSONObject(json), c=root.getJSONObject("current");
        currentTime=c.optString("time","");
        temperature=c.optDouble("temperature_2m",Double.NaN);
        feelsLike=c.optDouble("apparent_temperature",temperature);
        humidity=c.optInt("relative_humidity_2m",-1);
        windKmh=c.optDouble("wind_speed_10m",Double.NaN);
        windDirection=c.optInt("wind_direction_10m",0);
        visibilityM=c.optDouble("visibility",Double.NaN);
        wmo=c.optInt("weather_code",-1);
        day=c.optInt("is_day",1)==1;
        JSONObject d=root.getJSONObject("daily");
        dates=strings(d.optJSONArray("time"));
        dailyWmo=ints(d.optJSONArray("weather_code"),dates.length);
        highs=doubles(d.optJSONArray("temperature_2m_max"),dates.length);
        lows=doubles(d.optJSONArray("temperature_2m_min"),dates.length);
        sunrise=strings(d.optJSONArray("sunrise"));
        sunset=strings(d.optJSONArray("sunset"));
        dailyPrecip=ints(d.optJSONArray("precipitation_probability_max"),dates.length);
        JSONObject h=root.getJSONObject("hourly");
        hourTimes=strings(h.optJSONArray("time"));
        hourTemps=doubles(h.optJSONArray("temperature_2m"),hourTimes.length);
        hourWmo=ints(h.optJSONArray("weather_code"),hourTimes.length);
        hourPrecip=ints(h.optJSONArray("precipitation_probability"),hourTimes.length);
        int[] isDay=ints(h.optJSONArray("is_day"),hourTimes.length);
        hourDay=new boolean[hourTimes.length];
        for(int i=0;i<hourDay.length;i++) hourDay[i]=isDay[i]==1;
    }
    public static Sense4Forecast parse(String json,long fetchedAt) {
        try { return new Sense4Forecast(json,fetchedAt); }
        catch(RuntimeException|JSONException e) { return null; }
    }
    public int todayIndex() {
        String today=currentTime.length()>=10?currentTime.substring(0,10):currentTime;
        for(int i=0;i<dates.length;i++) if(today.equals(dates[i])) return i;
        return 0;
    }
    public int currentHourIndex() {
        String hour=currentTime.length()>=13?currentTime.substring(0,13):currentTime;
        for(int i=0;i<hourTimes.length;i++) if(hourTimes[i].startsWith(hour)) return i;
        return 0;
    }
    private static String[] strings(JSONArray a) {
        if(a==null)return new String[0];
        String[] out=new String[a.length()];
        for(int i=0;i<out.length;i++)out[i]=a.optString(i,"");
        return out;
    }
    private static double[] doubles(JSONArray a,int n) {
        double[] out=new double[n];
        for(int i=0;i<n;i++)out[i]=a==null||a.isNull(i)?Double.NaN:a.optDouble(i,Double.NaN);
        return out;
    }
    private static int[] ints(JSONArray a,int n) {
        int[] out=new int[n];
        for(int i=0;i<n;i++)out[i]=a==null||a.isNull(i)?-1:a.optInt(i,-1);
        return out;
    }
}
