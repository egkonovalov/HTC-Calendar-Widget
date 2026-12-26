package com.htc.calendarwidget;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class CalendarDayUrisTest {
    private static final long SELECTED_DATE_MILLIS = 1798761600000L;

    @Test
    public void legacyCalendarTimeRouteKeepsSelectedDateMillis() {
        assertEquals(
                "content://com.android.calendar/time/1798761600000",
                CalendarDayUris.forDate(SELECTED_DATE_MILLIS, true));
    }

    @Test
    public void fallbackDayEventsRouteKeepsSelectedDateMillisAndTrailingSlash() {
        assertEquals(
                "content://com.android.calendar/day-events-list/1798761600000/",
                CalendarDayUris.forDate(SELECTED_DATE_MILLIS, false));
    }

    @Test
    public void directUriBuildersRemainConsistentWithSelectedDate() {
        assertEquals(
                "content://com.android.calendar/time/1798761600000",
                CalendarDayUris.calendarTime(SELECTED_DATE_MILLIS));
        assertEquals(
                "content://com.android.calendar/day-events-list/1798761600000/",
                CalendarDayUris.dayEventsList(SELECTED_DATE_MILLIS));
    }
}
