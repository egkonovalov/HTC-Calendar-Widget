package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import java.util.Arrays;
import static org.junit.Assert.*;

public class HtcM10TextureNameResolverTest {
    @Test public void mapsDigitSurfaceToOriginalCommonDigitTexture() {
        assertEquals("common_digit_9.png",
                HtcM10TextureNameResolver.resolve("9_top ", Arrays.asList("common_digit_9.png")));
        assertEquals("common_digit_0.png",
                HtcM10TextureNameResolver.resolve("0_bottom", Arrays.asList("common_digit_0.png")));
    }

    @Test public void mapsLegacyPnControlNameToPngAsset() {
        assertEquals("clock_weather_panel.png",
                HtcM10TextureNameResolver.resolve("clock_weather_panel.pn",
                        Arrays.asList("clock_weather_panel.png")));
    }

    @Test public void doesNotFuzzyMatchUnknownControlNames() {
        assertNull(HtcM10TextureNameResolver.resolve("unknown_weather_panel.pn",
                Arrays.asList("clock_weather_panel.png")));
        assertFalse(HtcM10TextureNameResolver.looksLikeTextureControl("timeline.flip_minu"));
    }
}
