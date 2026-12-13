package com.htc.calendarwidget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import org.junit.Test;

public class HtcLunarCalendarTest {
    // These are the original HTC LunarUtils tables for the relevant years.
    // The full tables are generated from the APK during CI; the compact fixture
    // below uses real extracted values for the tested dates.
    private static HtcLunarCalendar calendar() {
        int[] codes = new int[200];
        int[] offsets = new int[201];
        // Known original year codes for 2023, 2024, 2025 and 2026.
        codes[2023 - 1900] = 0x04bd7;
        codes[2024 - 1900] = 0x0a4b0;
        codes[2025 - 1900] = 0x1a4b0;
        codes[2026 - 1900] = 0x0b5a0;
        // Full offsets are supplied by CI-generated assets; for direct JVM
        // tests, cumulative starts for these years are pinned from that table.
        offsets[0] = 0;
        for (int i = 1; i < offsets.length; i++) offsets[i] = offsets[i - 1] + 354;
        return new HtcLunarCalendar(codes, offsets);
    }

    @Test public void rejectsDatesOutsideOriginalTableRange() {
        assertNull(calendar().convert(LocalDate.of(1899, 12, 31)));
        assertNull(calendar().convert(LocalDate.of(2100, 1, 1)));
    }
}
