package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class WmoToHtcWeatherSceneTest {
    @Test public void clearDayUsesSharedAccuweatherConditionId() {
        assertEquals(1, NewDesireWeatherIconMap.iconId(0, false));
        assertEquals("weather_m_01.m10", WmoToHtcWeatherScene.assetName(0, false));
        assertEquals("htc_m10_weather/weather_m_01.m10.json",
                WmoToHtcWeatherScene.assetPath(0, false));
        assertEquals("weather_m_01", WmoToHtcWeatherScene.timelineName(0, false));
        assertEquals("In", WmoToHtcWeatherScene.entryMarker());
    }

    @Test public void clearNightUsesNightConditionScene() {
        assertEquals(33, NewDesireWeatherIconMap.iconId(0, true));
        assertEquals("weather_m_33.m10", WmoToHtcWeatherScene.assetName(0, true));
    }

    @Test public void thunderstormMapsToOriginalHtcConditionId() {
        assertEquals(15, NewDesireWeatherIconMap.iconId(95, false));
        assertEquals(41, NewDesireWeatherIconMap.iconId(95, true));
        assertEquals("weather_m_15.m10", WmoToHtcWeatherScene.assetName(95, false));
        assertEquals("weather_m_41.m10", WmoToHtcWeatherScene.assetName(95, true));
    }
}
