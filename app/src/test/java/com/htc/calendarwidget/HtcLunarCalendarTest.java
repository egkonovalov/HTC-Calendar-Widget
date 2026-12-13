package com.htc.calendarwidget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

public class HtcLunarCalendarTest {
    private static HtcLunarCalendar calendar() throws Exception {
        try (InputStream input = HtcLunarCalendarTest.class.getClassLoader()
                .getResourceAsStream("original-lunar-calendar.json")) {
            if (input == null) throw new AssertionError("Missing exact HTC lunar table fixture");
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            String json = new String(output.toByteArray(), StandardCharsets.UTF_8);
            return new HtcLunarCalendar(readArray(json, "yearCodes"),
                    readArray(json, "baseDateOffsets"));
        }
    }

    private static int[] readArray(String json, String key) {
        Matcher matcher = Pattern.compile("\\"" + key + "\\"\\s*:\\s*\\[(.*?)\\]",
                Pattern.DOTALL).matcher(json);
        if (!matcher.find()) throw new AssertionError("Missing JSON array: " + key);
        String[] values = matcher.group(1).split(",");
        int[] result = new int[values.length];
        for (int i = 0; i < values.length; i++) result[i] = Integer.parseInt(values[i].trim());
        return result;
    }

    private static void assertLunarDate(HtcLunarCalendar calendar, String solar,
            int year, int month, int day, boolean leap) {
        HtcLunarCalendar.LunarDate result = calendar.convert(LocalDate.parse(solar));
        assertTrue("No lunar date for " + solar, result != null);
        assertEquals(year, result.year);
        assertEquals(month, result.month);
        assertEquals(day, result.day);
        assertEquals(leap, result.leapMonth);
    }

    @Test public void matchesOriginalHtcNewYearDatesAcrossModernYears() throws Exception {
        HtcLunarCalendar calendar = calendar();
        assertLunarDate(calendar, "1900-01-31", 1900, 1, 1, false);
        assertLunarDate(calendar, "2023-01-22", 2023, 1, 1, false);
        assertLunarDate(calendar, "2024-02-10", 2024, 1, 1, false);
        assertLunarDate(calendar, "2025-01-29", 2025, 1, 1, false);
        assertLunarDate(calendar, "2026-02-17", 2026, 1, 1, false);
        assertLunarDate(calendar, "2099-12-31", 2099, 11, 20, false);
    }

    @Test public void preservesOriginalLeapMonthFlag() throws Exception {
        assertLunarDate(calendar(), "2023-03-22", 2023, 2, 1, true);
    }

    @Test public void rejectsDatesOutsideOriginalTableRange() throws Exception {
        HtcLunarCalendar calendar = calendar();
        assertNull(calendar.convert(LocalDate.of(1899, 12, 31)));
        assertNull(calendar.convert(LocalDate.of(2100, 1, 1)));
    }
}
