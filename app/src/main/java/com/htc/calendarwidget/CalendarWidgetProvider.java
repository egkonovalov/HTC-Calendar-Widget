package com.htc.calendarwidget;

import android.app.PendingIntent;
import android.graphics.Bitmap;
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
import android.text.format.DateUtils;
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
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.text.SimpleDateFormat;
import java.text.DateFormatSymbols;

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
    private static final long EVENT_CACHE_TTL_MS = 15L * 60L * 1000L;
    private static final ExecutorService EVENT_EXECUTOR =
            Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "htc-calendar-events");
                thread.setDaemon(true);
                return thread;
            });
    private static final Set<String> EVENT_REFRESHES = ConcurrentHashMap.newKeySet();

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
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_LOCALE_CHANGED.equals(action)) {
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
        manager.updateAppWidget(widgetId, buildRemoteViews(context, widgetId));
    }

    // Package-private for the debug smoke test: inflate the exact launcher RemoteViews tree.
    RemoteViews buildRemoteViews(Context context, int widgetId) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Calendar shown = Calendar.getInstance();
        shown.set(Calendar.DAY_OF_MONTH, 1);
        shown.add(Calendar.MONTH, prefs.getInt(offsetKey(widgetId), 0));

        int weekStart = getWeekStartDay(context);
        LocalDate today = LocalDate.now();
        List<OriginalMonthGrid.DayCell> cells = OriginalMonthGrid.build(
                shown.get(Calendar.YEAR), shown.get(Calendar.MONTH), weekStart, today, null);
        Set<LocalDate> eventDates = readCachedEventDays(context, cells);
        scheduleEventRefresh(context, cells);
        cells = OriginalMonthGrid.build(
                shown.get(Calendar.YEAR), shown.get(Calendar.MONTH), weekStart, today, eventDates);

        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_placeholder);
        Locale locale = Locale.getDefault();
        views.setTextViewText(R.id.month_title,
                new SimpleDateFormat("MMM yyyy", locale).format(shown.getTime()));
        OriginalMonthSceneRenderer sceneRenderer = new OriginalMonthSceneRenderer();
        boolean showLunar = HtcLunarCalendarSettings.shouldShow(context);
        HtcLunarCalendar lunarCalendar = showLunar ? HtcLunarCalendar.fromAssets(context) : null;
        HtcLunarSymbols lunarSymbols = showLunar ? HtcLunarSymbols.fromAssets(context) : null;
        // Render the recovered M10 month composition; RemoteViews cells remain independent hit targets.
        views.setImageViewBitmap(R.id.calendar_scene_bitmap,
                sceneRenderer.render(context, cells, lunarCalendar, lunarSymbols));
        // The tear-off badge shows today's date, even while browsing another month.
        Calendar iconDate = Calendar.getInstance();
        String iconMonth = new SimpleDateFormat("MMM", locale).format(iconDate.getTime())
                .replace(".", "").toUpperCase(locale);
        views.setImageViewBitmap(R.id.calendar_tearoff,
                sceneRenderer.renderTearoffIcon(context, iconMonth, iconDate.get(Calendar.DAY_OF_MONTH)));

        
        // The HTC port's calendar labels are Russian regardless of the phone's UI locale.
        // DateFormatSymbols uses Calendar's 1=Sunday ... 7=Saturday indexing.
        String[] russianWeekdays = new DateFormatSymbols(new Locale("ru", "RU")).getShortWeekdays();
        for (int column = 0; column < 7; column++) {
            int calendarDay = ((weekStart - 1 + column) % 7) + 1;
            String label = russianWeekdays[calendarDay];
            if (label == null) label = "";
            label = label.replace(".", "").toUpperCase(new Locale("ru", "RU"));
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
        views.setOnClickPendingIntent(R.id.calendar_tearoff, PendingIntent.getBroadcast(
                context, widgetId * 2 + 1, previous,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        views.setOnClickPendingIntent(R.id.nav_next, PendingIntent.getBroadcast(
                context, widgetId * 2 + 2, next,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        // Resolve the calendar launch route once. Repeating PackageManager IPC
        // for all 42 cells can stall widget construction on some emulator/OEM builds.
        long probeMillis = LocalDate.now().atStartOfDay(ZoneId.systemDefault())
                .toInstant().toEpochMilli();
        Intent calendarProbe = new Intent(Intent.ACTION_VIEW,
                Uri.parse(CalendarDayUris.calendarTime(probeMillis)));
        boolean hasCalendarTimeActivity =
                calendarProbe.resolveActivity(context.getPackageManager()) != null;

        // Keep the original 42 date cells as independent controls rather than
        // flattening their visible state into a single bitmap.
        // The original widget loads lunar tables only when the system lunar
        // calendar option is enabled. Keep that gate here as well: parsing both
        // JSON tables on every ordinary widget refresh is wasted work and can
        // delay RemoteViews construction on slower Android/OEM devices.
        for (int rowIndex = 0; rowIndex < OriginalMonthGrid.ROWS; rowIndex++) {
            RemoteViews row = new RemoteViews(context.getPackageName(), R.layout.widget_calendar_row);
            for (int column = 0; column < OriginalMonthGrid.COLUMNS; column++) {
                OriginalMonthGrid.DayCell day = cells.get(rowIndex * OriginalMonthGrid.COLUMNS + column);
                RemoteViews cell = new RemoteViews(context.getPackageName(), R.layout.widget_calendar_cell);
                // Restore the original per-cell text, today plate and event layer.
                // The selector uses the byte-preserved HTC focus/press artwork.
                int dayColor = day.inCurrentMonth ? 0xFFF4F4F4 : 0xFFB7B7B7;
                // The scene bitmap supplies all visible artwork; each RemoteViews cell is a transparent hit target.
                cell.setInt(R.id.day_cell, "setBackgroundColor", android.graphics.Color.TRANSPARENT);
                cell.setViewVisibility(R.id.day_text, android.view.View.GONE);
                cell.setViewVisibility(R.id.day_highlight, android.view.View.GONE);
                cell.setViewVisibility(R.id.day_indicator, android.view.View.GONE);
                cell.setViewVisibility(R.id.day_lunar, android.view.View.GONE);
                cell.setTextViewText(R.id.day_text, Integer.toString(day.dayOfMonth));
                cell.setTextColor(R.id.day_text, dayColor);
                cell.setViewVisibility(R.id.day_text, android.view.View.VISIBLE);
                if (day.today) {
                    cell.setImageViewResource(R.id.day_highlight, R.drawable.htc_calendar_today);
                    cell.setViewVisibility(R.id.day_highlight, android.view.View.VISIBLE);
                } else {
                    cell.setViewVisibility(R.id.day_highlight, android.view.View.GONE);
                }
                if (day.hasEvents) {
                    cell.setImageViewResource(R.id.day_indicator,
                            eventIndicatorForDay(day.today, true));
                    cell.setViewVisibility(R.id.day_indicator, android.view.View.VISIBLE);
                } else {
                    cell.setViewVisibility(R.id.day_indicator, android.view.View.GONE);
                }
                if (showLunar) {
                    String lunarLabel = lunarSymbols.labelFor(day.date, lunarCalendar);
                    cell.setTextViewText(R.id.day_lunar, lunarLabel);
                    cell.setTextColor(R.id.day_lunar, dayColor);
                    cell.setViewVisibility(R.id.day_lunar, lunarLabel.isEmpty()
                            ? android.view.View.GONE : android.view.View.VISIBLE);
                } else {
                    cell.setViewVisibility(R.id.day_lunar, android.view.View.GONE);
                }
                // Do not draw a second copy of the date layers over the scene bitmap.
                cell.setViewVisibility(R.id.day_text, android.view.View.GONE);
                cell.setViewVisibility(R.id.day_highlight, android.view.View.GONE);
                cell.setViewVisibility(R.id.day_indicator, android.view.View.GONE);
                cell.setViewVisibility(R.id.day_lunar, android.view.View.GONE);

                long millis = day.date.atStartOfDay(ZoneId.systemDefault())
                        .toInstant().toEpochMilli();
                Intent openDay = new Intent(Intent.ACTION_VIEW,
                        Uri.parse(hasCalendarTimeActivity
                                ? CalendarDayUris.calendarTime(millis)
                                : CalendarDayUris.dayEventsList(millis)));
                openDay.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                PendingIntent dayIntent = PendingIntent.getActivity(
                        context, widgetId * 100 + day.index, openDay,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                cell.setOnClickPendingIntent(R.id.day_cell, dayIntent);
                row.addView(R.id.calendar_row, cell);
            }
            views.addView(R.id.calendar_click_targets, row);
        }
        return views;
    }

    static int eventIndicatorForDay(boolean today, boolean hasEvents) {
        if (!hasEvents) return 0;
        return today ? R.drawable.htc_calendar_green_indicator
                : R.drawable.htc_calendar_grey_indicator;
    }

    private int getWeekStartDay(Context context) {
        int fallback = Calendar.getInstance().getFirstDayOfWeek();
        int configured = Settings.System.getInt(
                context.getContentResolver(), "calendar_start_weekday", fallback);
        return OriginalMonthGrid.normalizeWeekStart(configured);
    }

    private static String eventCacheKey(List<OriginalMonthGrid.DayCell> cells) {
        return "event_days_" + cells.get(0).date + "_" + cells.get(cells.size() - 1).date;
    }

    private Set<LocalDate> readCachedEventDays(
            Context context, List<OriginalMonthGrid.DayCell> cells) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String key = eventCacheKey(cells);
        Set<String> stored = prefs.getStringSet(key, null);
        Set<LocalDate> result = new HashSet<>();
        if (stored == null) return result;
        for (String value : stored) {
            try {
                result.add(LocalDate.parse(value));
            } catch (RuntimeException ignored) {
                // Ignore a malformed cache entry and let the asynchronous refresh replace it.
            }
        }
        return result;
    }

    private void scheduleEventRefresh(
            Context context, List<OriginalMonthGrid.DayCell> cells) {
        if (context.checkSelfPermission(android.Manifest.permission.READ_CALENDAR)
                != PackageManager.PERMISSION_GRANTED) return;

        // Some AOSP emulator images have no calendar provider at all. Avoid
        // asking ActivityManager to start a provider that is not installed.
        if (context.getPackageManager().resolveContentProvider(
                CalendarContract.AUTHORITY, 0) == null) return;

        Context app = context.getApplicationContext();
        String key = eventCacheKey(cells);
        SharedPreferences prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long updatedAt = prefs.getLong(key + "_updated", 0L);
        if (updatedAt > 0L && System.currentTimeMillis() - updatedAt < EVENT_CACHE_TTL_MS) {
            return;
        }
        if (!EVENT_REFRESHES.add(key)) return;

        List<OriginalMonthGrid.DayCell> queryCells = new java.util.ArrayList<>(cells);
        EVENT_EXECUTOR.execute(() -> {
            try {
                Set<LocalDate> eventDays = loadEventDays(app, queryCells);
                Set<String> serialized = new HashSet<>();
                for (LocalDate date : eventDays) serialized.add(date.toString());
                prefs.edit().putStringSet(key, serialized)
                        .putLong(key + "_updated", System.currentTimeMillis()).apply();

                AppWidgetManager manager = AppWidgetManager.getInstance(app);
                int[] widgetIds = manager.getAppWidgetIds(
                        new ComponentName(app, CalendarWidgetProvider.class));
                for (int widgetId : widgetIds) {
                    update(app, manager, widgetId);
                }
            } catch (RuntimeException error) {
                android.util.Log.w("HtcCalendarWidget",
                        "Background calendar event refresh failed", error);
            } finally {
                EVENT_REFRESHES.remove(key);
            }
        });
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
