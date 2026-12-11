package com.htc.calendarwidget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import android.provider.Settings;
import android.widget.RemoteViews;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.text.DateFormatSymbols;
import java.text.SimpleDateFormat;

/**
 * Native Android compatibility host for HTC's original month-grid scene.
 *
 * The original DEX month model is retained through OriginalMonthGrid and its
 * 42 independent date controls. Rosie/Fusion rendering is replaced with
 * RemoteViews because those proprietary host classes are not part of AOSP.
 * Original raster artwork is extracted byte-for-byte from the source APK by CI.
 */
public class CalendarWidgetProvider extends AppWidgetProvider {
    private static final String ACT_PREV = "com.htc.calendarwidget.PREV";
    private static final String ACT_NEXT = "com.htc.calendarwidget.NEXT";
    private static final String PREFS = "calendar";

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        for (int id : ids) {
            String key = offsetKey(id);
            if (!prefs.contains(key)) prefs.edit().putInt(key, 0).apply();
            update(context, manager, id);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        if (ACT_PREV.equals(action) || ACT_NEXT.equals(action)) {
            int id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID);
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
                int delta = ACT_NEXT.equals(action) ? 1 : -1;
                prefs.edit().putInt(offsetKey(id), prefs.getInt(offsetKey(id), 0) + delta).apply();
                update(context, AppWidgetManager.getInstance(context), id);
            }
            return;
        }
        if (Intent.ACTION_DATE_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) {
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            int[] ids = manager.getAppWidgetIds(new ComponentName(context, CalendarWidgetProvider.class));
            SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            for (int id : ids) prefs.edit().putInt(offsetKey(id), 0).apply();
            onUpdate(context, manager, ids);
        }
    }

    private static String offsetKey(int id) {
        return "offset_" + id;
    }

    private void update(Context context, AppWidgetManager manager, int widgetId) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Calendar shown = Calendar.getInstance();
        shown.set(Calendar.DAY_OF_MONTH, 1);
        shown.add(Calendar.MONTH, prefs.getInt(offsetKey(widgetId), 0));

        int weekStart = getWeekStartDay(context);
        LocalDate today = LocalDate.now();
        List<OriginalMonthGrid.DayCell> cells = OriginalMonthGrid.build(
                shown.get(Calendar.YEAR), shown.get(Calendar.MONTH), weekStart, today, null);
        Set<LocalDate> eventDates = loadEventDays(context, cells);
        cells = OriginalMonthGrid.build(
                shown.get(Calendar.YEAR), shown.get(Calendar.MONTH), weekStart, today, eventDates);

        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_placeholder);
        Locale locale = Locale.getDefault();
        views.setTextViewText(R.id.month_title,
                new SimpleDateFormat("LLLL yyyy", locale).format(shown.getTime()));
        views.setImageViewResource(R.id.calendar_tearoff, R.drawable.htc_calendar_icon);

        String[] weekdays = DateFormatSymbols.getInstance(locale).getShortWeekdays();
        for (int column = 0; column < 7; column++) {
            int calendarDay = ((weekStart - 1 + column) % 7) + 1;
            String label = weekdays[calendarDay];
            if (label == null) label = "";
            label = label.replace(".", "").toUpperCase(locale);
            int id = context.getResources().getIdentifier(
                    "weekday_" + column, "id", context.getPackageName());
            views.setTextViewText(id, label);
            if (calendarDay == Calendar.SATURDAY || calendarDay == Calendar.SUNDAY) {
                views.setTextColor(id, 0xFFB6BBC0);
            }
        }

        Intent previous = new Intent(context, CalendarWidgetProvider.class)
                .setAction(ACT_PREV)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        Intent next = new Intent(context, CalendarWidgetProvider.class)
                .setAction(ACT_NEXT)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        views.setOnClickPendingIntent(R.id.nav_prev, PendingIntent.getBroadcast(
                context, widgetId * 2 + 1, previous,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        views.setOnClickPendingIntent(R.id.nav_next, PendingIntent.getBroadcast(
                context, widgetId * 2 + 2, next,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        for (int rowIndex = 0; rowIndex < OriginalMonthGrid.ROWS; rowIndex++) {
            RemoteViews row = new RemoteViews(context.getPackageName(), R.layout.widget_calendar_row);
            for (int column = 0; column < OriginalMonthGrid.COLUMNS; column++) {
                OriginalMonthGrid.DayCell day = cells.get(rowIndex * OriginalMonthGrid.COLUMNS + column);
                RemoteViews cell = new RemoteViews(context.getPackageName(), R.layout.widget_calendar_cell);
                cell.setTextViewText(R.id.day_text, Integer.toString(day.dayOfMonth));
                cell.setTextColor(R.id.day_text, day.inCurrentMonth ? 0xFFF4F4F4 : 0xFF9CA1A6);

                if (day.today) {
                    // Original HTC scene uses a dark focus plate plus the green corner marker for today.
                    cell.setImageViewResource(R.id.day_highlight, R.drawable.htc_calendar_today);
                    cell.setViewVisibility(R.id.day_highlight, android.view.View.VISIBLE);
                    cell.setImageViewResource(R.id.day_indicator, R.drawable.htc_calendar_green_indicator);
                    cell.setViewVisibility(R.id.day_indicator, android.view.View.VISIBLE);
                } else {
                    cell.setViewVisibility(R.id.day_highlight, android.view.View.GONE);
                    // The original scene uses grey corner markers for event days; green is reserved for today.
                    if (day.hasEvents) {
                        cell.setImageViewResource(R.id.day_indicator, R.drawable.htc_calendar_grey_indicator);
                        cell.setViewVisibility(R.id.day_indicator, android.view.View.VISIBLE);
                    } else {
                        cell.setViewVisibility(R.id.day_indicator, android.view.View.GONE);
                    }
                }

                long millis = day.date.atStartOfDay(ZoneId.systemDefault())
                        .toInstant().toEpochMilli();
                Intent openDay = new Intent(Intent.ACTION_VIEW,
                        Uri.parse(CalendarDayUris.calendarTime(millis)));
                if (openDay.resolveActivity(context.getPackageManager()) == null) {
                    openDay.setData(Uri.parse(CalendarDayUris.dayEventsList(millis)));
                }
                openDay.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                PendingIntent dayIntent = PendingIntent.getActivity(
                        context, widgetId * 100 + day.index, openDay,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                cell.setOnClickPendingIntent(R.id.day_cell, dayIntent);
                row.addView(R.id.calendar_row, cell);
            }
            views.addView(R.id.calendar_grid, row);
        }
        manager.updateAppWidget(widgetId, views);
    }

    private int getWeekStartDay(Context context) {
        int fallback = Calendar.getInstance().getFirstDayOfWeek();
        int configured = Settings.System.getInt(
                context.getContentResolver(), "calendar_start_weekday", fallback);
        return OriginalMonthGrid.normalizeWeekStart(configured);
    }

    private Set<LocalDate> loadEventDays(
            Context context, List<OriginalMonthGrid.DayCell> cells) {
        Set<LocalDate> result = new HashSet<>();
        if (context.checkSelfPermission(android.Manifest.permission.READ_CALENDAR)
                != PackageManager.PERMISSION_GRANTED) return result;

        LocalDate firstDate = cells.get(0).date;
        int dayCount = cells.size();
        ZoneId zone = ZoneId.systemDefault();
        long start = firstDate.atStartOfDay(zone).toInstant().toEpochMilli();
        long limit = firstDate.plusDays(dayCount).atStartOfDay(zone).toInstant().toEpochMilli();
        Uri.Builder builder = CalendarContract.Instances.CONTENT_URI.buildUpon();
        ContentUris.appendId(builder, start);
        ContentUris.appendId(builder, limit);

        // The original EventDays API returned inclusive Julian-day spans.
        final int julianOffset = 2440588;
        int gridStart = (int) (firstDate.toEpochDay() + julianOffset);
        int gridEnd = gridStart + dayCount - 1;
        try (Cursor cursor = context.getContentResolver().query(
                builder.build(),
                new String[]{CalendarContract.Instances.START_DAY,
                        CalendarContract.Instances.END_DAY},
                null, null, null)) {
            if (cursor != null) {
                while (cursor.moveToNext()) {
                    int eventStart = cursor.getInt(0);
                    int eventEnd = cursor.getInt(1);
                    int from = Math.max(gridStart, eventStart);
                    int to = Math.min(gridEnd, eventEnd);
                    for (int day = from; day <= to; day++) {
                        result.add(LocalDate.ofEpochDay((long) day - julianOffset));
                    }
                }
            }
        } catch (SecurityException ignored) {
            // Permission may have been revoked while the widget was being refreshed.
        } catch (RuntimeException ignored) {
            // Some OEM calendar providers reject the Instances range query.
        }
        return result;
    }
}
