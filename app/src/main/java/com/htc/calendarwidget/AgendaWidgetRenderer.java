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
        views.setTextViewText(R.id.agenda_title, "Календарь");
        attachCalendarSelectionIntent(context, views, R.id.agenda_title, 40000 + id);
        views.setTextViewText(R.id.agenda_subtitle,
                new SimpleDateFormat("EEEE, d MMMM yyyy", new Locale("ru", "RU")).format(new Date()));
        views.removeAllViews(R.id.agenda_items);

        if (!hasCalendarPermission(context)) {
            addEventRow(context, views, "Разрешите доступ к календарю",
                    "Нажмите, чтобы открыть приложение", "", DEFAULT_EVENT_COLOR);
        } else {
            List<Event> events = readEvents(context, 18);
            if (events.isEmpty()) {
                addEventRow(context, views, "Нет предстоящих событий", "", "", DEFAULT_EVENT_COLOR);
            } else {
                LocalDate previousDate = null;
                for (Event event : events) {
                    if (!event.date.equals(previousDate)) {
                        addDayHeader(context, views, event.date);
                        previousDate = event.date;
                    }
                    addEventRow(context, views, event.title, event.time, event.location, event.color);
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
        views.setImageViewBitmap(R.id.compact_tearoff, buildTearoff(context));
        attachCalendarSelectionIntent(context, views, R.id.compact_day, 50000 + id);

        if (!hasCalendarPermission(context)) {
            views.setTextViewText(R.id.compact_day, "Календарь");
            views.setTextViewText(R.id.compact_countdown, "");
            views.setTextViewText(R.id.compact_title, "Разрешите доступ");
            views.setTextViewText(R.id.compact_location, "Нажмите, чтобы продолжить");
            views.setTextViewText(R.id.compact_time, "");
            views.setInt(R.id.compact_color_bar, "setBackgroundColor", DEFAULT_EVENT_COLOR);
        } else {
            List<Event> events = readEvents(context, 1);
            if (events.isEmpty()) {
                views.setTextViewText(R.id.compact_day, "Ближайшее событие:");
                views.setTextViewText(R.id.compact_countdown, "");
                views.setTextViewText(R.id.compact_title, "Нет предстоящих событий");
                views.setTextViewText(R.id.compact_location, "");
                views.setTextViewText(R.id.compact_time, "");
                views.setInt(R.id.compact_color_bar, "setBackgroundColor", DEFAULT_EVENT_COLOR);
            } else {
                Event event = events.get(0);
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

    private static void addDayHeader(Context context, RemoteViews parent, LocalDate date) {
        RemoteViews header = new RemoteViews(context.getPackageName(), R.layout.agenda_day_header);
        Locale locale = new Locale("ru", "RU");
        Date value = Date.from(date.atStartOfDay(ZoneId.systemDefault()).toInstant());
        header.setTextViewText(R.id.agenda_day_week,
                new SimpleDateFormat("EEEE", locale).format(value));
        header.setTextViewText(R.id.agenda_day_date,
                new SimpleDateFormat("d MMM yyyy", locale).format(value));
        parent.addView(R.id.agenda_items, header);
    }

    private static void addEventRow(Context context, RemoteViews parent,
                                    String title, String time, String location, int color) {
        RemoteViews row = new RemoteViews(context.getPackageName(), R.layout.agenda_item);
        row.setTextViewText(R.id.event_title, title);
        row.setTextViewText(R.id.event_when, time);
        row.setTextViewText(R.id.event_location, location == null ? "" : location);
        row.setInt(R.id.event_color_bar, "setBackgroundColor", color);
        row.setViewVisibility(R.id.event_location,
                location == null || location.trim().isEmpty()
                        ? android.view.View.GONE : android.view.View.VISIBLE);
        parent.addView(R.id.agenda_items, row);
    }

    private static List<Event> readEvents(Context context, int limit) {
        List<Event> result = new ArrayList<>();
        Calendar queryStart = Calendar.getInstance();
        queryStart.set(Calendar.HOUR_OF_DAY, 0);
        queryStart.set(Calendar.MINUTE, 0);
        queryStart.set(Calendar.SECOND, 0);
        queryStart.set(Calendar.MILLISECOND, 0);
        long begin = queryStart.getTimeInMillis();
        Calendar queryEnd = (Calendar) queryStart.clone();
        queryEnd.add(Calendar.DAY_OF_YEAR, 60);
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
        String selection = null;
        String[] selectionArgs = null;
        java.util.Set<String> selected = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getStringSet(SELECTED_CALENDARS, null);
        if (selected != null && !selected.isEmpty()) {
            if (selected.contains("__none__")) {
                selection = "1=0";
            } else {
                StringBuilder placeholders = new StringBuilder();
                selectionArgs = new String[selected.size()];
                int i = 0;
                for (String calendarId : selected) {
                    if (placeholders.length() > 0) placeholders.append(",");
                    placeholders.append("?");
                    selectionArgs[i++] = calendarId;
                }
                selection = CalendarContract.Instances.CALENDAR_ID + " IN (" + placeholders + ")";
            }
        }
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
                long todayUtcJulianDay = LocalDate.now(ZoneOffset.UTC).toEpochDay() + 2440588L;
                while (cursor.moveToNext() && result.size() < limit) {
                    long startMillis = beginIndex >= 0 ? cursor.getLong(beginIndex) : begin;
                    long endMillis = endIndex >= 0 ? cursor.getLong(endIndex) : startMillis;
                    String title = titleIndex >= 0 ? cursor.getString(titleIndex) : null;
                    String location = locationIndex >= 0 ? cursor.getString(locationIndex) : null;
                    int color = colorIndex >= 0 ? cursor.getInt(colorIndex) : DEFAULT_EVENT_COLOR;
                    boolean allDay = allDayIndex >= 0 && cursor.getInt(allDayIndex) != 0;
                    long eventId = eventIdIndex >= 0 ? cursor.getLong(eventIdIndex) : -1L;
                    long calendarId = calendarIdIndex >= 0 ? cursor.getLong(calendarIdIndex) : -1L;
                    long startDay = startDayIndex >= 0 ? cursor.getLong(startDayIndex) : 0L;
                    long endDay = endDayIndex >= 0 ? cursor.getLong(endDayIndex) : startDay;
                    if (title == null || title.trim().isEmpty()) title = "Событие";

                    LocalDate date = Instant.ofEpochMilli(startMillis)
                            .atZone(allDay ? ZoneOffset.UTC : zone).toLocalDate();
                    String time;
                    if (allDay) {
                        time = "Весь день";
                    } else if ((endMillis - startMillis) / 86400000L > 0L
                            && !((allDay ? todayUtcJulianDay : todayJulianDay) >= startDay
                                    && (allDay ? todayUtcJulianDay : todayJulianDay) <= endDay)) {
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
                            allDay, startMillis, eventId, calendarId, startDay, endDay));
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
     * Mirrors HTC AgendaWidget.getCountDownInfo(): ceil the remaining time to
     * whole minutes; show singular/plural resource equivalents and the localized
     * Today label when no positive minutes remain.
     */
    /**
     * Port of HTC AgendaWidget.getDateString(): use the system short-date
     * pattern and prefix the localized Today label only for the current day.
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

    private static String countdownLabel(long beginMillis) {
        long totalMinutes = (long) Math.ceil(
                (beginMillis - System.currentTimeMillis()) / 60000.0d);
        if (totalMinutes <= 0L) return "Сегодня:";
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
