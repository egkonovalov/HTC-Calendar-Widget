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
        Matcher matcher = Pattern.compile("\"" + key + "\"\\s*:\\s*\\[(.*?)\\]",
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

    @Test public void rendersOriginalHtcLunarLabelsAndSpecialDays() throws Exception {
        HtcLunarCalendar calendar = calendar();
        HtcLunarSymbols symbols = new HtcLunarSymbols(
                new String[]{"正月", "二月", "三月", "四月", "五月", "六月",
                        "七月", "八月", "九月", "十月", "十一月", "十二月"},
                new String[]{"初一", "初二", "初三", "初四", "初五", "初六",
                        "初七", "初八", "初九", "初十", "十一", "十二",
                        "十三", "十四", "十五", "十六", "十七", "十八",
                        "十九", "二十", "廿一", "廿二", "廿三", "廿四",
                        "廿五", "廿六", "廿七", "廿八", "廿九", "三十"},
                new String[]{"初一", "初二", "初三", "初四", "初五", "初六",
                        "初七", "初八", "初九", "初十", "十一", "十二",
                        "十三", "十四", "十五", "十六", "十七", "十八",
                        "十九", "二十", "廿一", "廿二", "廿三", "廿四",
                        "廿五", "廿六", "廿七", "廿八", "廿九"},
                new String[]{"小寒", "大寒", "立春", "雨水", "驚蟄", "春分",
                        "清明", "穀雨", "立夏", "小滿", "芒種", "夏至",
                        "小暑", "大暑", "立秋", "處暑", "白露", "秋分",
                        "寒露", "霜降", "立冬", "小雪", "大雪", "冬至"},
                new String[]{"春節", "元宵", "佛誕", "端午", "七夕",
                        "中秋", "重陽", "腊八", "小年"},
                new String[]{"0101", "0115", "0408", "0505", "0707",
                        "0815", "0909", "1208", "1224"});

        assertEquals("春節", symbols.labelFor(LocalDate.parse("2024-02-10"), calendar));
        assertEquals("除夕", symbols.labelFor(LocalDate.parse("2024-02-09"), calendar));
        assertEquals("初二", symbols.labelFor(LocalDate.parse("2024-02-11"), calendar));
        assertEquals("闰二月", symbols.labelFor(LocalDate.parse("2023-03-22"), calendar));
        assertEquals("立春", symbols.labelFor(LocalDate.parse("2025-02-03"), calendar));
        assertEquals("夏至", symbols.labelFor(LocalDate.parse("2011-06-22"), calendar));
        assertEquals("夏至", symbols.labelFor(LocalDate.parse("2015-06-22"), calendar));
        assertEquals(29, symbols.daySymbolsForMonth(29).length);
        assertEquals(30, symbols.daySymbolsForMonth(30).length);
    }

    @Test public void rejectsDatesOutsideOriginalTableRange() throws Exception {
        HtcLunarCalendar calendar = calendar();
        assertNull(calendar.convert(LocalDate.of(1899, 12, 31)));
        assertNull(calendar.convert(LocalDate.of(2100, 1, 1)));
    }
}
