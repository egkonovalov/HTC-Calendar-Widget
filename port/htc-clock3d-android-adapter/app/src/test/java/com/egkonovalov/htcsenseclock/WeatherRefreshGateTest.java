package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import static org.junit.Assert.*;

public class WeatherRefreshGateTest {
    @Test public void defersWhenEitherDigitTrackIsAnimating() {
        assertTrue(WeatherRefreshGate.shouldDefer(true, false));
        assertTrue(WeatherRefreshGate.shouldDefer(false, true));
        assertTrue(WeatherRefreshGate.shouldDefer(true, true));
    }

    @Test public void allowsWeatherRedrawWhenBothDigitTracksAreIdle() {
        assertFalse(WeatherRefreshGate.shouldDefer(false, false));
    }
}
