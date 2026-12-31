package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import static org.junit.Assert.*;

public class Sense4ForecastTest {
    private static final String JSON="{\"current\":{\"time\":\"2026-12-31T16:00\",\"temperature_2m\":-2.4,\"relative_humidity_2m\":81,\"apparent_temperature\":-6.1,\"weather_code\":71,\"wind_speed_10m\":12.5,\"wind_direction_10m\":270,\"visibility\":8000,\"is_day\":0},"
        +"\"hourly\":{\"time\":[\"2026-12-31T16:00\",\"2026-12-31T17:00\"],\"temperature_2m\":[-2.4,-3.0],\"weather_code\":[71,71],\"precipitation_probability\":[40,50],\"is_day\":[0,0]},"
        +"\"daily\":{\"time\":[\"2026-12-31\",\"2027-01-01\"],\"weather_code\":[71,3],\"temperature_2m_max\":[-1.0,2.0],\"temperature_2m_min\":[-7.0,-3.0],\"sunrise\":[\"2026-12-31T08:00\",\"2027-01-01T08:01\"],\"sunset\":[\"2026-12-31T16:00\",\"2027-01-01T16:01\"],\"precipitation_probability_max\":[60,10]}}";
    @Test public void parsesSense4CurrentHourlyAndDailyData() {
        Sense4Forecast f=Sense4Forecast.parse(JSON,1234L);
        assertNotNull(f);
        assertEquals(-2.4,f.temperature,0.001);
        assertEquals(81,f.humidity);
        assertEquals(71,f.wmo);
        assertEquals(1,f.dates.length);
        assertEquals(0,f.todayIndex());
        assertEquals(0,f.currentHourIndex());
        assertEquals(2,f.hourTimes.length);
        assertEquals(60,f.dailyPrecip[0]);
        assertEquals("2026-12-31T08:00",f.sunrise[0]);
    }
    @Test public void rejectsIncompleteForecastPayload() {
        assertNull(Sense4Forecast.parse("{\"current\":{}}",1L));
    }
}
