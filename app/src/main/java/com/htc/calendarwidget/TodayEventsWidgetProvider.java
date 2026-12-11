package com.htc.calendarwidget;

import android.app.PendingIntent;
import android.app.AlarmManager;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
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
import java.text.SimpleDateFormat;
import java.util.Date;

public class TodayEventsWidgetProvider extends AppWidgetProvider {
    private static final int MAX_VISIBLE_EVENTS = 5;
    private static final String ACTION_REFRESH = "com.htc.calendarwidget.TODAY_EVENTS_REFRESH";
    private static final String ACTION_ROTATE = "com.htc.calendarwidget.TODAY_EVENTS_ROTATE";
    private static final String ACTION_MIDNIGHT = "com.htc.calendarwidget.TODAY_EVENTS_MIDNIGHT";
    private static final String PREFS = "today_events_widget";
    private static final String ROTATION_INDEX = "rotation_index";
    private static final long ROTATION_INTERVAL_MS = 60_000L;
    private static final Handler OBSERVER_HANDLER = new Handler(Looper.getMainLooper());
    private static Context observerContext;
    private static ContentObserver calendarObserver;
    private static final Runnable CALENDAR_REFRESH = new Runnable() {
        @Override public void run() {
            Context context = observerContext;
            if (context != null) refreshAllWidgets(context);
        }
    };

    private static synchronized void registerCalendarObserver(Context context) {
        if (calendarObserver != null) return;
        final Context appContext = context.getApplicationContext();
        ContentObserver observer = new ContentObserver(OBSERVER_HANDLER) {
            @Override public void onChange(boolean selfChange) { scheduleCalendarRefresh(); }
            @Override public void onChange(boolean selfChange, Uri uri) { scheduleCalendarRefresh(); }
            private void scheduleCalendarRefresh() {
                OBSERVER_HANDLER.removeCallbacks(CALENDAR_REFRESH);
                OBSERVER_HANDLER.postDelayed(CALENDAR_REFRESH, 500);
            }
        };
        try {
            appContext.getContentResolver().registerContentObserver(CalendarContract.Events.CONTENT_URI, true, observer);
            appContext.getContentResolver().registerContentObserver(CalendarContract.Instances.CONTENT_URI, true, observer);
            observerContext = appContext;
            calendarObserver = observer;
        } catch (SecurityException ignored) {
            try { appContext.getContentResolver().unregisterContentObserver(observer); }
            catch (Exception ignoredAgain) { }
        }
    }

    private static synchronized void unregisterCalendarObserver(Context context) {
        if (calendarObserver != null) {
            try { context.getApplicationContext().getContentResolver().unregisterContentObserver(calendarObserver); }
            catch (Exception ignored) { }
            calendarObserver = null;
            observerContext = null;
            OBSERVER_HANDLER.removeCallbacks(CALENDAR_REFRESH);
        }
    }

