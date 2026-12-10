package com.htc.calendarwidget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.RemoteViews;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class TodayEventsWidgetProvider extends AppWidgetProvider {
    private static final int MAX_VISIBLE_EVENTS = 5;
    private static final String ACTION_REFRESH = "com.htc.calendarwidget.TODAY_EVENTS_REFRESH";

    private static final class CalendarEvent {
        final long id;
        final String title;
        final long begin;
        final long end;
        final boolean allDay;
        CalendarEvent(long id, String title, long begin, long end, boolean allDay) {
            this.id = id;
            this.title = title;
            this.begin = begin;
            this.end = end;
            this.allDay = allDay;
        }
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] appWidgetIds) {
        for (int id : appWidgetIds) updateOne(context, manager, id);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        if (ACTION_REFRESH.equals(action)
                || Intent.ACTION_DATE_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_BOOT_COMPLETED.equals(action)) {
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            int[] ids = manager.getAppWidgetIds(new ComponentName(context, TodayEventsWidgetProvider.class));
            onUpdate(context, manager, ids);
        }
    }

    private void updateOne(Context context, AppWidgetManager manager, int appWidgetId) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_today_events);
        Calendar start = Calendar.getInstance();
        start.set(Calendar.HOUR_OF_DAY, 0);
        start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);
        Calendar end = (Calendar) start.clone();
        end.add(Calendar.DAY_OF_MONTH, 1);

        if (context.checkSelfPermission(android.Manifest.permission.READ_CALENDAR)
                != PackageManager.PERMISSION_GRANTED) {
            views.setTextViewText(R.id.today_events_empty, "Нажмите, чтобы разрешить доступ к календарю");
            views.setViewVisibility(R.id.today_events_empty, View.VISIBLE);
            views.setViewVisibility(R.id.today_events_rows, View.GONE);
            views.setViewVisibility(R.id.today_events_more, View.GONE);
            Intent permission = new Intent(context, EventPermissionActivity.class);
            permission.putExtra(EventPermissionActivity.EXTRA_DATE_MILLIS, start.getTimeInMillis());
            permission.setData(Uri.parse("htctoday://permission/" + appWidgetId));
            PendingIntent pi = PendingIntent.getActivity(context, appWidgetId + 72000, permission,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            views.setOnClickPendingIntent(R.id.today_events_root, pi);
            manager.updateAppWidget(appWidgetId, views);
            return;
        }

        List<CalendarEvent> events = loadTodayEvents(context, start.getTimeInMillis(), end.getTimeInMillis());
        if (events.isEmpty()) {
            views.setTextViewText(R.id.today_events_empty, "На сегодня событий нет");
            views.setViewVisibility(R.id.today_events_empty, View.VISIBLE);
            views.setViewVisibility(R.id.today_events_rows, View.GONE);
            views.setViewVisibility(R.id.today_events_more, View.GONE);
        } else {
            views.setViewVisibility(R.id.today_events_empty, View.GONE);
            views.setViewVisibility(R.id.today_events_rows, View.VISIBLE);
            int visible = Math.min(events.size(), MAX_VISIBLE_EVENTS);
            int[] rowIds = {R.id.today_event_row_0, R.id.today_event_row_1, R.id.today_event_row_2,
                    R.id.today_event_row_3, R.id.today_event_row_4};
            int[] titleIds = {R.id.today_event_title_0, R.id.today_event_title_1, R.id.today_event_title_2,
                    R.id.today_event_title_3, R.id.today_event_title_4};
            int[] timeIds = {R.id.today_event_time_0, R.id.today_event_time_1, R.id.today_event_time_2,
                    R.id.today_event_time_3, R.id.today_event_time_4};

            for (int i = 0; i < MAX_VISIBLE_EVENTS; i++) {
                if (i >= visible) {
                    views.setViewVisibility(rowIds[i], View.GONE);
                    continue;
                }
                CalendarEvent event = events.get(i);
                views.setViewVisibility(rowIds[i], View.VISIBLE);
                String title = TextUtils.isEmpty(event.title) ? "(без названия)" : event.title;
                views.setTextViewText(titleIds[i], title);
                views.setTextViewText(timeIds[i], event.allDay ? "весь день" : formatTime(context, event.begin)
                        + (event.end > event.begin ? " – " + formatTime(context, event.end) : ""));
                Intent open = new Intent(Intent.ACTION_VIEW);
                open.setData(Uri.parse("content://com.android.calendar/events/" + event.id));
                open.putExtra("beginTime", event.begin);
                open.putExtra("endTime", event.end);
                open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                PendingIntent eventPi = PendingIntent.getActivity(context,
                        appWidgetId * 100 + i + 73000, open,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                views.setOnClickPendingIntent(rowIds[i], eventPi);
            }
            if (events.size() > visible) {
                views.setTextViewText(R.id.today_events_more, "и ещё " + (events.size() - visible));
                views.setViewVisibility(R.id.today_events_more, View.VISIBLE);
            } else {
                views.setViewVisibility(R.id.today_events_more, View.GONE);
            }
        }
        manager.updateAppWidget(appWidgetId, views);
    }

    private List<CalendarEvent> loadTodayEvents(Context context, long dayStart, long dayEnd) {
        List<CalendarEvent> result = new ArrayList<>();
        Uri.Builder builder = CalendarContract.Instances.CONTENT_URI.buildUpon();
        android.content.ContentUris.appendId(builder, dayStart);
        android.content.ContentUris.appendId(builder, dayEnd);
        String[] projection = {
                CalendarContract.Instances.EVENT_ID,
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.ALL_DAY
        };
        try (Cursor cursor = context.getContentResolver().query(
                builder.build(), projection, null, null, CalendarContract.Instances.BEGIN + " ASC")) {
            if (cursor != null) {
                int idCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID);
                int titleCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE);
                int beginCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN);
                int endCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.END);
                int allDayCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY);
                while (cursor.moveToNext()) {
                    result.add(new CalendarEvent(cursor.getLong(idCol), cursor.getString(titleCol),
                            cursor.getLong(beginCol), cursor.getLong(endCol), cursor.getInt(allDayCol) != 0));
                }
            }
        } catch (SecurityException ignored) {
            // Permission can be revoked while the widget is being refreshed.
        } catch (IllegalArgumentException ignored) {
            // Some vendor calendar providers expose a reduced Instances projection.
        }
        return result;
    }

    private String formatTime(Context context, long millis) {
        return DateFormat.getTimeFormat(context).format(millis);
    }
}
