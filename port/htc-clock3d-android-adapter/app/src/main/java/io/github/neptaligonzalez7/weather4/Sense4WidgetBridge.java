package io.github.neptaligonzalez7.weather4;
import android.content.Context;
import com.egkonovalov.htcsenseclock.HtcSenseClockWidgetProvider;
import com.egkonovalov.htcsenseclock.Sense4HtcWeatherSceneMap;
import com.egkonovalov.htcsenseclock.WeatherSnapshot;
import java.util.List;
public final class Sense4WidgetBridge {
 private Sense4WidgetBridge(){}
 public static final class ForecastData {public final String json;public final long fetchedAt;ForecastData(String j,long t){json=j;fetchedAt=t;}}
 private static City selectedCity(Store s){List<City> c=s.cities();if(c.isEmpty())return null;int i=Math.max(0,Math.min(s.prefs.getInt("index",0),c.size()-1));return c.get(i);}
 public static ForecastData forecast(Context c){Store s=new Store(c);City city=selectedCity(s);if(city==null)return null;Forecast f=s.cached(city);return f==null?null:new ForecastData(f.json,f.fetchedAt);}
 public static WeatherSnapshot cached(Context c){Store s=new Store(c);City city=selectedCity(s);if(city==null)return null;Forecast f=s.cached(city);if(f==null)return null;boolean fahrenheit=s.fahrenheit();int today=f.today();String temp=Units.round(f.temp,fahrenheit)+Units.unit(fahrenheit);String hi=today<f.dMax.length?Units.degrees(f.dMax[today],fahrenheit):"—°";String lo=today<f.dMin.length?Units.degrees(f.dMin[today],fahrenheit):"—°";String condition=Conditions.describe(c,f.wmo,f.day);int icon=Sense4HtcWeatherSceneMap.iconId(f.wmo,f.day);return new WeatherSnapshot(city.name,temp,condition,hi,lo,f.wmo,icon,!f.day);}
 public static String city(Context c){City x=selectedCity(new Store(c));return x==null?"Добавьте город в Sense4 Weather":x.name;}
 public static boolean updateOnOpen(Context c){return new Store(c).updateOnOpen();}
 public static void requestRefresh(Context c){HtcSenseClockWidgetProvider.refreshFromSense4(c.getApplicationContext());}
 public static void updateHtcWidget(Context c){HtcSenseClockWidgetProvider.refreshFromSense4(c.getApplicationContext());}
}