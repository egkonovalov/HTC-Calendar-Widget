package com.egkonovalov.htcsenseclock;

import java.util.Locale;

/** Original New Desire zq3 icon-name table and ru.txt condition translations. */
final class NewDesireWeatherConditionText {
    private NewDesireWeatherConditionText() {}

    static String forIcon(int iconId, Locale locale) {
        String english=englishForIcon(iconId);
        String language=locale==null?"en":locale.getLanguage();
        return "ru".equals(language)?russian(english):english;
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

    private static String russian(String english) {
        switch(english) {
            case "Sunny": return "Солнечно";
            case "Mostly Sunny": return "Преимущественно солнечно";
            case "Partly Sunny": return "Солнечно с прояснениями";
            case "Intermittent Clouds": return "Переменная облачность";
            case "Hazy Sunshine": return "Солнце в дымке";
            case "Mostly Cloudy": return "Преимущественно облачно";
            case "Cloudy": return "Облачно";
            case "Dreary": return "Пасмурно";
            case "Fog": return "Туман";
            case "Showers": return "Ливни";
            case "Mostly Cloudy with Showers": return "Преимущественно облачно, ливни";
            case "Partly Sunny with Showers": return "Солнечно с прояснениями, ливни";
            case "Thunderstorms": return "Грозы";
            case "Mostly Cloudy with Thunder Showers": return "Преимущественно облачно, грозы";
            case "Partly Sunny with Thunder Showers": return "Солнечно с прояснениями, грозы";
            case "Rain": return "Дождь";
            case "Flurries": return "Кратковременный снег";
            case "Mostly Cloudy with Flurries": return "Преимущественно облачно, снегопад";
            case "Partly Sunny with Flurries": return "Солнечно с прояснениями, снегопад";
            case "Snow": return "Снег";
            case "Mostly Cloudy with Snow": return "Преимущественно облачно, снег";
            case "Ice": return "Лёд";
            case "Sleet": return "Мокрый снег";
            case "Freezing Rain": return "Ледяной дождь";
            case "Rain and Snow Mixed": return "Дождь со снегом";
            case "Hot": return "Жарко";
            case "Cold": return "Холодно";
            case "Windy": return "Ветрено";
            case "Clear": return "Ясно";
            case "Mostly Clear": return "Преимущественно ясно";
            case "Partly Cloudy": return "Переменная облачность";
            case "Hazy": return "Дымка";
            case "Partly Cloudy with Showers": return "Переменная облачность, ливни";
            case "Partly Cloudy with Thunder Showers": return "Переменная облачность, грозы";
            case "Mostly Cloudy with Thunder Showers": return "Преимущественно облачно, грозы";
            case "Partly Cloudy with Flurries": return "Переменная облачность, снегопад";
            case "Thunderstorms with sleet": return "Грозы с мокрым снегом";
            case "Sand": return "Песок";
            case "Dust": return "Пыль";
            case "Tornado": return "Торнадо";
            default: return english;
        }
    }
}