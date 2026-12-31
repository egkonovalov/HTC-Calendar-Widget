package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import java.io.StringReader;
import java.util.Locale;
import java.util.Map;
import static org.junit.Assert.*;

public class NewDesireWeatherConditionTextTest {
    private static final Locale RU=new Locale("ru");
    private static final String ORIGINAL_RU_WEATHER_LINES=
            "Sunny => Солнечно\n"+
            "Mostly Sunny => Преимущественно солнечно\n"+
            "Partly Sunny => Солнечно с прояснениями\n"+
            "Intermittent Clouds => Переменная облачность\n"+
            "Hazy Sunshine => Солнце в дымке\n"+
            "Mostly Cloudy => Преимущественно облачно\n"+
            "Cloudy => Облачно\n"+
            "Dreary => Пасмурно\n"+
            "Fog => Туман\n"+
            "Showers => Ливни\n"+
            "Mostly Cloudy with Showers => Преимущественно облачно, ливни\n"+
            "Partly Sunny with Showers => Солнечно с прояснениями, ливни\n"+
            "Thunderstorms => Грозы\n"+
            "Mostly Cloudy with Thunder Showers => Преимущественно облачно, грозы\n"+
            "Partly Sunny with Thunder Showers => Солнечно с прояснениями, грозы\n"+
            "Rain => Дождь\n"+
            "Flurries => Кратковременный снег\n"+
            "Mostly Cloudy with Flurries => Преимущественно облачно, снегопад\n"+
            "Partly Sunny with Flurries => Солнечно с прояснениями, снегопад\n"+
            "Snow => Снег\n"+
            "Mostly Cloudy with Snow => Преимущественно облачно, снег\n"+
            "Ice => Лёд\n"+
            "Sleet => Мокрый снег\n"+
            "Freezing Rain => Ледяной дождь\n"+
            "Rain and Snow Mixed => Дождь со снегом\n"+
            "Hot => Жарко\n"+
            "Cold => Холодно\n"+
            "Windy => Ветрено\n"+
            "Clear => Ясно\n"+
            "Mostly Clear => Преимущественно ясно\n"+
            "Partly Cloudy => Переменная облачность\n"+
            "Hazy => Дымка\n"+
            "Partly Cloudy with Showers => Переменная облачность, ливни\n"+
            "Partly Cloudy with Thunder Showers => Переменная облачность, грозы\n"+
            "Partly Cloudy with Flurries => Переменная облачность, снегопад\n"+
            "Thunderstorms with sleet => Грозы с мокрым снегом\n"+
            "Sand => Песок\n"+
            "Dust => Пыль\n"+
            "Tornado => Торнадо\n";

    private static Map<String,String> originalTranslations() throws Exception {
        return NewDesireWeatherConditionText.parseTranslations(new StringReader(
                "# Sensation Launcher ru.txt\n"+ORIGINAL_RU_WEATHER_LINES));
    }

    @Test public void parserReadsOriginalNewDesireRuTextFormat() throws Exception {
        Map<String,String> translations=originalTranslations();
        assertEquals(39,translations.size());
        assertEquals("Солнечно",translations.get("Sunny"));
        assertEquals("Грозы с мокрым снегом",translations.get("Thunderstorms with sleet"));
        assertEquals("Торнадо",translations.get("Tornado"));
    }

    @Test public void russianWeatherLabelsUseOriginalNewDesireTranslations() throws Exception {
        Map<String,String> translations=originalTranslations();
        assertEquals("Солнечно",NewDesireWeatherConditionText.forIcon(translations,1,RU));
        assertEquals("Переменная облачность",NewDesireWeatherConditionText.forIcon(translations,4,RU));
        assertEquals("Преимущественно облачно, грозы",NewDesireWeatherConditionText.forIcon(translations,16,RU));
        assertEquals("Грозы с мокрым снегом",NewDesireWeatherConditionText.forIcon(translations,51,RU));
        assertEquals("Торнадо",NewDesireWeatherConditionText.forIcon(translations,54,RU));
    }

    @Test public void unknownIconUsesOriginalCloudyFallback() throws Exception {
        assertEquals("Облачно",NewDesireWeatherConditionText.forIcon(
                originalTranslations(),999,RU));
    }

    @Test public void nonRussianLocaleKeepsOriginalEnglishLabel() throws Exception {
        assertEquals("Sunny",NewDesireWeatherConditionText.forIcon(
                originalTranslations(),1,Locale.US));
    }

    @Test public void missingTranslationFallsBackToEnglishRatherThanInventingText() {
        assertEquals("Sunny",NewDesireWeatherConditionText.forIcon(
                java.util.Collections.emptyMap(),1,RU));
    }
}
