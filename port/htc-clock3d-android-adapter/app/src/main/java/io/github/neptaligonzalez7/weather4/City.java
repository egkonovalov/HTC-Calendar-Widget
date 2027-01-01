package io.github.neptaligonzalez7.weather4;
import java.util.Locale; import org.json.*;
final class City {
 final boolean here; double lat,lon; String name,region;
 City(String n,String r,double a,double o,boolean h){name=n;region=r;lat=a;lon=o;here=h;}
 String key(){return here?"here":String.format(Locale.US,"%.3f_%.3f",lat,lon);}
 JSONObject toJson() throws JSONException{return new JSONObject().put("name",name).put("region",region).put("lat",lat).put("lon",lon).put("here",here);}
 static City fromJson(JSONObject o){return new City(o.optString("name"),o.optString("region"),o.optDouble("lat"),o.optDouble("lon"),o.optBoolean("here"));}
}