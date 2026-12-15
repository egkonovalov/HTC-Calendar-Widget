package com.htc.calendarwidget;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.RemoteViews;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.time.LocalDate;
import java.util.Calendar;
import java.util.List;

/** Debug-only end-to-end smoke test for the packaged HTC tables and Canvas renderer. */
public final class WidgetRenderSmokeReceiver extends BroadcastReceiver {
    private static final String TAG = "HtcRenderSmoke";

    @Override
    public void onReceive(Context context, Intent intent) {
        try {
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

            // Inflate and rasterize the actual launcher RemoteViews tree, including header,
            // weekday labels, tear-off badge and all 42 nested date touch targets.
            RemoteViews widgetViews = new CalendarWidgetProvider().buildRemoteViews(context, 0);
            View widget = widgetViews.apply(context, null);
            float density = context.getResources().getDisplayMetrics().density;
            int width = Math.round(360f * density);
            int height = Math.round(445f * density);
            widget.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
            widget.layout(0, 0, width, height);
            Bitmap fullWidget = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            widget.draw(new Canvas(fullWidget));
            File widgetPreview = new File(context.getCacheDir(), "htc-widget-smoke.png");
            try (FileOutputStream stream = new FileOutputStream(widgetPreview)) {
                if (!fullWidget.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                    throw new IllegalStateException("Unable to encode full widget preview");
                }
            }

            boolean showLunar = HtcLunarCalendarSettings.shouldShow(context);
            Log.i(TAG, "RENDER_SMOKE_OK " + bitmap.getWidth() + "x" + bitmap.getHeight()
                    + " widget=" + width + "x" + height
                    + " showLunar=" + showLunar
                    + " lunar=" + lunarSymbols.labelFor(today, lunarCalendar)
                    + " preview=" + preview.getAbsolutePath()
                    + " widgetPreview=" + widgetPreview.getAbsolutePath());
        } catch (Exception error) {
            Log.e(TAG, "RENDER_SMOKE_FAILED", error);
            throw new RuntimeException(error);
        }
    }
}
