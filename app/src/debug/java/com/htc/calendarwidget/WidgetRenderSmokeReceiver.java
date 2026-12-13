package com.htc.calendarwidget;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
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
            boolean showLunar = HtcLunarCalendarSettings.shouldShow(context);
            Log.i(TAG, "RENDER_SMOKE_OK " + bitmap.getWidth() + "x" + bitmap.getHeight()
                    + " showLunar=" + showLunar
                    + " lunar=" + lunarSymbols.labelFor(today, lunarCalendar)
                    + " preview=" + preview.getAbsolutePath());
        } catch (Exception error) {
            Log.e(TAG, "RENDER_SMOKE_FAILED", error);
            throw new RuntimeException(error);
        }
    }
}
