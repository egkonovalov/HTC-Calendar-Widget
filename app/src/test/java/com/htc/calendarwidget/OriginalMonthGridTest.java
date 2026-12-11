package com.htc.calendarwidget;

import static org.junit.Assert.*;
import java.time.LocalDate;
import java.util.Calendar;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import org.junit.Test;

public class OriginalMonthGridTest {
    @Test public void modernCalendarDateTapUsesCalendarContractTimeUri() {\n        assertEquals("content://com.android.calendar/time/1781136000000",\n                CalendarDayUris.calendarTime(1781136000000L));\n    }\n\n    @Test public void originalHtcDateTapUsesDayEventsListUri() {
        assertEquals("content://com.android.calendar/day-events-list/1781136000000/",
                CalendarDayUris.dayEventsList(1781136000000L));
    }

    @Test public void buildsExactlySixRowsStartingOnSunday() {
        List<OriginalMonthGrid.DayCell> cells = OriginalMonthGrid.build(
                2026, Calendar.JUNE, Calendar.SUNDAY, LocalDate.of(2026, 6, 11), null);
        assertEquals(42, cells.size());
        assertEquals(LocalDate.of(2026, 5, 31), cells.get(0).date);
        assertEquals(LocalDate.of(2026, 7, 11), cells.get(41).date);
        assertEquals(5, cells.get(41).row);
    }

    @Test public void mondayStartPlacesMondayInFirstColumn() {
        List<OriginalMonthGrid.DayCell> cells = OriginalMonthGrid.build(
                2026, Calendar.JUNE, Calendar.MONDAY, LocalDate.of(2026, 6, 1), null);
        assertEquals(LocalDate.of(2026, 6, 1), cells.get(0).date);
        assertTrue(cells.get(0).inCurrentMonth);
        assertTrue(cells.get(0).today);
        assertEquals(0, cells.get(0).column);
    }

    @Test public void leapFebruaryHasCorrectAdjacentDates() {
        List<OriginalMonthGrid.DayCell> cells = OriginalMonthGrid.build(
                2024, Calendar.FEBRUARY, Calendar.MONDAY, LocalDate.of(2024, 2, 29), null);
        assertEquals(LocalDate.of(2024, 1, 29), cells.get(0).date);
        assertEquals(LocalDate.of(2024, 2, 29), cells.get(31).date);
        assertEquals(29, cells.get(31).dayOfMonth);
        assertTrue(cells.get(31).today);
        assertEquals(LocalDate.of(2024, 3, 10), cells.get(41).date);
    }

    @Test public void eventMarkersAreMappedToExactDates() {
        Set<LocalDate> events = new HashSet<>();
        events.add(LocalDate.of(2026, 6, 15));
        List<OriginalMonthGrid.DayCell> cells = OriginalMonthGrid.build(
                2026, Calendar.JUNE, Calendar.MONDAY, LocalDate.of(2026, 6, 11), events);
        assertTrue(cells.get(14).hasEvents);
        assertFalse(cells.get(13).hasEvents);
        assertFalse(cells.get(15).hasEvents);
    }

    @Test public void dateAtUsesRowAndColumnCoordinates() {
        List<OriginalMonthGrid.DayCell> cells = OriginalMonthGrid.build(
                2026, Calendar.JUNE, Calendar.MONDAY, LocalDate.of(2026, 6, 11), null);
        assertEquals(LocalDate.of(2026, 6, 15),
                OriginalMonthGrid.dateAt(cells, 2, 0));
    }

    @Test(expected = IndexOutOfBoundsException.class)
    public void dateAtRejectsInvalidCoordinates() {
        OriginalMonthGrid.dateAt(OriginalMonthGrid.build(
                2026, Calendar.JUNE, Calendar.MONDAY, LocalDate.now(), null), 6, 0);
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsInvalidMonth() {
        OriginalMonthGrid.build(2026, 12, Calendar.MONDAY, LocalDate.now(), null);
    }
}
