package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import static org.junit.Assert.*;

public class ClockWeatherControlNamesTest {
    @Test public void hitboxNamesMatchOriginalM10ControlNames() {
        assertEquals("button.clock.hitb", ClockWeatherControlNames.CLOCK_HITBOX);
        assertEquals("button.weather.hitb", ClockWeatherControlNames.WEATHER_HITBOX);
    }

    @Test public void orientationSpecificWeatherLabelsMatchOriginalM10Names() {
        ClockWeatherControlNames landscape=ClockWeatherControlNames.forOrientation(true);
        ClockWeatherControlNames portrait=ClockWeatherControlNames.forOrientation(false);
        assertEquals("textlabel.weatherclock_date_l", landscape.date);
        assertEquals("textlabel.weatherclock_date_p", portrait.date);
        assertEquals("textlabel.weatherclock_todaytemp_l", landscape.currentTemperature);
        assertEquals("textlabel.weatherclock_todaytemp_p", portrait.currentTemperature);
        assertEquals("0x52348", landscape.weatherTypeTimelineOffset);
        assertEquals("0x599f4", portrait.weatherTypeTimelineOffset);
    }
}
