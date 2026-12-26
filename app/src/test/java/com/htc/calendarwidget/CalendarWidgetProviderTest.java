package com.htc.calendarwidget;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class CalendarWidgetProviderTest {
    @Test
    public void eventMarkerMatchesOriginalHtcState() {
        assertEquals(0, CalendarWidgetProvider.eventIndicatorForDay(false, false));
        assertEquals(0, CalendarWidgetProvider.eventIndicatorForDay(true, false));
        assertEquals(R.drawable.htc_calendar_grey_indicator,
                CalendarWidgetProvider.eventIndicatorForDay(false, true));
        assertEquals(R.drawable.htc_calendar_green_indicator,
                CalendarWidgetProvider.eventIndicatorForDay(true, true));
    }

    @Test
    public void previousControlRoutesToPreviousMonth() {
        assertEquals(-1, CalendarWidgetProvider.directionForAction(
                CalendarWidgetProvider.ACT_PREV));
    }

    @Test
    public void nextControlRoutesToNextMonth() {
        assertEquals(1, CalendarWidgetProvider.directionForAction(
                CalendarWidgetProvider.ACT_NEXT));
    }

    @Test
    public void unrelatedBroadcastDoesNotChangeMonth() {
        assertEquals(0, CalendarWidgetProvider.directionForAction("com.example.UNRELATED"));
        assertEquals(0, CalendarWidgetProvider.directionForAction(null));
    }
}
