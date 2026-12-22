package com.htc.calendarwidget;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.util.Log;
import android.os.SystemClock;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.RemoteViews;

import java.io.File;
import java.io.FileOutputStream;
import java.time.LocalDate;
import java.util.Calendar;
import java.util.List;

/** CI diagnostics for the packaged HTC tables, renderer and 42-cell RemoteViews tree. */
public final class WidgetRenderSmokeReceiver extends BroadcastReceiver {
    private static final String TAG = "HtcRenderSmoke";

    @Override
    public void onReceive(Context context, Intent intent) {
        final PendingResult pending = goAsync();
        final Context appContext = context.getApplicationContext();
        Thread worker = new Thread(() -> {
            try {
                renderSmoke(appContext);
            } catch (Throwable error) {
                Log.e(TAG, "RENDER_SMOKE_FAILED", error);
            } finally {
                pending.finish();
            }
        }, "htc-widget-render-smoke");
        worker.start();
    }

    static void renderSmoke(Context context) throws Exception {
        writeStatus(context, "STARTED");
        HtcLunarCalendar lunarCalendar = HtcLunarCalendar.fromAssets(context);
        HtcLunarSymbols lunarSymbols = HtcLunarSymbols.fromAssets(context);
        LocalDate today = LocalDate.now();
        int weekStart = Calendar.getInstance().getFirstDayOfWeek();
        List<OriginalMonthGrid.DayCell> cells = OriginalMonthGrid.build(
                today.getYear(), today.getMonthValue() - 1, weekStart, today, null);
        Bitmap bitmap = new OriginalMonthSceneRenderer().render(
                context, cells, lunarCalendar, lunarSymbols);
        if (bitmap == null || bitmap.getWidth() != OriginalMonthSceneRenderer.OUTPUT_WIDTH
                || bitmap.getHeight() != OriginalMonthSceneRenderer.OUTPUT_HEIGHT) {
            throw new IllegalStateException("Unexpected HTC month scene bitmap dimensions");
        }
        File preview = new File(context.getCacheDir(), "htc-render-smoke.png");
        try (FileOutputStream stream = new FileOutputStream(preview)) {
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                throw new IllegalStateException("Unable to encode renderer preview");
            }
        }
        writeStatus(context, "SCENE_OK");

        long stageStarted = SystemClock.elapsedRealtime();
        writeStatus(context, "WIDGET_BUILD_START");
        RemoteViews widgetViews = new CalendarWidgetProvider().buildRemoteViews(context, 0);
        logStage("WIDGET_BUILD_DONE", stageStarted);
        stageStarted = SystemClock.elapsedRealtime();
        writeStatus(context, "REMOTE_VIEWS_APPLY_START");
        FrameLayout root = new FrameLayout(context);
        View widget = widgetViews.apply(context, root);
        root.addView(widget);
        logStage("REMOTE_VIEWS_APPLY_DONE", stageStarted);
        float density = context.getResources().getDisplayMetrics().density;
        int width = Math.round(360f * density);
        int height = Math.round(445f * density);
        stageStarted = SystemClock.elapsedRealtime();
        writeStatus(context, "MEASURE_LAYOUT_START");
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, width, height);
        logStage("MEASURE_LAYOUT_DONE", stageStarted);
        stageStarted = SystemClock.elapsedRealtime();
        writeStatus(context, "ROOT_DRAW_START");
        Bitmap fullWidget = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(fullWidget));
        logStage("ROOT_DRAW_DONE", stageStarted);
        stageStarted = SystemClock.elapsedRealtime();
        writeStatus(context, "SAVE_PREVIEW_START");
        File widgetPreview = new File(context.getCacheDir(), "htc-widget-smoke.png");
        try (FileOutputStream stream = new FileOutputStream(widgetPreview)) {
            if (!fullWidget.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                throw new IllegalStateException("Unable to encode full widget preview");
            }
        }

        logStage("SAVE_PREVIEW_DONE", stageStarted);
        boolean showLunar = HtcLunarCalendarSettings.shouldShow(context);
        Log.i(TAG, "RENDER_SMOKE_OK " + bitmap.getWidth() + "x" + bitmap.getHeight()
                + " widget=" + width + "x" + height
                + " showLunar=" + showLunar
                + " lunar=" + lunarSymbols.labelFor(today, lunarCalendar));
        writeStatus(context, "DONE");
    }

    private static void logStage(String stage, long startedAt) throws Exception {
        long elapsed = SystemClock.elapsedRealtime() - startedAt;
        Log.i(TAG, stage + " elapsedMs=" + elapsed);
        Log.i(TAG, stage);
    }

    static void writeStatus(Context context, String status) throws Exception {
        File file = new File(context.getCacheDir(), "htc-widget-smoke-status.txt");
        try (FileOutputStream stream = new FileOutputStream(file, false)) {
            stream.write(status.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
    }
}
