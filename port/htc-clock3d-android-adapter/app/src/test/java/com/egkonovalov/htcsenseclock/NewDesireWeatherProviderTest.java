package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import static org.junit.Assert.*;

public class NewDesireWeatherProviderTest {
    @Test public void mapsClearDayAndNightToNewDesireIconIds() {
        assertEquals(1,NewDesireWeatherIconMap.iconId(0,false));
        assertEquals(33,NewDesireWeatherIconMap.iconId(0,true));
    }
    @Test public void mapsRainSnowAndThunderstormConditions() {
        assertEquals(18,NewDesireWeatherIconMap.iconId(63,false));
        assertEquals(44,NewDesireWeatherIconMap.iconId(75,true));
        assertEquals(41,NewDesireWeatherIconMap.iconId(95,true));
    }
    @Test public void usesOriginalIconConditionNamesAndRussianTranslations() {
        assertEquals("Sunny",NewDesireWeatherConditionText.englishForIcon(1));
        assertEquals("Ясно",NewDesireWeatherConditionText.forIcon(33,java.util.Locale.forLanguageTag("ru-UA")));
        assertEquals("Ливни",NewDesireWeatherConditionText.forIcon(12,java.util.Locale.forLanguageTag("ru-UA")));
        assertEquals("Переменная облачность, грозы",NewDesireWeatherConditionText.forIcon(
                NewDesireWeatherIconMap.iconId(95,true),java.util.Locale.forLanguageTag("ru-UA")));
        assertEquals("Tornado",NewDesireWeatherConditionText.forIcon(54,java.util.Locale.ENGLISH));
        assertEquals("Cloudy",NewDesireWeatherConditionText.englishForIcon(999));
    }

        assertEquals("Ясно",NewDesireWeatherProvider.conditionText(0));
        assertEquals("Сильный дождь",NewDesireWeatherProvider.conditionText(65));
        assertEquals("Гроза с градом",NewDesireWeatherProvider.conditionText(99));
    }
    @Test public void usesWeatherLocationSolarTimesAndOriginalFallbackHours() {
        java.time.LocalTime sunrise=java.time.LocalTime.of(6,0);
        java.time.LocalTime sunset=java.time.LocalTime.of(20,0);
        assertTrue(NewDesireWeatherProvider.isNightAt(java.time.LocalTime.of(5,59),sunrise,sunset));
        assertFalse(NewDesireWeatherProvider.isNightAt(java.time.LocalTime.of(6,0),sunrise,sunset));
        assertFalse(NewDesireWeatherProvider.isNightAt(java.time.LocalTime.of(19,59),sunrise,sunset));
        assertTrue(NewDesireWeatherProvider.isNightAt(java.time.LocalTime.of(20,0),sunrise,sunset));
        assertTrue(NewDesireWeatherProvider.isNightAt(java.time.LocalTime.of(5,59),null,null));
        assertFalse(NewDesireWeatherProvider.isNightAt(java.time.LocalTime.of(12,0),null,null));
    }

    @Test public void unavailableSnapshotHasSafeDisplayValues() {
        WeatherSnapshot snapshot=WeatherSnapshot.unavailable();
        assertEquals("—",snapshot.city);
        assertEquals(-1,snapshot.wmoCode);
        assertEquals("В —  Н —",snapshot.dailyRange());
    }
}
