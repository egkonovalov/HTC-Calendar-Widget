package com.egkonovalov.htcsenseclock;

import android.content.res.AssetManager;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** New Desire zq3 icon-name table and translations loaded from its original assets/lang/ru.txt. */
final class NewDesireWeatherConditionText {
    private static final String RUSSIAN_ASSET="new_desire/lang/ru.txt";
    private static volatile Map<String,String> cachedRussian;
    private NewDesireWeatherConditionText() {}

    static String forIcon(AssetManager assets,int iconId,Locale locale) {
        String english=englishForIcon(iconId);
        if(locale==null||!"ru".equals(locale.getLanguage())) return english;
        return forIcon(loadRussian(assets),iconId,locale);
    }

    static String forIcon(Map<String,String> russian,int iconId,Locale locale) {
        String english=englishForIcon(iconId);
        if(locale==null||!"ru".equals(locale.getLanguage())) return english;
        String translated=russian==null?null:russian.get(english);
        return translated==null?english:translated;
    }

    static Map<String,String> parseTranslations(Reader source) throws IOException {
        if(source==null) throw new IllegalArgumentException("translation reader is required");
        BufferedReader reader=source instanceof BufferedReader
                ?(BufferedReader)source:new BufferedReader(source);
        Map<String,String> result=new LinkedHashMap<>();
        String line;
        while((line=reader.readLine())!=null) {
            String value=line.trim();
            if(value.isEmpty()||value.startsWith("#")) continue;
            int separator=value.indexOf(" => ");
            if(separator<=0) continue;
            String key=value.substring(0,separator).trim();
            String translation=value.substring(separator+4).trim();
            if(!key.isEmpty()&&!translation.isEmpty()) result.put(key,translation);
        }
        return Collections.unmodifiableMap(result);
    }

    private static Map<String,String> loadRussian(AssetManager assets) {
        if(assets==null) return Collections.emptyMap();
        Map<String,String> result=cachedRussian;
        if(result!=null) return result;
        synchronized(NewDesireWeatherConditionText.class) {
            result=cachedRussian;
            if(result!=null) return result;
            try(InputStreamReader reader=new InputStreamReader(
                    assets.open(RUSSIAN_ASSET),StandardCharsets.UTF_8)) {
                result=parseTranslations(reader);
            } catch(IOException unavailable) {
                result=Collections.emptyMap();
            }
            cachedRussian=result;
            return result;
        }
    }

    static String englishForIcon(int iconId) {
        switch(iconId) {
            case 1: return "Sunny";
            case 2: return "Mostly Sunny";
            case 3: return "Partly Sunny";
            case 4: case 36: return "Intermittent Clouds";
            case 5: return "Hazy Sunshine";
            case 6: case 38: return "Mostly Cloudy";
            case 7: return "Cloudy";
            case 8: return "Dreary";
            case 11: return "Fog";
            case 12: return "Showers";
            case 13: case 40: return "Mostly Cloudy with Showers";
            case 14: return "Partly Sunny with Showers";
            case 15: return "Thunderstorms";
            case 16: case 42: return "Mostly Cloudy with Thunder Showers";
            case 17: return "Partly Sunny with Thunder Showers";
            case 18: return "Rain";
            case 19: return "Flurries";
            case 20: return "Mostly Cloudy with Flurries";
            case 21: return "Partly Sunny with Flurries";
            case 22: return "Snow";
            case 23: return "Mostly Cloudy with Snow";
            case 24: return "Ice";
            case 25: return "Sleet";
            case 26: return "Freezing Rain";
            case 29: return "Rain and Snow Mixed";
            case 30: return "Hot";
            case 31: return "Cold";
            case 32: return "Windy";
            case 33: return "Clear";
            case 34: return "Mostly Clear";
            case 35: return "Partly Cloudy";
            case 37: return "Hazy";
            case 39: return "Partly Cloudy with Showers";
            case 41: return "Partly Cloudy with Thunder Showers";
            case 43: return "Partly Cloudy with Flurries";
            case 44: return "Mostly Cloudy with Flurries";
            case 51: return "Thunderstorms with sleet";
            case 52: return "Sand";
            case 53: return "Dust";
            case 54: return "Tornado";
            default: return "Cloudy";
        }
    }
}
