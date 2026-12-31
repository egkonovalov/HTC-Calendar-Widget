package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class WmoToHtcWeatherSceneTest {
    @Test public void clearDayUsesSharedAccuweatherConditionId() {
        assertEquals(1, Sense4HtcWeatherSceneMap.iconId(0, true));
        assertEquals("s_01.m10", WmoToHtcWeatherScene.assetName(0, false));
        assertEquals("htc_m10_weather_clock/s_01.m10.json",
                WmoToHtcWeatherScene.assetPath(0, false));
        assertEquals("timeline.s_01", WmoToHtcWeatherScene.timelineName(0, false));
        assertEquals("In", WmoToHtcWeatherScene.entryMarker());
    }

    @Test public void clearNightUsesNightConditionScene() {
        assertEquals(33, Sense4HtcWeatherSceneMap.iconId(0, false));
        assertEquals("s_33.m10", WmoToHtcWeatherScene.assetName(0, true));
    }

    @Test public void thunderstormMapsToOriginalHtcConditionId() {
        assertEquals(15, Sense4HtcWeatherSceneMap.iconId(95, true));
        assertEquals(41, Sense4HtcWeatherSceneMap.iconId(95, false));
        assertEquals("s_15.m10", WmoToHtcWeatherScene.assetName(95, false));
        assertEquals("s_41.m10", WmoToHtcWeatherScene.assetName(95, true));
    }
}
