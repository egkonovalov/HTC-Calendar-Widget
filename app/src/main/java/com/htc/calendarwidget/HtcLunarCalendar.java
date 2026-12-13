package com.htc.calendarwidget;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Gregorian-to-Chinese-lunar conversion ported from the original HTC
 * com.htc.htccalendarwidgets.LunarUtils tables and solarToLunar() routine.
 *
 * The year codes and cumulative offsets are exported byte-for-byte from the
 * supplied APK by tools/export_lunar_calendar_table.py. Supported range:
 * lunar years 1900..2099.
 */
public final class HtcLunarCalendar {
    private static final LocalDate BASE_DATE = LocalDate.of(1900, 1, 31);
    private final int[] yearCodes;
    private final int[] baseDateOffsets;

    public HtcLunarCalendar(int[] yearCodes, int[] baseDateOffsets) {
        if (yearCodes == null || yearCodes.length != 200
                || baseDateOffsets == null || baseDateOffsets.length != 201) {
            throw new IllegalArgumentException("Invalid original HTC lunar tables");
        }
        this.yearCodes = yearCodes.clone();
        this.baseDateOffsets = baseDateOffsets.clone();
        for (int i = 1; i < this.baseDateOffsets.length; i++) {
            if (this.baseDateOffsets[i] < this.baseDateOffsets[i - 1]) {
                throw new IllegalArgumentException("Lunar offsets must be monotonic");
            }
        }
    }

    public static HtcLunarCalendar fromAssets(Context context) {
        try (InputStream input = context.getAssets().open("original-lunar-calendar.json");
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            JSONObject root = new JSONObject(output.toString("UTF-8"));
            JSONArray years = root.getJSONArray("yearCodes");
            JSONArray offsets = root.getJSONArray("baseDateOffsets");
            int[] yearCodes = new int[years.length()];
            int[] baseDateOffsets = new int[offsets.length()];
            for (int i = 0; i < yearCodes.length; i++) yearCodes[i] = years.getInt(i);
            for (int i = 0; i < baseDateOffsets.length; i++) {
                baseDateOffsets[i] = offsets.getInt(i);
            }
            return new HtcLunarCalendar(yearCodes, baseDateOffsets);
        } catch (Exception e) {
            throw new IllegalStateException("Unable to load original HTC lunar tables", e);
        }
    }

    public LunarDate convert(LocalDate solarDate) {
        if (solarDate == null || solarDate.isBefore(BASE_DATE)
                || solarDate.getYear() > 2099) return null;

        long solarOffset = ChronoUnit.DAYS.between(BASE_DATE, solarDate);
        int yearIndex = solarDate.getYear() - 1900;
        if (yearIndex < 0 || yearIndex >= yearCodes.length) return null;

        int lunarYear;
        long offsetInLunarYear;
        if (baseDateOffsets[yearIndex] > solarOffset) {
            if (yearIndex == 0) return null;
            lunarYear = solarDate.getYear() - 1;
            offsetInLunarYear = solarOffset - baseDateOffsets[yearIndex - 1];
        } else {
            lunarYear = solarDate.getYear();
            offsetInLunarYear = solarOffset - baseDateOffsets[yearIndex];
        }
        if (lunarYear < 1900 || lunarYear > 2099) return null;

        int code = yearCodes[lunarYear - 1900];
        int leapMonth = code & 0x0f;
        int monthBits = code >>> 4;
        int[] monthLengths = new int[13];
        for (int bit = 0; bit < 12; bit++) {
            monthLengths[11 - bit] = 29 + ((monthBits >>> bit) & 1);
        }
        if (leapMonth > 0) {
            for (int month = 12; month > leapMonth; month--) {
                monthLengths[month] = monthLengths[month - 1];
            }
            monthLengths[leapMonth] = 29 + ((monthBits >>> 12) & 1);
        }

        for (int index = 0; index < monthLengths.length; index++) {
            int length = monthLengths[index];
            if (offsetInLunarYear < length) {
                int lunarMonth = index;
                boolean isLeapMonth = false;
                if (leapMonth > 0 && index == leapMonth) {
                    isLeapMonth = true;
                    lunarMonth--;
                } else if (leapMonth > 0 && index > leapMonth) {
                    lunarMonth--;
                }
                return new LunarDate(lunarYear, lunarMonth + 1,
                        (int) offsetInLunarYear + 1, isLeapMonth);
            }
            offsetInLunarYear -= length;
        }
        return null;
    }

    public static final class LunarDate {
        public final int year;
        public final int month;
        public final int day;
        public final boolean leapMonth;

        LunarDate(int year, int month, int day, boolean leapMonth) {
            this.year = year;
            this.month = month;
            this.day = day;
            this.leapMonth = leapMonth;
        }
    }
}
