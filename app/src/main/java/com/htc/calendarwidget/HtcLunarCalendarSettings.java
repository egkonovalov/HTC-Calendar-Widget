package com.htc.calendarwidget;

import android.content.Context;
import android.provider.Settings;

import java.util.Locale;

/** Reproduces the original HTC MonthViewWidget lunar-calendar visibility gate. */
public final class HtcLunarCalendarSettings {
    private static final String SETTING_SHOW_LUNAR = "calendar_show_lunar";

    private HtcLunarCalendarSettings() { }

    public static boolean shouldShow(Context context) {
        Locale locale = context.getResources().getConfiguration().getLocales().get(0);
        String language = locale == null ? Locale.getDefault().getLanguage() : locale.getLanguage();
        String value = Settings.System.getString(
                context.getContentResolver(), SETTING_SHOW_LUNAR);
        return isEnabled(language, value);
    }

    static boolean isEnabled(String language, String settingValue) {
        return "zh".equals(language) && "1".equals(settingValue);
    }
}
