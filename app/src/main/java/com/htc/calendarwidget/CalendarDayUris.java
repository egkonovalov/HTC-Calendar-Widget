package com.htc.calendarwidget;

/** Builds the legacy HTC Calendar URI used when a month-grid date is tapped. */
final class CalendarDayUris {
    private static final String DAY_EVENTS_LIST = "content://com.android.calendar/day-events-list/";

    private CalendarDayUris() {}

    static String calendarTime(long selectedDateMillis) {\n        return "content://com.android.calendar/time/" + selectedDateMillis;\n    }\n\n    static String dayEventsList(long selectedDateMillis) {
        return DAY_EVENTS_LIST + selectedDateMillis + "/";
    }
}
