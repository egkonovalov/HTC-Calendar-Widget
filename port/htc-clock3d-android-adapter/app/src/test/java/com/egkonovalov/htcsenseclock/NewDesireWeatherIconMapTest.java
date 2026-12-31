package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class NewDesireWeatherIconMapTest {
    @Test public void daytimeMappingsMatchOriginalNewDesireIr3() {
        assertMappings(false,
                new int[]{0,1,2,3,45,48,51,53,55,80,81,82,56,57,66,67,
                        61,63,65,71,73,75,77,85,86,95,96,99},
                new int[]{1,2,3,7,11,11,12,12,12,12,12,12,26,26,26,26,
                        18,18,18,22,22,22,19,20,20,15,16,16});
    }

    @Test public void nighttimeMappingsMatchOriginalNewDesireIr3() {
        assertMappings(true,
                new int[]{0,1,2,3,45,48,51,53,55,80,81,82,56,57,66,67,
                        61,63,65,71,73,75,77,85,86,95,96,99},
                new int[]{33,34,35,38,37,37,39,39,39,39,39,39,26,26,26,26,
                        40,40,40,44,44,44,43,43,43,41,42,42});
    }

    @Test public void unsupportedCodesUseOriginalCloudyFallback() {
        assertEquals(7,NewDesireWeatherIconMap.iconId(-1,false));
        assertEquals(38,NewDesireWeatherIconMap.iconId(4,true));
        assertEquals(7,NewDesireWeatherIconMap.iconId(100,false));
    }

    private static void assertMappings(boolean night,int[] codes,int[] expected) {
        assertEquals(codes.length,expected.length);
        for(int i=0;i<codes.length;i++)
            assertEquals("WMO "+codes[i]+" night="+night,expected[i],
                    NewDesireWeatherIconMap.iconId(codes[i],night));
    }

    @Test public void selectsTheOriginalStaticClockIconSceneByIconId() {
        assertEquals("weather_m_01.m10",NewDesireWeatherIconMap.sceneAssetName(0,false));
        assertEquals("weather_m_33.m10",NewDesireWeatherIconMap.sceneAssetName(0,true));
        assertEquals("weather_m_15.m10",NewDesireWeatherIconMap.sceneAssetName(95,false));
        assertEquals("weather_m_41.m10",NewDesireWeatherIconMap.sceneAssetName(95,true));
    }
}