    private static void refreshAllWidgets(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, TodayEventsWidgetProvider.class));
        if (ids.length > 0) new TodayEventsWidgetProvider().onUpdate(context, manager, ids);
    }

    private static PendingIntent rotationPendingIntent(Context context) {
        Intent intent = new Intent(context, TodayEventsWidgetProvider.class).setAction(ACTION_ROTATE);
        return PendingIntent.getBroadcast(context, 74120, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent googleCalendarPendingIntent(Context context, int requestCode, Intent intent) {
        intent.setPackage("com.google.android.calendar");
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(context, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent openGoogleCalendarPendingIntent(Context context, int requestCode) {
        Intent open = new Intent(Intent.ACTION_VIEW,
                Uri.parse("content://com.android.calendar/time/" + System.currentTimeMillis()));
        return googleCalendarPendingIntent(context, requestCode, open);
    }

    private static PendingIntent createGoogleCalendarEventPendingIntent(Context context, int requestCode,
                                                                          long begin, long end) {
        Intent create = new Intent(Intent.ACTION_INSERT);
        create.setData(CalendarContract.Events.CONTENT_URI);
        create.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin);
        create.putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end);
        return googleCalendarPendingIntent(context, requestCode, create);
    }

    private static PendingIntent midnightPendingIntent(Context context) {
        Intent intent = new Intent(context, TodayEventsWidgetProvider.class).setAction(ACTION_MIDNIGHT);
        return PendingIntent.getBroadcast(context, 74121, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    // Schedule a dedicated wall-clock alarm for the next local midnight.
    private static void scheduleMidnight(Context context) {
        AlarmManager alarm = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarm == null) return;
        Calendar nextMidnight = Calendar.getInstance();
        nextMidnight.add(Calendar.DAY_OF_MONTH, 1);
        nextMidnight.set(Calendar.HOUR_OF_DAY, 0);
        nextMidnight.set(Calendar.MINUTE, 0);
        nextMidnight.set(Calendar.SECOND, 0);
        nextMidnight.set(Calendar.MILLISECOND, 0);
        alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,
                nextMidnight.getTimeInMillis(), midnightPendingIntent(context));
    }

    private static void cancelMidnight(Context context) {
        AlarmManager alarm = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pending = midnightPendingIntent(context);
        if (alarm != null) alarm.cancel(pending);
        pending.cancel();
    }

    private static void scheduleRotation(Context context) {
        AlarmManager alarm = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarm != null) alarm.setInexactRepeating(AlarmManager.ELAPSED_REALTIME,
                SystemClock.elapsedRealtime() + ROTATION_INTERVAL_MS,
                ROTATION_INTERVAL_MS, rotationPendingIntent(context));
    }

    private static void cancelRotation(Context context) {
        AlarmManager alarm = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pending = rotationPendingIntent(context);
        if (alarm != null) alarm.cancel(pending);
        pending.cancel();
    }

    @Override public void onEnabled(Context context) {
        super.onEnabled(context);
        registerCalendarObserver(context);
        scheduleRotation(context);
        scheduleMidnight(context);
    }

    @Override public void onDisabled(Context context) {
        cancelRotation(context);
        cancelMidnight(context);
        unregisterCalendarObserver(context);
        super.onDisabled(context);
    }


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
        registerCalendarObserver(context);
        scheduleRotation(context);
        scheduleMidnight(context);
        for (int id : appWidgetIds) updateOne(context, manager, id);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        registerCalendarObserver(context);
        String action = intent.getAction();
        if (ACTION_MIDNIGHT.equals(action)) {
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            int[] ids = manager.getAppWidgetIds(new ComponentName(context, TodayEventsWidgetProvider.class));
            onUpdate(context, manager, ids);
            return;
        }
        if (ACTION_ROTATE.equals(action)) {
            android.content.SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            prefs.edit().putInt(ROTATION_INDEX, prefs.getInt(ROTATION_INDEX, 0) + 1).apply();
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            int[] ids = manager.getAppWidgetIds(new ComponentName(context, TodayEventsWidgetProvider.class));
            onUpdate(context, manager, ids);
            return;
        }
        if (ACTION_REFRESH.equals(action)
                || Intent.ACTION_DATE_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_BOOT_COMPLETED.equals(action)) {
            scheduleMidnight(context);
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            int[] ids = manager.getAppWidgetIds(new ComponentName(context, TodayEventsWidgetProvider.class));
            onUpdate(context, manager, ids);
        }
    }

    private void updateOne(Context context, AppWidgetManager manager, int appWidgetId) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_today_events);
        views.setImageViewBitmap(R.id.today_events_art, drawGlassBackground(context, Calendar.getInstance()));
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
            views.setViewVisibility(R.id.today_event_title_0, View.GONE);
            views.setViewVisibility(R.id.today_event_time_0, View.GONE);
            Intent permission = new Intent(context, EventPermissionActivity.class);
            permission.putExtra(EventPermissionActivity.EXTRA_DATE_MILLIS, start.getTimeInMillis());
            permission.setData(Uri.parse("htctoday://permission/" + appWidgetId));
            PendingIntent pi = PendingIntent.getActivity(context, appWidgetId + 72000, permission,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            views.setOnClickPendingIntent(R.id.today_events_root, pi);
            manager.updateAppWidget(appWidgetId, views);
            return;
        }

        // The tear-off calendar tile opens Google Calendar's day view.
        views.setOnClickPendingIntent(R.id.today_events_art,
                openGoogleCalendarPendingIntent(context, appWidgetId + 74000));

        List<CalendarEvent> events = loadTodayEvents(context, start.getTimeInMillis(), end.getTimeInMillis());
        if (events.isEmpty()) {
            views.setTextViewText(R.id.today_events_empty, "На сегодня событий нет");
            views.setViewVisibility(R.id.today_events_empty, View.VISIBLE);
            views.setViewVisibility(R.id.today_event_title_0, View.GONE);
            views.setViewVisibility(R.id.today_event_time_0, View.GONE);
            // Tapping the empty-state message opens Google's new-event editor for today.
            views.setOnClickPendingIntent(R.id.today_events_empty,
                    createGoogleCalendarEventPendingIntent(context, appWidgetId + 75000,
                            start.getTimeInMillis(), start.getTimeInMillis() + 60L * 60L * 1000L));
        } else {
            views.setViewVisibility(R.id.today_events_empty, View.GONE);
            int rotation = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getInt(ROTATION_INDEX, 0);
            int selected = Math.floorMod(rotation, events.size());
            CalendarEvent event = events.get(selected);
            String title = TextUtils.isEmpty(event.title) ? "(без названия)" : event.title;
            views.setTextViewText(R.id.today_event_title_0, title);
            views.setTextViewText(R.id.today_event_time_0, event.allDay ? "весь день"
                    : formatTime(context, event.begin)
                    + (event.end > event.begin ? " – " + formatTime(context, event.end) : ""));
            views.setViewVisibility(R.id.today_event_title_0, View.VISIBLE);
            views.setViewVisibility(R.id.today_event_time_0, View.VISIBLE);
            Intent open = new Intent(Intent.ACTION_VIEW);
            open.setData(Uri.parse("content://com.android.calendar/events/" + event.id));
            open.putExtra("beginTime", event.begin);
            open.putExtra("endTime", event.end);
            open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent eventPi = PendingIntent.getActivity(context, appWidgetId + 73000, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            views.setOnClickPendingIntent(R.id.today_event_title_0, eventPi);
            views.setOnClickPendingIntent(R.id.today_event_time_0, eventPi);
        }
        manager.updateAppWidget(appWidgetId, views);
    }


    // Warm translucent glass panel with a framed, dimensional tear-off calendar.
    private Bitmap drawGlassBackground(Context context, Calendar today) {
        final int w = 513, h = 110;
        Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        RectF panel = new RectF(2, 2, w - 2, h - 2);

        paint.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0x78181D24, 0x5A14181E, 0x6311171D, 0x7814181E},
                new float[]{0f, 0.22f, 0.68f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(panel, 22, 22, paint);
        paint.setShader(null);

        canvas.save();
        Path clip = new Path();
        clip.addRoundRect(panel, 22, 22, Path.Direction.CW);
        canvas.clipPath(clip);
        paint.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0x28FFFFFF, 0x14FFFFFF, 0x05FFFFFF, 0x00000000},
                new float[]{0f, 0.20f, 0.58f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(2, 2, w - 2, h - 2, paint);
        paint.setShader(null);
        canvas.restore();

        // Exact HTC icon crop from the original preview_calendar.png.
        Bitmap htcIcon = BitmapFactory.decodeResource(context.getResources(), R.drawable.htc_calendar_tile);
        if (htcIcon != null) {
            final RectF iconBounds = new RectF(8, 2, 116, 108);
            canvas.drawBitmap(htcIcon, null, iconBounds, paint);

            // Replace the baked-in "JAN 22" while keeping the original HTC artwork.
            // Work in the source icon's 137x135 coordinate space.
            canvas.save();
            canvas.translate(iconBounds.left, iconBounds.top);
            canvas.scale(iconBounds.width() / 137f, iconBounds.height() / 135f);

            Paint patch = new Paint(Paint.ANTI_ALIAS_FLAG);
            // Month label patch, aligned with the tilted red header.
            canvas.save();
            canvas.rotate(17f, 78f, 39f);
            patch.setShader(new LinearGradient(0, 30, 0, 49,
                    new int[]{0xFFE51A12, 0xFFCA100A, 0xFFB80D08},
                    null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(new RectF(57, 30, 101, 49), 2f, 2f, patch);
            patch.setShader(null);
            canvas.restore();

            // Day-number patch, aligned with the tilted white paper.
            canvas.save();
            canvas.rotate(17f, 76f, 82f);
            patch.setShader(new LinearGradient(0, 63, 0, 103,
                    new int[]{0xFFFFFFFF, 0xFFF4F3F0, 0xFFE5E3DF},
                    null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(new RectF(39, 63, 111, 103), 2f, 2f, patch);
            patch.setShader(null);
            canvas.restore();

            String month = new SimpleDateFormat("LLL", Locale.getDefault())
                    .format(today.getTime()).replace(".", "").toUpperCase(Locale.getDefault());
            String day = String.valueOf(today.get(Calendar.DAY_OF_MONTH));

            Paint monthPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            monthPaint.setColor(Color.WHITE);
            monthPaint.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
            monthPaint.setTextSize(17f);
            monthPaint.setTextAlign(Paint.Align.CENTER);
            monthPaint.setShadowLayer(0.7f, 0f, 0.6f, 0x66000000);
            canvas.save();
            canvas.rotate(17f, 78f, 39f);
            canvas.drawText(month, 79f, 44f, monthPaint);
            canvas.restore();

            Paint dayPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            dayPaint.setColor(Color.BLACK);
            dayPaint.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
            dayPaint.setTextSize(36f);
            dayPaint.setTextAlign(Paint.Align.CENTER);
            dayPaint.setShadowLayer(0.35f, 0f, 0.3f, 0x33000000);
            canvas.save();
            canvas.rotate(17f, 76f, 82f);
            canvas.drawText(day, 76f, 94f, dayPaint);
            canvas.restore();

            canvas.restore();
            htcIcon.recycle();
        }

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.2f);
        paint.setColor(0x66FFFFFF);
        canvas.drawRoundRect(panel, 22, 22, paint);
        paint.setStyle(Paint.Style.FILL);
        return bitmap;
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
