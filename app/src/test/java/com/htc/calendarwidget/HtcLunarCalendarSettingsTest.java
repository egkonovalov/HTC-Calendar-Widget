package com.htc.calendarwidget;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class HtcLunarCalendarSettingsTest {
    @Test
    public void lunarLabelsRequireChineseLocaleAndExplicitSystemSetting() {
        assertTrue(HtcLunarCalendarSettings.isEnabled("zh", "1"));
        assertFalse(HtcLunarCalendarSettings.isEnabled("zh", null));
        assertFalse(HtcLunarCalendarSettings.isEnabled("zh", "0"));
        assertFalse(HtcLunarCalendarSettings.isEnabled("ru", "1"));
        assertFalse(HtcLunarCalendarSettings.isEnabled("en", "1"));
    }
}
