package com.htc.calendarwidget;

import android.Manifest;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import android.widget.RemoteViews;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

final class AgendaWidgetRenderer {
    private AgendaWidgetRenderer() {}

    static void update(Context context, AppWidgetManager manager, int[] ids, boolean compact) {
        for (int id : ids) {
            RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.agenda_widget);
            views.setTextViewText(R.id.agenda_title,
                    compact ? "Ближайшее событие" : "Предстоящие события");
            views.removeAllViews(R.id.agenda_items);

            if (context.checkSelfPermission(Manifest.permission.READ_CALENDAR)
                    != PackageManager.PERMISSION_GRANTED) {
                views.setTextViewText(R.id.agenda_subtitle, "Доступ к календарю не предоставлен");
                addRow(context, views, "Нажмите, чтобы разрешить доступ", "", "");
            } else {
                List<Event> events = readEvents(context, compact ? 1 : 12);
                views.setTextViewText(R.id.agenda_subtitle,
                        events.isEmpty() ? "Нет предстоящих событий" : "События из календаря устройства");
                for (Event event : events) {
                    addRow(context, views, event.title, event.when, event.location);
                }
            }

            Intent open = new Intent(context, EventPermissionActivity.class);
            views.setOnClickPendingIntent(R.id.agenda_root,
                    PendingIntent.getActivity(context, 10000 + id, open,
                            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            manager.updateAppWidget(id, views);
        }
    }

    private static void addRow(Context context, RemoteViews parent,
                               String title, String when, String location) {
        RemoteViews row = new RemoteViews(context.getPackageName(), R.layout.agenda_item);
        row.setTextViewText(R.id.event_title, title);
        row.setTextViewText(R.id.event_when, when);
        row.setTextViewText(R.id.event_location, location);
        parent.addView(R.id.agenda_items, row);
    }

    private static List<Event> readEvents(Context context, int limit) {
        List<Event> result = new ArrayList<>();
        long begin = System.currentTimeMillis();
        long end = begin + 45L * 24L * 60L * 60L * 1000L;
        Uri.Builder uri = CalendarContract.Instances.CONTENT_URI.buildUpon();
        android.content.ContentUris.appendId(uri, begin);
        android.content.ContentUris.appendId(uri, end);
        String[] projection = {
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.EVENT_LOCATION
        };
        try (Cursor cursor = context.getContentResolver().query(
                uri.build(), projection, null, null, CalendarContract.Instances.BEGIN + " ASC")) {
            if (cursor != null) {
                int titleIndex = cursor.getColumnIndex(CalendarContract.Instances.TITLE);
                int beginIndex = cursor.getColumnIndex(CalendarContract.Instances.BEGIN);
                int locationIndex = cursor.getColumnIndex(CalendarContract.Instances.EVENT_LOCATION);
                while (cursor.moveToNext() && result.size() < limit) {
                    String title = titleIndex >= 0 ? cursor.getString(titleIndex) : null;
                    long start = beginIndex >= 0 ? cursor.getLong(beginIndex) : begin;
                    String location = locationIndex >= 0 ? cursor.getString(locationIndex) : null;
                    if (title == null || title.trim().isEmpty()) title = "Событие";
                    String when = DateFormat.getDateTimeInstance(
                            DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(start));
                    result.add(new Event(title, when, location == null ? "" : location));
                }
            }
        } catch (SecurityException ignored) {
            // Permission may have been revoked while the widget was refreshing.
        } catch (RuntimeException ignored) {
            // Keep the launcher responsive if a calendar provider is unavailable.
        }
        return result;
    }

    private static final class Event {
        final String title;
        final String when;
        final String location;
        Event(String title, String when, String location) {
            this.title = title;
            this.when = when;
            this.location = location;
        }
    }
}
