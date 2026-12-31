package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import java.util.Locale;
import static org.junit.Assert.assertEquals;

public class NewDesireWeatherConditionTextTest {
    private static final Locale RU=new Locale("ru");

    @Test public void russianLabelsMatchOriginalNewDesireRuTranslations() {
        assertEquals("Солнечно",NewDesireWeatherConditionText.forIcon(1,RU));
        assertEquals("Преимущественно солнечно",NewDesireWeatherConditionText.forIcon(2,RU));
        assertEquals("Солнечно с прояснениями",NewDesireWeatherConditionText.forIcon(3,RU));
        assertEquals("Переменная облачность",NewDesireWeatherConditionText.forIcon(4,RU));
        assertEquals("Солнце в дымке",NewDesireWeatherConditionText.forIcon(5,RU));
        assertEquals("Преимущественно облачно",NewDesireWeatherConditionText.forIcon(6,RU));
        assertEquals("Облачно",NewDesireWeatherConditionText.forIcon(7,RU));
        assertEquals("Пасмурно",NewDesireWeatherConditionText.forIcon(8,RU));
        assertEquals("Туман",NewDesireWeatherConditionText.forIcon(11,RU));
        assertEquals("Ливни",NewDesireWeatherConditionText.forIcon(12,RU));
        assertEquals("Преимущественно облачно, ливни",NewDesireWeatherConditionText.forIcon(13,RU));
        assertEquals("Солнечно с прояснениями, ливни",NewDesireWeatherConditionText.forIcon(14,RU));
        assertEquals("Грозы",NewDesireWeatherConditionText.forIcon(15,RU));
        assertEquals("Преимущественно облачно, грозы",NewDesireWeatherConditionText.forIcon(16,RU));
        assertEquals("Солнечно с прояснениями, грозы",NewDesireWeatherConditionText.forIcon(17,RU));
        assertEquals("Дождь",NewDesireWeatherConditionText.forIcon(18,RU));
        assertEquals("Кратковременный снег",NewDesireWeatherConditionText.forIcon(19,RU));
        assertEquals("Преимущественно облачно, снегопад",NewDesireWeatherConditionText.forIcon(20,RU));
        assertEquals("Солнечно с прояснениями, снегопад",NewDesireWeatherConditionText.forIcon(21,RU));
        assertEquals("Снег",NewDesireWeatherConditionText.forIcon(22,RU));
        assertEquals("Преимущественно облачно, снег",NewDesireWeatherConditionText.forIcon(23,RU));
        assertEquals("Лёд",NewDesireWeatherConditionText.forIcon(24,RU));
        assertEquals("Мокрый снег",NewDesireWeatherConditionText.forIcon(25,RU));
        assertEquals("Ледяной дождь",NewDesireWeatherConditionText.forIcon(26,RU));
        assertEquals("Дождь со снегом",NewDesireWeatherConditionText.forIcon(29,RU));
        assertEquals("Жарко",NewDesireWeatherConditionText.forIcon(30,RU));
        assertEquals("Холодно",NewDesireWeatherConditionText.forIcon(31,RU));
        assertEquals("Ветрено",NewDesireWeatherConditionText.forIcon(32,RU));
        assertEquals("Ясно",NewDesireWeatherConditionText.forIcon(33,RU));
        assertEquals("Преимущественно ясно",NewDesireWeatherConditionText.forIcon(34,RU));
        assertEquals("Переменная облачность",NewDesireWeatherConditionText.forIcon(35,RU));
        assertEquals("Дымка",NewDesireWeatherConditionText.forIcon(37,RU));
        assertEquals("Переменная облачность, ливни",NewDesireWeatherConditionText.forIcon(39,RU));
        assertEquals("Переменная облачность, грозы",NewDesireWeatherConditionText.forIcon(41,RU));
        assertEquals("Переменная облачность, снегопад",NewDesireWeatherConditionText.forIcon(43,RU));
        assertEquals("Преимущественно облачно, снегопад",NewDesireWeatherConditionText.forIcon(44,RU));
        assertEquals("Грозы с мокрым снегом",NewDesireWeatherConditionText.forIcon(51,RU));
        assertEquals("Песок",NewDesireWeatherConditionText.forIcon(52,RU));
        assertEquals("Пыль",NewDesireWeatherConditionText.forIcon(53,RU));
        assertEquals("Торнадо",NewDesireWeatherConditionText.forIcon(54,RU));
    }

    @Test public void unknownIconUsesOriginalCloudyFallback() {
        assertEquals("Облачно",NewDesireWeatherConditionText.forIcon(999,RU));
    }
}
