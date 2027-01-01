package io.github.neptaligonzalez7.weather4;
import android.content.*;import java.io.*;import java.nio.charset.StandardCharsets;import java.nio.file.Files;import java.util.*;import org.json.*;
final class Store {
 static final String FAHRENHEIT="fahrenheit",UPDATE_ON_OPEN="update_on_open"; private static final String PREFS="weather",CITIES="cities"; final SharedPreferences prefs; private final Context context;
 Store(Context c){context=c.getApplicationContext();prefs=context.getSharedPreferences(PREFS,0);}
 List<City> cities(){List<City> out=new ArrayList<>();try{JSONArray a=new JSONArray(prefs.getString(CITIES,"[]"));for(int i=0;i<a.length();i++)out.add(City.fromJson(a.getJSONObject(i)));}catch(Exception ignored){}return out;}
 void saveCities(List<City> cs){JSONArray a=new JSONArray();try{for(City c:cs)a.put(c.toJson());}catch(Exception ignored){}prefs.edit().putString(CITIES,a.toString()).apply();HtcSenseClockWidgetProvider.refreshFromSense4(context);}
 boolean fahrenheit(){return prefs.getBoolean(FAHRENHEIT,Locale.getDefault().getCountry().equals("US"));}
 boolean updateOnOpen(){return prefs.getBoolean(UPDATE_ON_OPEN,true);}
 Forecast cached(City c){File f=file(c);if(!f.exists())return null;try{return Forecast.parse(new String(Files.readAllBytes(f.toPath()),StandardCharsets.UTF_8),f.lastModified());}catch(Exception e){return null;}}
 void cache(City c,String json){try(FileOutputStream o=new FileOutputStream(file(c))){o.write(json.getBytes(StandardCharsets.UTF_8));}catch(IOException ignored){}HtcSenseClockWidgetProvider.refreshFromSense4(context);}
 private File file(City c){return new File(context.getFilesDir(),"forecast_"+c.key()+".json");}
}