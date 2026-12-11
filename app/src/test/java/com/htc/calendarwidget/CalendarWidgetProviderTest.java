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
}
