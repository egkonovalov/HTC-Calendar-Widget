package com.htc.calendarwidget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import java.util.Calendar;

final class FlipCalendarArt {
    private static Bitmap art;
    private static final String[] MONTHS = {"ЯНВ.", "ФЕВ.", "МАР.", "АПР.", "МАЙ.", "ИЮН.",
            "ИЮЛ.", "АВГ.", "СЕН.", "ОКТ.", "НОЯ.", "ДЕК."};

    private FlipCalendarArt() {}

    static void draw(Context context, Canvas canvas, float left, float top,
                     float width, float height, Calendar date) {
        Bitmap bitmap;
        synchronized (FlipCalendarArt.class) {
            if (art == null || art.isRecycled()) {
                art = BitmapFactory.decodeResource(context.getResources(), R.drawable.htc_flip_calendar);
            }
            bitmap = art;
        }
        if (bitmap == null) return;

        Paint image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        canvas.drawBitmap(bitmap, null,
                new android.graphics.RectF(left, top, left + width, top + height), image);

        Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        text.setShadowLayer(1.2f, 0.5f, 1f, 0x66000000);

        float monthX = left + width * 0.52f;
        float monthY = top + height * 0.31f;
        canvas.save();
        canvas.rotate(16f, monthX, monthY);
        text.setColor(Color.WHITE);
        text.setTextSize(height * 0.12f);
        drawTrackedText(canvas, text, MONTHS[date.get(Calendar.MONTH)],
                monthX, monthY, text.getTextSize() * 0.055f);
        canvas.restore();

        float dayX = left + width * 0.42f;
        float dayY = top + height * 0.68f;
        canvas.save();
        canvas.rotate(14f, dayX, dayY);
        text.setColor(Color.BLACK);
        text.setTextSize(height * 0.355f);
        text.setShadowLayer(1.0f, 0.4f, 0.8f, 0x44000000);
        text.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(Integer.toString(date.get(Calendar.DAY_OF_MONTH)), dayX, dayY, text);
        canvas.restore();
    }

    private static void drawTrackedText(Canvas canvas, Paint paint, String value,
                                        float centerX, float baselineY, float spacing) {
        float totalWidth = paint.measureText(value) + spacing * (value.length() - 1);
        float x = centerX - totalWidth / 2f;
        for (int i = 0; i < value.length(); i++) {
            String character = value.substring(i, i + 1);
            canvas.drawText(character, x, baselineY, paint);
            x += paint.measureText(character) + spacing;
        }
    }
}
