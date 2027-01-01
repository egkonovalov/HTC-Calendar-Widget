package com.egkonovalov.htcsenseclock;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class Sense4WeatherProviderTest {
    @Test
    public void usesSense4TwentyMinuteRefreshCadence() {
        assertEquals(20, Sense4WeatherProvider.updateIntervalMinutes(null));
    }
}
