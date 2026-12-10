package com.htc.calendarwidget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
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
        views.setImageViewBitmap(R.id.today_events_background, drawGlassBackground());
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


    // Glass panel and the same tear-off calendar motif used by the classic widget.
    private Bitmap drawGlassBackground() {
        final int w = 513, h = 190;
        Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

        RectF panel = new RectF(2, 2, w - 2, h - 2);
        paint.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xC95A5D5D, 0xC735383A, 0xC91B1E20}, null, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(panel, 22, 22, paint);
        paint.setShader(null);

        // Soft vertical glass reflections and dark lower edge.
        canvas.save();
        Path clip = new Path();
        clip.addRoundRect(panel, 22, 22, Path.Direction.CW);
        canvas.clipPath(clip);
        paint.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0x38FFFFFF, 0x0AFFFFFF, 0x00000000, 0x26000000}, null, Shader.TileMode.CLAMP));
        canvas.drawRect(2, 2, w - 2, h - 2, paint);
        paint.setShader(null);

        // Subtle brushed horizontal grain, echoing the calendar header.
        paint.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 22; i++) {
            float y = 8 + i * 8.0f;
            Path line = new Path();
            line.moveTo(5, y);
            line.cubicTo(130, y - 2.0f, 300, y + 2.0f, w - 5, y - 1.0f);
            paint.setColor((i % 2 == 0) ? 0x167F8588 : 0x12090A0B);
            paint.setStrokeWidth(1.4f);
            canvas.drawPath(line, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        // Soft highlight around the icon region, not a separate opaque tile.
        paint.setShader(new LinearGradient(0, 18, 0, 172,
                new int[]{0x24FFFFFF, 0x0AFFFFFF, 0x00000000}, null, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(new RectF(10, 12, 112, 178), 18, 18, paint);
        paint.setShader(null);
        canvas.restore();

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.2f);
        paint.setColor(0x668E9698);
        canvas.drawRoundRect(panel, 22, 22, paint);
        paint.setStyle(Paint.Style.FILL);

        // Familiar HTC tear-off calendar, matching the calendar widget's red tab and white page.
        drawTearOffCalendar(canvas, paint);
        return bitmap;
    }

    private void drawTearOffCalendar(Canvas canvas, Paint paint) {
        canvas.save();
        canvas.translate(20, 13);
        canvas.scale(0.82f, 0.82f);
        canvas.rotate(7, 54, 55);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(4);
        paint.setColor(0xFF111315);
        canvas.drawOval(27, 0, 39, 42, paint);
        canvas.drawOval(76, 0, 88, 42, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setShadowLayer(6, 3, 5, 0xAA000000);
        paint.setColor(0xFF050607);
        canvas.drawRoundRect(7, 24, 111, 118, 5, 5, paint);
        paint.clearShadowLayer();

        paint.setShader(new LinearGradient(0, 22, 0, 116,
                new int[]{0xFFFFFFFF, 0xFFF3F3F3, 0xFFD7D7D7}, null, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(5, 20, 107, 112, 4, 4, paint);
        paint.setShader(null);

        Path red = new Path();
        red.moveTo(5, 20); red.lineTo(109, 24); red.lineTo(100, 59); red.lineTo(0, 53); red.close();
        paint.setShader(new LinearGradient(0, 20, 0, 60,
                new int[]{0xFFE92A2F, 0xFFC91820, 0xFF981018}, null, Shader.TileMode.CLAMP));
        canvas.drawPath(red, paint);
        paint.setShader(null);

        paint.setColor(Color.WHITE);
        paint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        paint.setTextSize(15);
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("ДЕК.", 54, 47, paint);

        paint.setColor(Color.BLACK);
        paint.setTextSize(43);
        canvas.drawText(Integer.toString(Calendar.getInstance().get(Calendar.DAY_OF_MONTH)), 57, 101, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.2f);
        paint.setColor(0xFFE8E8E8);
        canvas.drawArc(28, 0, 38, 40, 180, 180, false, paint);
        canvas.drawArc(77, 0, 87, 40, 180, 180, false, paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.restore();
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
