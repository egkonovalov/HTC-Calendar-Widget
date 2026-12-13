package com.htc.calendarwidget;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Locale;
import java.time.LocalDate;

/**
 * Original HTC Chinese lunar display strings extracted from the APK resource
 * table, including the default traditional-Chinese and zh-rCN variants.
 *
 * Label precedence follows LunarUtils.getLunarDate(): lunar holiday, lunar
 * year's eve, solar term, first-day month name, then lunar day name.
 */
public final class HtcLunarSymbols {
    private final String[] months;
    private final String[] days;
    private final String[] daysSmall;
    private final String[] solarTerms;
    private final String[] lunarHolidays;
    private final String[] lunarHolidayDates;

    HtcLunarSymbols(String[] months, String[] days, String[] daysSmall,
                    String[] solarTerms, String[] lunarHolidays,
                    String[] lunarHolidayDates) {
        if (months == null || months.length != 12
                || days == null || days.length != 30
                || daysSmall == null || daysSmall.length != 29
                || solarTerms == null || solarTerms.length != 24
                || lunarHolidays == null || lunarHolidayDates == null
                || lunarHolidays.length != lunarHolidayDates.length) {
            throw new IllegalArgumentException("Invalid original HTC lunar symbol arrays");
        }
        this.months = months.clone();
        this.days = days.clone();
        this.daysSmall = daysSmall.clone();
        this.solarTerms = solarTerms.clone();
        this.lunarHolidays = lunarHolidays.clone();
        this.lunarHolidayDates = lunarHolidayDates.clone();
    }

    public static HtcLunarSymbols fromAssets(Context context) {
        try (InputStream input = context.getAssets().open("original-lunar-symbols.json");
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            JSONObject root = new JSONObject(output.toString("UTF-8"));
            JSONObject resources = root.getJSONObject("resources");
            Locale locale = Locale.getDefault();
            String variant = "zh".equals(locale.getLanguage())
                    && "CN".equalsIgnoreCase(locale.getCountry()) ? "zh-rCN" : "default";
            return new HtcLunarSymbols(
                    readArray(resources, "htc_mCnMonths", variant),
                    readArray(resources, "htc_mCnDays", variant),
                    readArray(resources, "htc_mCnDaysSmall", variant),
                    readArray(resources, "htc_mSolarTerms", variant),
                    readArray(resources, "htc_LunarHolidays", variant),
                    readArray(resources, "htc_LunarHolidays_date", variant));
        } catch (Exception e) {
            throw new IllegalStateException("Unable to load original HTC lunar symbols", e);
        }
    }

    private static String[] readArray(JSONObject resources, String name, String variant)
            throws Exception {
        JSONObject resource = resources.getJSONObject(name);
        JSONObject variants = resource.getJSONObject("variants");
        JSONArray values = variants.has(variant)
                ? variants.getJSONArray(variant) : variants.getJSONArray("default");
        String[] result = new String[values.length()];
        for (int i = 0; i < result.length; i++) result[i] = values.getString(i);
        return result;
    }

    /** Return the exact original HTC lunar label for a Gregorian date. */
    public String labelFor(LocalDate solarDate, HtcLunarCalendar calendar) {
        if (solarDate == null || calendar == null) return "";
        HtcLunarCalendar.LunarDate lunar = calendar.convert(solarDate);
        if (lunar == null) return "";

        // LunarUtils checks its lunar-holiday map before all other labels.
        if (!lunar.leapMonth) {
            String key = twoDigits(lunar.month) + twoDigits(lunar.day);
            for (int i = 0; i < lunarHolidayDates.length; i++) {
                if (key.equals(lunarHolidayDates[i])) return lunarHolidays[i];
            }
        }

        int monthLength = calendar.daysInMonth(lunar);
        if (lunar.month == 12 && lunar.day == monthLength) return "除夕";

        int solarTerm = calendar.solarTermIndex(solarDate);
        if (solarTerm >= 0) return solarTerms[solarTerm];

        if (lunar.day == 1) {
            return (lunar.leapMonth ? "闰" : "") + months[lunar.month - 1];
        }
        return days[lunar.day - 1];
    }

    /** Original helper used by the 29-day lunar-month list item. */
    public String[] daySymbolsForMonth(int daysInMonth) {
        if (daysInMonth == 30) return days.clone();
        if (daysInMonth == 29) return daysSmall.clone();
        throw new IllegalArgumentException("Lunar month must contain 29 or 30 days");
    }

    private static String twoDigits(int value) {
        return value < 10 ? "0" + value : Integer.toString(value);
    }
}
