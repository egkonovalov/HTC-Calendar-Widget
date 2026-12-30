package com.htc.calendarwidget;

import android.Manifest;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import android.provider.Settings;
import android.text.format.DateUtils;
import android.widget.RemoteViews;

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

final class AgendaWidgetRenderer {
    private static final int DEFAULT_EVENT_COLOR = 0xFF3486C8;
    static final String PREFS = "calendar";
    static final String SELECTED_CALENDARS = "selected_calendar_ids";
    static final String SELECTED_EVENT_ID = "selected_event_id";
    static final String SELECTED_EVENT_BEGIN = "selected_event_begin";
    static final String SELECTED_EVENT_CALENDAR_ID = "selected_event_calendar_id";

    private AgendaWidgetRenderer() { }

    static void update(Context context, AppWidgetManager manager, int[] ids, boolean compact) {
        for (int id : ids) {
            if (compact) updateCompact(context, manager, id);
            else updateList(context, manager, id);
        }
    }

    private static void updateList(Context context, AppWidgetManager manager, int id) {
        manager.updateAppWidget(id, buildListRemoteViews(context, id));
    }

    static RemoteViews buildListRemoteViews(Context context, int id) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.agenda_widget);
        views.setImageViewBitmap(R.id.agenda_tearoff, buildTearoff(context));
        OriginalM10WidgetStyle.apply(context, views, "Agenda_Header_ListItem.m10",
                "textlabel.week", R.id.agenda_subtitle_week, 508f, 14f, 0xFFB2B2B2);
        OriginalM10WidgetStyle.apply(context, views, "Agenda_Header_ListItem.m10",
                "textlabel.date", R.id.agenda_subtitle_date, 508f, 14f, 0xFFB2B2B2);
                views.setTextViewText(R.id.agenda_title, "Календарь");
        OriginalM10HeaderStyle.apply(context, views, R.id.agenda_title);
        attachCalendarSelectionIntent(context, views, R.id.agenda_title, 40000 + id);
        views.removeAllViews(R.id.agenda_items);

        if (!hasCalendarPermission(context)) {
            setAgendaSubtitle(views, LocalDate.now());
            addEventRow(context, views, "Разрешите доступ к календарю",
                    "Нажмите, чтобы открыть приложение", "", DEFAULT_EVENT_COLOR);
        } else {
            List<Event> events = readEvents(context, 18);
            LocalDate firstVisibleDate = events.isEmpty() ? LocalDate.now() : events.get(0).date;
            // The source preview places the first visible day in the top strip;
            // subsequent day groups begin inside the scrolling event area.
            setAgendaSubtitle(views, firstVisibleDate);
            if (events.isEmpty()) {
                addEventRow(context, views, "Нет предстоящих событий", "", "", DEFAULT_EVENT_COLOR);
            } else {
                LocalDate previousDate = firstVisibleDate;
                for (Event event : events) {
                    if (!event.date.equals(previousDate)) {
                        addDayHeader(context, views, event.date);
                        previousDate = event.date;
                    }
                    addEventRow(context, views, event);
                }
            }
        }
        attachOpenIntent(context, views, R.id.agenda_root, 20000 + id);
        return views;
    }

    private static void updateCompact(Context context, AppWidgetManager manager, int id) {
        manager.updateAppWidget(id, buildCompactRemoteViews(context, id));
    }

    static RemoteViews buildCompactRemoteViews(Context context, int id) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.agenda_compact_widget);
        views.setImageViewBitmap(R.id.compact_tearoff, buildCompactTearoff(context));
        attachCalendarSelectionIntent(context, views, R.id.compact_day, 50000 + id);

        // Apply the original M10 typography on every refresh, not only while
        // calendar permission is missing. Previously these bindings were inside
        // the permission-denied branch, so normal event data bypassed HTC styling.
        OriginalM10WidgetStyle.apply(context, views, "Calendar_4x1.m10",
                "textlabel.calendar_4x1_01", R.id.compact_day, 530f, 13f, 0xFFBFC4C9);
        OriginalM10WidgetStyle.apply(context, views, "Calendar_4x1.m10",
                "textlabel.calendar_4x1_02", R.id.compact_title, 530f, 17f, 0xFFF4F5F6);
        OriginalM10WidgetStyle.apply(context, views, "Calendar_4x1.m10",
                "textlabel.calendar_4x1_03", R.id.compact_time, 530f, 13f, 0xFFE4E7E9);
        views.setTextViewTextSize(R.id.compact_countdown,
                android.util.TypedValue.COMPLEX_UNIT_SP, 11f);
        views.setTextColor(R.id.compact_countdown, 0xFF9FA8B0);
        views.setTextViewTextSize(R.id.compact_location,
                android.util.TypedValue.COMPLEX_UNIT_SP, 12f);
        views.setTextColor(R.id.compact_location, 0xFFB8C0C7);

        if (!hasCalendarPermission(context)) {
            views.setTextViewText(R.id.compact_day, "Календарь");
            views.setTextViewText(R.id.compact_countdown, "");
            views.setTextViewText(R.id.compact_title, "Разрешите доступ");
            views.setTextViewText(R.id.compact_location, "Нажмите, чтобы продолжить");
            views.setTextViewText(R.id.compact_time, "");
            views.setInt(R.id.compact_color_bar, "setBackgroundColor", DEFAULT_EVENT_COLOR);
        } else {
            // The original HTC 4x1 widget keeps its own selected-event state.
            // Prefer the event last tapped in the 4x4 list, then fall back to the
            // first upcoming instance just as the original handler falls back
            // when its selected appointment can no longer be resolved.
            List<Event> events = readEvents(context, 18);
            // Resolve the stored instance independently of the first page of
            // upcoming events; selected appointments may be much farther down.
            Event selectedEvent = findSelectedEvent(context);
            if (selectedEvent == null) {
                // Port of HTC AgendaWidget's queryTodayOnly() fallback:
                // if the stored event cannot be resolved, show an instance
                // occurring today rather than silently jumping to a future day.
                List<Event> todayEvents = readEvents(context, 18, 1);
                if (!todayEvents.isEmpty()) selectedEvent = todayEvents.get(0);
            }
            if (selectedEvent == null) {
                views.setTextViewText(R.id.compact_day, "Ближайшее событие:");
                views.setTextViewText(R.id.compact_countdown, "");
                views.setTextViewText(R.id.compact_title, "Нет предстоящих событий");
                views.setTextViewText(R.id.compact_location, "");
                views.setTextViewText(R.id.compact_time, "");
                views.setInt(R.id.compact_color_bar, "setBackgroundColor", DEFAULT_EVENT_COLOR);
            } else {
                Event event = selectedEvent;
                views.setTextViewText(R.id.compact_day, formatOriginalEventDate(context, event.allDay
                        ? event.date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        : event.beginMillis));
                views.setTextViewText(R.id.compact_countdown,
                        event.allDay ? "" : countdownLabel(event.beginMillis));
                views.setTextViewText(R.id.compact_title, event.title);
                views.setTextViewText(R.id.compact_location, event.location);
                views.setTextViewText(R.id.compact_time, event.time);
                views.setInt(R.id.compact_color_bar, "setBackgroundColor", event.color);
            }
        }
        attachOpenIntent(context, views, R.id.compact_root, 30000 + id);
        return views;
    }

    private static android.graphics.Bitmap buildCompactTearoff(Context context) {
        Calendar today = Calendar.getInstance();
        Locale locale = Locale.getDefault();
        String month = new SimpleDateFormat("MMM", locale).format(today.getTime())
                .replace(".", "").toUpperCase(locale);
        return new OriginalMonthSceneRenderer().renderCompactTearoffText(
                context, month, today.get(Calendar.DAY_OF_MONTH));
    }
    private static android.graphics.Bitmap buildTearoff(Context context) {
        Calendar today = Calendar.getInstance();
        Locale locale = Locale.getDefault();
        String month = new SimpleDateFormat("MMM", locale).format(today.getTime())
                .replace(".", "").toUpperCase(locale);
        return new OriginalMonthSceneRenderer().renderTearoffIcon(
                context, month, today.get(Calendar.DAY_OF_MONTH));
    }

    private static boolean hasCalendarPermission(Context context) {
        return context.checkSelfPermission(Manifest.permission.READ_CALENDAR)
                == PackageManager.PERMISSION_GRANTED;
    }

    private static void attachCalendarSelectionIntent(Context context, RemoteViews views, int viewId, int requestCode) {
        Intent select = new Intent(context, ManageCalendarsActivity.class);
        views.setOnClickPendingIntent(viewId, PendingIntent.getActivity(
                context, requestCode, select,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    private static void attachOpenIntent(Context context, RemoteViews views, int rootId, int requestCode) {
        Intent open = new Intent(context, EventPermissionActivity.class);
        views.setOnClickPendingIntent(rootId, PendingIntent.getActivity(
                context, requestCode, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    private static void setAgendaSubtitle(RemoteViews views, LocalDate date) {
        Locale locale = new Locale("ru", "RU");
        Date value = Date.from(date.atStartOfDay(ZoneId.systemDefault()).toInstant());
        views.setTextViewText(R.id.agenda_subtitle_week,
                new SimpleDateFormat("EEEE", locale).format(value));
        views.setTextViewText(R.id.agenda_subtitle_date,
                new SimpleDateFormat("d MMM yyyy", locale).format(value));
    }
    private static void addDayHeader(Context context, RemoteViews parent, LocalDate date) {
        RemoteViews header = new RemoteViews(context.getPackageName(), R.layout.agenda_day_header);
        Locale locale = new Locale("ru", "RU");
        Date value = Date.from(date.atStartOfDay(ZoneId.systemDefault()).toInstant());
        header.setTextViewText(R.id.agenda_day_week,
                new SimpleDateFormat("EEEE", locale).format(value));
        header.setTextViewText(R.id.agenda_day_date,
                new SimpleDateFormat("d MMM yyyy", locale).format(value));
        OriginalM10WidgetStyle.apply(context, header, "Agenda_Header_ListItem.m10",
                "textlabel.week", R.id.agenda_day_week, 508f, 14f, 0xFFE4E7E9);
        OriginalM10WidgetStyle.apply(context, header, "Agenda_Header_ListItem.m10",
                "textlabel.date", R.id.agenda_day_date, 508f, 14f, 0xFFB8C0C7);
        parent.addView(R.id.agenda_items, header);
    }

    private static void addEventRow(Context context, RemoteViews parent,
                                    String title, String time, String location, int color) {
        addEventRow(context, parent, title, time, location, color, null);
    }

    private static void addEventRow(Context context, RemoteViews parent, Event event) {
        addEventRow(context, parent, event.title, event.time, event.location, event.color, event);
    }

    private static void addEventRow(Context context, RemoteViews parent,
                                    String title, String time, String location, int color,
                                    Event event) {
        RemoteViews row = new RemoteViews(context.getPackageName(), R.layout.agenda_item);
        row.setTextViewText(R.id.event_title, title);
        String secondary = time == null ? "" : time;
        if (location != null && !location.trim().isEmpty()) {
            secondary = secondary.isEmpty() ? location : secondary + " · " + location;
        }
        row.setTextViewText(R.id.event_when, secondary);
        // Original Agenda_ListItem.m10 has exactly two text controls. Keep
        // location in the secondary line rather than inventing a third row.
        row.setTextViewText(R.id.event_location, "");
        OriginalM10WidgetStyle.apply(context, row, "Agenda_ListItem.m10",
                "textlabel.primary", R.id.event_title, 506f, 14f, 0xFFF2F3F4);
        OriginalM10WidgetStyle.apply(context, row, "Agenda_ListItem.m10",
                "textlabel.secondary", R.id.event_when, 506f, 14f, 0xFFB2B2B2);
        OriginalM10WidgetStyle.apply(context, row, "Agenda_ListItem.m10",
                "textlabel.secondary", R.id.event_location, 506f, 14f, 0xFFB2B2B2);
        row.setInt(R.id.event_color_bar, "setBackgroundColor", color);
        row.setViewVisibility(R.id.event_location, android.view.View.GONE);
        if (event != null && event.eventId >= 0L) {
            Intent openEvent = new Intent(context, EventPermissionActivity.class)
                    .putExtra(EventPermissionActivity.EXTRA_EVENT_ID, event.eventId)
                    .putExtra(EventPermissionActivity.EXTRA_EVENT_BEGIN, event.beginMillis)
                    .putExtra(EventPermissionActivity.EXTRA_CALENDAR_ID, event.calendarId);
            // Recurring instances share EVENT_ID but have distinct start times.
            // Include the occurrence in PendingIntent identity so tapping one
            // row cannot open another occurrence after an identity collision.
            openEvent.setData(Uri.parse("htccalendar://event/" + event.eventId + "/"
                    + event.calendarId + "/" + event.beginMillis));
            int requestCode = 60000 + (int) (event.eventId & 0x0fffffffL);
            row.setOnClickPendingIntent(R.id.event_row_root, PendingIntent.getActivity(
                    context, requestCode, openEvent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        }
        parent.addView(R.id.agenda_items, row);
    }

    private static Event findSelectedEvent(Context context) {
        android.content.SharedPreferences prefs =
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long selectedId = prefs.getLong(SELECTED_EVENT_ID, -1L);
        if (selectedId < 0L) return null;
        long selectedBegin = prefs.getLong(SELECTED_EVENT_BEGIN, -1L);
        long selectedCalendar = prefs.getLong(SELECTED_EVENT_CALENDAR_ID, -1L);
        if (selectedBegin < 0L) return null;

        // Instances expands recurring events. Query a small window around the
        // stored occurrence and constrain by event/calendar IDs, so the lookup
        // is not affected by the agenda's 18-row display limit or recurrence.
        List<Event> matches = readEvents(context, 100, 3, selectedId,
                selectedCalendar, selectedBegin);
        for (Event event : matches) {
            if (event.eventId == selectedId
                    && (selectedCalendar < 0L || event.calendarId == selectedCalendar)
                    && event.beginMillis == selectedBegin) {
                return event;
            }
        }
        return null;
    }

    private static List<Event> readEvents(Context context, int limit) {
        return readEvents(context, limit, 60);
    }

    /** Read a local-midnight window, matching the original HTC agenda's day query. */
    private static List<Event> readEvents(Context context, int limit, int windowDays) {
        return readEvents(context, limit, windowDays, -1L, -1L, -1L);
    }

    private static List<Event> readEvents(Context context, int limit, int windowDays,
                                          long eventId, long calendarId, long anchorMillis) {
        List<Event> result = new ArrayList<>();
        Calendar queryStart = Calendar.getInstance();
        if (anchorMillis >= 0L) queryStart.setTimeInMillis(anchorMillis);
        queryStart.set(Calendar.HOUR_OF_DAY, 0);
        queryStart.set(Calendar.MINUTE, 0);
        queryStart.set(Calendar.SECOND, 0);
        queryStart.set(Calendar.MILLISECOND, 0);
        if (anchorMillis >= 0L) queryStart.add(Calendar.DAY_OF_YEAR, -1);
        long begin = queryStart.getTimeInMillis();
        Calendar queryEnd = (Calendar) queryStart.clone();
        queryEnd.add(Calendar.DAY_OF_YEAR, Math.max(1, windowDays)
                + (anchorMillis >= 0L ? 2 : 0));
        long end = queryEnd.getTimeInMillis();
        Uri.Builder uri = CalendarContract.Instances.CONTENT_URI.buildUpon();
        ContentUris.appendId(uri, begin);
        ContentUris.appendId(uri, end);
        String[] projection = {
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.EVENT_LOCATION,
                "calendar_color",
                CalendarContract.Instances.ALL_DAY,
                CalendarContract.Instances.EVENT_ID,
                CalendarContract.Instances.CALENDAR_ID,
                CalendarContract.Instances.START_DAY,
                CalendarContract.Instances.END_DAY
        };
        List<String> selectionParts = new ArrayList<>();
        List<String> selectionValues = new ArrayList<>();
        if (eventId >= 0L) {
            selectionParts.add(CalendarContract.Instances.EVENT_ID + "=?");
            selectionValues.add(Long.toString(eventId));
        }
        java.util.Set<String> selected = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getStringSet(SELECTED_CALENDARS, null);
        if (selected != null && !selected.isEmpty()) {
            if (selected.contains("__none__")) {
                selectionParts.add("1=0");
            } else {
                StringBuilder placeholders = new StringBuilder();
                for (String selectedId : selected) {
                    if (placeholders.length() > 0) placeholders.append(",");
                    placeholders.append("?");
                    selectionValues.add(selectedId);
                }
                selectionParts.add(CalendarContract.Instances.CALENDAR_ID
                        + " IN (" + placeholders + ")");
            }
        }
        if (calendarId >= 0L) {
            selectionParts.add(CalendarContract.Instances.CALENDAR_ID + "=?");
            selectionValues.add(Long.toString(calendarId));
        }
        String selection = selectionParts.isEmpty() ? null
                : android.text.TextUtils.join(" AND ", selectionParts);
        String[] selectionArgs = selectionValues.isEmpty() ? null
                : selectionValues.toArray(new String[0]);
        try (Cursor cursor = context.getContentResolver().query(
                uri.build(), projection, selection, selectionArgs,
                CalendarContract.Instances.START_DAY + " ASC, "
                        + CalendarContract.Instances.BEGIN + " ASC, "
                        + CalendarContract.Instances.TITLE + " ASC")) {
            if (cursor != null) {
                int titleIndex = cursor.getColumnIndex(CalendarContract.Instances.TITLE);
                int beginIndex = cursor.getColumnIndex(CalendarContract.Instances.BEGIN);
                int endIndex = cursor.getColumnIndex(CalendarContract.Instances.END);
                int locationIndex = cursor.getColumnIndex(CalendarContract.Instances.EVENT_LOCATION);
                int colorIndex = cursor.getColumnIndex("calendar_color");
                int allDayIndex = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY);
                int eventIdIndex = cursor.getColumnIndex(CalendarContract.Instances.EVENT_ID);
                int calendarIdIndex = cursor.getColumnIndex(CalendarContract.Instances.CALENDAR_ID);
                int startDayIndex = cursor.getColumnIndex(CalendarContract.Instances.START_DAY);
                int endDayIndex = cursor.getColumnIndex(CalendarContract.Instances.END_DAY);
                ZoneId zone = ZoneId.systemDefault();
                long todayJulianDay = LocalDate.now(zone).toEpochDay() + 2440588L;
                while (cursor.moveToNext() && result.size() < limit) {
                    long startMillis = beginIndex >= 0 ? cursor.getLong(beginIndex) : begin;
                    long endMillis = endIndex >= 0 ? cursor.getLong(endIndex) : startMillis;
                    String title = titleIndex >= 0 ? cursor.getString(titleIndex) : null;
                    String location = locationIndex >= 0 ? cursor.getString(locationIndex) : null;
                    int color = colorIndex >= 0 ? cursor.getInt(colorIndex) : DEFAULT_EVENT_COLOR;
                    boolean allDay = allDayIndex >= 0 && cursor.getInt(allDayIndex) != 0;
                    long rowEventId = eventIdIndex >= 0 ? cursor.getLong(eventIdIndex) : -1L;
                    long rowCalendarId = calendarIdIndex >= 0 ? cursor.getLong(calendarIdIndex) : -1L;
                    long startDay = startDayIndex >= 0 ? cursor.getLong(startDayIndex) : 0L;
                    long endDay = endDayIndex >= 0 ? cursor.getLong(endDayIndex) : startDay;
                    if (title == null || title.trim().isEmpty()) title = "Событие";

                    LocalDate date = Instant.ofEpochMilli(startMillis)
                            .atZone(allDay ? ZoneOffset.UTC : zone).toLocalDate();
                    String time;
                    if (allDay) {
                        time = "Весь день";
                    } else if ((endMillis - startMillis) / 86400000L > 0L
                            && !(todayJulianDay >= startDay && todayJulianDay <= endDay)) {
                        // Match the original agenda's date-range branch for multi-day events.
                        int flags = DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME;
                        flags |= android.text.format.DateFormat.is24HourFormat(context)
                                ? DateUtils.FORMAT_24HOUR : DateUtils.FORMAT_12HOUR;
                        time = DateUtils.formatDateRange(context, startMillis, endMillis, flags);
                    } else {
                        DateFormat formatter = android.text.format.DateFormat.getTimeFormat(context);
                        String startText = formatter.format(new Date(startMillis));
                        time = startMillis == endMillis ? startText
                                : startText + " - " + formatter.format(new Date(endMillis));
                    }
                    result.add(new Event(date, title, time,
                            location == null ? "" : location,
                            color == 0 ? DEFAULT_EVENT_COLOR : color,
                            allDay, startMillis, rowEventId, rowCalendarId, startDay, endDay));
                }
            }
        } catch (SecurityException ignored) {
            // Calendar permission may be revoked during refresh.
        } catch (RuntimeException ignored) {
            // Keep the launcher responsive if an OEM provider rejects the query.
        }
        return result;
    }


    /**
     * Port of HTC AgendaWidget.getDateString(): use the system short-date
     * pattern and prefix the localized "Сегодня" label only for the current day.
     */
    private static String formatOriginalEventDate(Context context, long millis) {
        java.util.Calendar today = java.util.Calendar.getInstance();
        java.util.Calendar target = java.util.Calendar.getInstance();
        target.setTimeInMillis(millis);
        String pattern = Settings.System.getString(
                context.getContentResolver(), "date_format_short");
        String formatted;
        if (pattern != null && !pattern.trim().isEmpty()) {
            formatted = android.text.format.DateFormat.format(pattern, millis).toString();
        } else {
            formatted = DateFormat.getDateInstance(DateFormat.SHORT, Locale.getDefault())
                    .format(new Date(millis));
        }
        if (today.get(java.util.Calendar.YEAR) == target.get(java.util.Calendar.YEAR)
                && today.get(java.util.Calendar.DAY_OF_YEAR)
                == target.get(java.util.Calendar.DAY_OF_YEAR)) {
            return "Сегодня, " + formatted;
        }
        return formatted;
    }

    /**
     * Mirrors HTC AgendaWidget.getCountDownInfo(): round remaining time upward
     * to whole minutes and show the localized "Сейчас" label once it begins.
     */
    private static String countdownLabel(long beginMillis) {
        long totalMinutes = (long) Math.ceil(
                (beginMillis - System.currentTimeMillis()) / 60000.0d);
        if (totalMinutes <= 0L) return "Сейчас:";
        long hours = totalMinutes / 60L;
        long minutes = totalMinutes % 60L;
        StringBuilder label = new StringBuilder();
        if (hours > 0L) {
            label.append(hours).append(' ')
                    .append(russianPlural(hours, "час", "часа", "часов"));
            if (minutes > 0L) label.append(' ');
        }
        if (minutes > 0L) {
            label.append(minutes).append(' ')
                    .append(russianPlural(minutes, "минута", "минуты", "минут"));
        }
        return label.toString();
    }


    private static String russianPlural(long value, String one, String few, String many) {
        long n = Math.abs(value) % 100L;
        if (n >= 11L && n <= 14L) return many;
        switch ((int) (n % 10L)) {
            case 1: return one;
            case 2: case 3: case 4: return few;
            default: return many;
        }
    }

    private static String relativeDay(LocalDate date) {
        LocalDate today = LocalDate.now();
        long days = ChronoUnit.DAYS.between(today, date);
        if (days == 0) return "Сегодня:";
        if (days == 1) return "Завтра:";
        if (days == -1) return "Вчера:";
        Date value = Date.from(date.atStartOfDay(ZoneId.systemDefault()).toInstant());
        return new SimpleDateFormat("EEEE, d MMMM", new Locale("ru", "RU")).format(value) + ":";
    }

    private static final class Event {
        final LocalDate date;
        final String title;
        final String time;
        final String location;
        final int color;
        final boolean allDay;
        final long beginMillis;
        final long eventId;
        final long calendarId;
        final long startDay;
        final long endDay;

        Event(LocalDate date, String title, String time, String location, int color,
              boolean allDay, long beginMillis, long eventId, long calendarId, long startDay, long endDay) {
            this.date = date;
            this.title = title;
            this.time = time;
            this.location = location;
            this.color = color;
            this.allDay = allDay;
            this.beginMillis = beginMillis;
            this.eventId = eventId;
            this.calendarId = calendarId;
            this.startDay = startDay;
            this.endDay = endDay;
        }
    }
}
