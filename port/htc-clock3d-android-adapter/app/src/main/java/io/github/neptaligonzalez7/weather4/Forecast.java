package io.github.neptaligonzalez7.weather4;
import org.json.*;
final class Forecast {
 final String json,currentTime; final long fetchedAt; final double temp,feels,windKmh,visibilityM; final int humidity,windDir,wmo; final boolean day;
 final String[] dDate; final double[] dMax,dMin; final int[] dWmo; final String[] hTime; final double[] hTemp; final int[] hWmo;
 private Forecast(String s,long at)throws JSONException {json=s;fetchedAt=at;JSONObject r=new JSONObject(s),c=r.getJSONObject("current"),d=r.getJSONObject("daily"),h=r.getJSONObject("hourly");currentTime=c.optString("time");temp=c.optDouble("temperature_2m",Double.NaN);feels=c.optDouble("apparent_temperature",temp);humidity=c.optInt("relative_humidity_2m",-1);windKmh=c.optDouble("wind_speed_10m",Double.NaN);windDir=c.optInt("wind_direction_10m");visibilityM=c.optDouble("visibility",Double.NaN);wmo=c.optInt("weather_code");day=c.optInt("is_day",1)==1;dDate=strings(d.getJSONArray("time"));dMax=doubles(d.optJSONArray("temperature_2m_max"),dDate.length);dMin=doubles(d.optJSONArray("temperature_2m_min"),dDate.length);dWmo=ints(d.optJSONArray("weather_code"),dDate.length);hTime=strings(h.getJSONArray("time"));hTemp=doubles(h.optJSONArray("temperature_2m"),hTime.length);hWmo=ints(h.optJSONArray("weather_code"),hTime.length);}
 static Forecast parse(String s,long at){try{return new Forecast(s,at);}catch(Exception e){return null;}}
 int today(){String x=currentTime.length()>=10?currentTime.substring(0,10):currentTime;for(int i=0;i<dDate.length;i++)if(dDate[i].equals(x))return i;return 0;}
 private static String[] strings(JSONArray a){String[] x=new String[a.length()];for(int i=0;i<x.length;i++)x[i]=a.optString(i,"");return x;}
 private static double[] doubles(JSONArray a,int n){double[] x=new double[n];for(int i=0;i<n;i++)x[i]=a==null?Double.NaN:a.optDouble(i,Double.NaN);return x;}
 private static int[] ints(JSONArray a,int n){int[] x=new int[n];for(int i=0;i<n;i++)x[i]=a==null?-1:a.optInt(i,-1);return x;}
}