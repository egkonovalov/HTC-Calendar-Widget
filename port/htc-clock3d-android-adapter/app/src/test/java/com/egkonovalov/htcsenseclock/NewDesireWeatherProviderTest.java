package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import static org.junit.Assert.*;

public class NewDesireWeatherProviderTest {
    private static java.util.Map<String,String> russianWeatherLabels() {
        try {
            return NewDesireWeatherConditionText.parseTranslations(new java.io.StringReader(
                    "Sunny => Солнечно\n"+
                    "Clear => Ясно\n"+
                    "Showers => Ливни\n"+
                    "Partly Cloudy with Thunder Showers => Переменная облачность, грозы\n"+
                    "Tornado => Торнадо\n"));
        } catch(java.io.IOException impossible) { throw new AssertionError(impossible); }
    }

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
        assertEquals("Ясно",NewDesireWeatherConditionText.forIcon(russianWeatherLabels(),33,java.util.Locale.forLanguageTag("ru-UA")));
        assertEquals("Ливни",NewDesireWeatherConditionText.forIcon(russianWeatherLabels(),12,java.util.Locale.forLanguageTag("ru-UA")));
        assertEquals("Переменная облачность, грозы",NewDesireWeatherConditionText.forIcon(russianWeatherLabels(),
                NewDesireWeatherIconMap.iconId(95,true),java.util.Locale.forLanguageTag("ru-UA")));
        assertEquals("Tornado",NewDesireWeatherConditionText.forIcon(russianWeatherLabels(),54,java.util.Locale.ENGLISH));
        assertEquals("Cloudy",NewDesireWeatherConditionText.englishForIcon(999));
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

    @Test public void preservesOriginalUpdateScheduleChoices() {
                assertEquals(60,NewDesireWeatherProvider.updateIntervalMinutes(60));
        assertEquals(120,NewDesireWeatherProvider.updateIntervalMinutes(120));
        assertEquals(240,NewDesireWeatherProvider.updateIntervalMinutes(240));
    }

    @Test public void preservesOriginalCelsiusAndFahrenheitConversion() {
        assertEquals(20,NewDesireWeatherProvider.displayTemperature(20,false));
        assertEquals(68,NewDesireWeatherProvider.displayTemperature(20,true));
        assertEquals(32,NewDesireWeatherProvider.displayTemperature(0,true));
        assertEquals(14,NewDesireWeatherProvider.displayTemperature(-10,true));
    }

    @Test public void followsSense4TwentyMinuteFreshnessDefault() {
        assertEquals(20,NewDesireWeatherProvider.DEFAULT_UPDATE_INTERVAL_MINUTES);
    }

    @Test public void acceptsShorterConfiguredRefreshIntervalsWithoutOneHourFloor() {
        assertEquals(20,NewDesireWeatherProvider.updateIntervalMinutes(20));
        assertEquals(15,NewDesireWeatherProvider.updateIntervalMinutes(15));
        assertEquals(30,NewDesireWeatherProvider.updateIntervalMinutes(30));
        assertEquals(60,NewDesireWeatherProvider.updateIntervalMinutes(60));
        assertEquals(240,NewDesireWeatherProvider.updateIntervalMinutes(240));
        assertEquals(20,NewDesireWeatherProvider.updateIntervalMinutes(0));
        assertEquals(1440,NewDesireWeatherProvider.updateIntervalMinutes(9999));
    }

    @Test public void unavailableSnapshotHasSafeDisplayValues() {
        WeatherSnapshot snapshot=WeatherSnapshot.unavailable();
        assertEquals("—",snapshot.city);
        assertEquals(-1,snapshot.wmoCode);
        assertEquals("В —  Н —",snapshot.dailyRange());
    }
}
