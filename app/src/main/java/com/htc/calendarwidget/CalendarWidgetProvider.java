package com.htc.calendarwidget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.widget.RemoteViews;
import java.util.Calendar;

public class CalendarWidgetProvider extends AppWidgetProvider {
    private static final int W = 513, H = 761;
    private static final String ACT_PREV = "com.htc.calendarwidget.PREV";
    private static final String ACT_NEXT = "com.htc.calendarwidget.NEXT";

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) {
            android.content.SharedPreferences sp = c.getSharedPreferences("calendar", 0);
            String key = "offset_" + id;
            if (!sp.contains(key)) sp.edit().putInt(key, 0).apply();
            update(c, m, id);
        }
    }

    @Override public void onReceive(Context c, Intent i) {
        super.onReceive(c, i);
        String a = i.getAction();
        if (ACT_PREV.equals(a) || ACT_NEXT.equals(a)) {
            int id = i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                android.content.SharedPreferences sp = c.getSharedPreferences("calendar", 0);
                String key = "offset_" + id;
                int off = sp.getInt(key, 0) + (ACT_NEXT.equals(a) ? 1 : -1);
                sp.edit().putInt(key, off).apply();
                update(c, AppWidgetManager.getInstance(c), id);
            }
            return;
        }
        if (Intent.ACTION_DATE_CHANGED.equals(a) || Intent.ACTION_TIMEZONE_CHANGED.equals(a)) {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            for (int id : m.getAppWidgetIds(new ComponentName(c, CalendarWidgetProvider.class))) {
                c.getSharedPreferences("calendar", 0).edit().putInt("offset_" + id, 0).apply();
                update(c, m, id);
            }
        }
    }

    private void update(Context c, AppWidgetManager m, int id) {
        Calendar real = Calendar.getInstance(), shown = (Calendar) real.clone();
        shown.set(Calendar.DAY_OF_MONTH, 1);
        shown.add(Calendar.MONTH, c.getSharedPreferences("calendar", 0).getInt("offset_" + id, 0));
        Bitmap b = draw(shown, real);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_placeholder);
        v.setImageViewBitmap(R.id.calendar_image, b);

        Intent prev = new Intent(c, CalendarWidgetProvider.class).setAction(ACT_PREV)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        Intent next = new Intent(c, CalendarWidgetProvider.class).setAction(ACT_NEXT)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        v.setOnClickPendingIntent(R.id.nav_prev, PendingIntent.getBroadcast(c, id * 2 + 1, prev,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        v.setOnClickPendingIntent(R.id.nav_next, PendingIntent.getBroadcast(c, id * 2 + 2, next,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        Intent in = new Intent(Intent.ACTION_VIEW,
                Uri.parse("content://com.android.calendar/time/" + System.currentTimeMillis()));
        in.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        v.setOnClickPendingIntent(R.id.calendar_image, PendingIntent.getActivity(c, id, in,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        m.updateAppWidget(id, v);
        b.recycle();
    }

    private void header(Canvas c, Paint p, Calendar month) {
        // Deep metallic header with a bright upper bevel and a black weekday rail.
        p.setShader(new LinearGradient(0, 27, 0, 105,
                new int[]{0xFF9A9DA0, 0xFF666A6E, 0xFF25292D, 0xFF101317, 0xFF30353A},
                new float[]{0f, .18f, .55f, .82f, 1f}, Shader.TileMode.CLAMP));
        c.drawRoundRect(4, 27, 509, 129, 17, 17, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.4f);
        p.setColor(0xFF8B9095);
        c.drawRoundRect(4.7f, 27.7f, 508.3f, 128.5f, 16, 16, p);
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, 29, 0, 60, 0x55FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawRoundRect(7, 29, 506, 65, 13, 13, p);
        p.setShader(null);

        // Month title, shifted right to leave a dedicated previous-month arrow.
        String[] months = {"янв.", "февр.", "мар.", "апр.", "мая", "июня",
                "июля", "авг.", "сент.", "окт.", "нояб.", "дек."};
        p.setColor(Color.WHITE);
        p.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        p.setTextSize(29);
        p.setTextAlign(Paint.Align.LEFT);
        p.setShadowLayer(2.2f, 0, 1.5f, 0xCC000000);
        c.drawText(months[month.get(Calendar.MONTH)] + " " + month.get(Calendar.YEAR) + " г.", 160, 81, p);
        p.clearShadowLayer();

        // Previous arrow at left; next arrow at right. Both have matching beveled strokes.
        p.setColor(0xFF73787D);
        p.setStrokeWidth(1.2f);
        c.drawLine(143, 30, 143, 101, p);
        c.drawLine(438, 30, 438, 101, p);
        p.setColor(0xFFE7EAED);
        p.setStrokeWidth(5.2f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        Path left = new Path();
        left.moveTo(126, 59); left.lineTo(110, 76); left.lineTo(126, 93);
        c.drawPath(left, p);
        Path right = new Path();
        right.moveTo(468, 59); right.lineTo(485, 76); right.lineTo(468, 93);
        c.drawPath(right, p);
        p.setStrokeCap(Paint.Cap.BUTT);

        p.setColor(0xFF050608);
        c.drawRect(4, 102, 509, 128, p);
        p.setColor(0xFF555A60);
        p.setStrokeWidth(1);
        c.drawLine(4, 102, 509, 102, p);
        c.drawLine(4, 127, 509, 127, p);
        String[] days = {"ВС", "ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ"};
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        p.setTextSize(21);
        p.setColor(0xFFF0F1F2);
        for (int i = 0; i < 7; i++) c.drawText(days[i], 40.5f + i * 72.8f, 121, p);
    }

    private Bitmap draw(Calendar month, Calendar real) {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

        // Smoked transparent glass body; wallpaper remains visible but subdued.
        p.setShader(new LinearGradient(0, 28, 0, 750,
                new int[]{0xB916202A, 0xA91C2936, 0xB014202D},
                new float[]{0f, .52f, 1f}, Shader.TileMode.CLAMP));
        c.drawRoundRect(3, 27, 510, 750, 17, 17, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.2f);
        p.setShader(new LinearGradient(0, 28, 0, 750,
                new int[]{0xFF9BA2A8, 0xFF343D46, 0xFF111820}, null, Shader.TileMode.CLAMP));
        c.drawRoundRect(3.5f, 27.5f, 509.5f, 750, 17, 17, p);
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        header(c, p, month);

        float top = 128, rowH = 97.5f, left = 4, colW = 72.14f;
        // A subtle inner glass tint and individual cell panes.
        p.setShader(new LinearGradient(0, top, 0, top + rowH * 6,
                new int[]{0x1CFFFFFF, 0x080A1420, 0x161B2A38}, null, Shader.TileMode.CLAMP));
        c.drawRect(left, top, 509, top + rowH * 6, p);
        p.setShader(null);
        for (int r = 0; r < 6; r++) {
            p.setColor((r % 2 == 0) ? 0x0D9CB6CE : 0x0B020A13);
            c.drawRect(left, top + r * rowH, 509, top + (r + 1) * rowH, p);
        }

        // Strong, crisp dark grid like the reference, with a fine glass highlight on one edge.
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setColor(0xB900080F);
        p.setStrokeWidth(1.55f);
        for (int col = 1; col < 7; col++) {
            float x = left + col * colW;
            c.drawLine(x, top, x, top + rowH * 6, p);
        }
        for (int r = 1; r < 6; r++) {
            float y = top + r * rowH;
            c.drawLine(left, y, 509, y, p);
        }
        p.setColor(0x477E8D9A);
        p.setStrokeWidth(.75f);
        for (int col = 1; col < 7; col++) {
            float x = left + col * colW + 1.1f;
            c.drawLine(x, top + 1, x, top + rowH * 6 - 1, p);
        }
        for (int r = 1; r < 6; r++) {
            float y = top + r * rowH + 1.1f;
            c.drawLine(left + 1, y, 508, y, p);
        }
        p.setColor(0xAA080E14);
        p.setStrokeWidth(1.4f);
        c.drawRect(left, top, 509, top + rowH * 6, p);
        p.setStyle(Paint.Style.FILL);

        Calendar first = (Calendar) month.clone();
        first.set(Calendar.DAY_OF_MONTH, 1);
        first.add(Calendar.DAY_OF_MONTH, -(first.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY));
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(40);
        p.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        for (int k = 0; k < 42; k++) {
            Calendar d = (Calendar) first.clone();
            d.add(Calendar.DAY_OF_MONTH, k);
            int col = k % 7, row = k / 7;
            float x = 40.5f + col * 72.8f;
            float y = top + row * rowH + rowH * .36f;
            boolean in = d.get(Calendar.MONTH) == month.get(Calendar.MONTH);
            boolean today = d.get(Calendar.YEAR) == real.get(Calendar.YEAR)
                    && d.get(Calendar.DAY_OF_YEAR) == real.get(Calendar.DAY_OF_YEAR);
            if (today) today(c, x, y, p);
            p.setColor(in ? 0xFFF4F5F6 : 0xFFAEB7C0);
            p.setShadowLayer(1.2f, 0, 1, 0x66000000);
            c.drawText(Integer.toString(d.get(Calendar.DAY_OF_MONTH)), x, y + 13, p);
            p.clearShadowLayer();
        }

        tear(c, real, p);
        // Thick lower metallic lip with a dark underside and a narrow top highlight.
        p.setShader(new LinearGradient(0, 738, 0, 756,
                new int[]{0xFF111820, 0xFF656D74, 0xFF252C33, 0xFF080C11},
                null, Shader.TileMode.CLAMP));
        c.drawRoundRect(4, 738, 509, 752, 7, 7, p);
        p.setShader(null);
        p.setColor(0x887F8992);
        p.setStrokeWidth(1.1f);
        c.drawLine(10, 739, 503, 739, p);
        p.setColor(0xE6090D12);
        c.drawRoundRect(7, 748, 506, 755, 4, 4, p);
        return b;
    }

    private void today(Canvas c, float x, float y, Paint p) {
        RectF r = new RectF(x - 32, y - 47, x + 32, y + 47);
        p.setShadowLayer(4, 1, 3, 0xB9000000);
        p.setShader(new LinearGradient(r.left, r.top, r.left, r.bottom,
                new int[]{0xFF999999, 0xFF555555, 0xFF080808}, null, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, 9, 9, p);
        p.clearShadowLayer();
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.2f);
        p.setColor(0xFFB2B5B8);
        c.drawRoundRect(r, 9, 9, p);
        p.setStrokeWidth(1);
        p.setColor(0xFF171B20);
        c.drawRoundRect(r.left + 3, r.top + 3, r.right - 3, r.bottom - 3, 7, 7, p);
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, r.top, 0, r.top + 25,
                0x77FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawRoundRect(r.left + 4, r.top + 3, r.right - 4, r.top + 27, 6, 6, p);
        p.setShader(null);
    }

    private void tear(Canvas c, Calendar now, Paint p) {
        c.save();
        c.rotate(12, 52, 53);

        // Steel binder rings with dark outer contour and bright metallic glints.
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(5.2f);
        p.setColor(0xFF111519);
        c.drawArc(24, -17, 44, 34, 180, 180, false, p);
        c.drawArc(76, -17, 96, 34, 180, 180, false, p);
        p.setStrokeWidth(2.5f);
        p.setColor(0xFFDCE1E5);
        c.drawArc(26, -16, 42, 32, 183, 174, false, p);
        c.drawArc(78, -16, 94, 32, 183, 174, false, p);
        p.setStrokeWidth(1.1f);
        p.setColor(0xFF626A71);
        c.drawArc(29, -13, 39, 28, 185, 170, false, p);
        c.drawArc(81, -13, 91, 28, 185, 170, false, p);

        // Several offset sheets create the layered, curled paper silhouette.
        p.setStyle(Paint.Style.FILL);
        Path shadow = new Path();
        shadow.moveTo(-7, 16); shadow.lineTo(110, 19); shadow.lineTo(100, 113); shadow.lineTo(-13, 82);
        shadow.close();
        p.setShadowLayer(9, 5, 8, 0xE8000000);
        p.setColor(0xFF07090B);
        c.drawPath(shadow, p);
        p.clearShadowLayer();

        Path back = new Path();
        back.moveTo(-4, 12); back.lineTo(108, 15); back.lineTo(99, 108); back.lineTo(-10, 77);
        back.close();
        p.setShader(new LinearGradient(0, 12, 0, 109,
                new int[]{0xFF858B90, 0xFF41474D, 0xFF111519}, null, Shader.TileMode.CLAMP));
        c.drawPath(back, p);
        p.setShader(null);

        Path middle = new Path();
        middle.moveTo(-2, 8); middle.lineTo(105, 12); middle.lineTo(96, 103); middle.lineTo(-8, 72);
        middle.close();
        p.setShader(new LinearGradient(0, 8, 0, 104,
                new int[]{0xFFFFFFFF, 0xFFE5E7E9, 0xFFB8BEC3}, null, Shader.TileMode.CLAMP));
        c.drawPath(middle, p);
        p.setShader(null);

        // Main page: skewed white paper, not a rectangular sticker.
        Path page = new Path();
        page.moveTo(-1, 5); page.lineTo(104, 10); page.lineTo(94, 97); page.lineTo(-7, 68);
        page.close();
        p.setShader(new LinearGradient(0, 7, 0, 99,
                new int[]{0xFFFFFFFF, 0xFFF7F7F7, 0xFFD9DDE0}, null, Shader.TileMode.CLAMP));
        c.drawPath(page, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.1f);
        p.setColor(0xFFAEB4B9);
        c.drawPath(page, p);
        p.setStyle(Paint.Style.FILL);

        // Red month tab with the slanted lower edge and glossy red finish.
        Path red = new Path();
        red.moveTo(-1, 5); red.lineTo(104, 10); red.lineTo(99, 43); red.lineTo(-5, 35);
        red.close();
        p.setShader(new LinearGradient(0, 4, 0, 46,
                new int[]{0xFFFF4147, 0xFFE51D27, 0xFFB30D17}, null, Shader.TileMode.CLAMP));
        c.drawPath(red, p);
        p.setShader(null);
        p.setColor(0xFF8E0C14);
        p.setStrokeWidth(1.1f);
        c.drawLine(-5, 35, 99, 43, p);
        p.setColor(0x77FFFFFF);
        p.setStrokeWidth(1.5f);
        c.drawLine(8, 9, 96, 14, p);

        String[] shortMonths = {"ЯНВ.", "ФЕВ.", "МАР.", "АПР.", "МАЙ.", "ИЮН.",
                "ИЮЛ.", "АВГ.", "СЕН.", "ОКТ.", "НОЯ.", "ДЕК."};
        p.setColor(Color.WHITE);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        p.setTextSize(16);
        p.setShadowLayer(1.7f, 0, 1, 0xAA000000);
        c.drawText(shortMonths[now.get(Calendar.MONTH)], 49, 31, p);
        p.clearShadowLayer();

        // Bold black date with a slight print shadow.
        p.setTextSize(48);
        p.setColor(0x44000000);
        c.drawText(Integer.toString(now.get(Calendar.DAY_OF_MONTH)), 51, 84, p);
        p.setColor(0xFF08090A);
        c.drawText(Integer.toString(now.get(Calendar.DAY_OF_MONTH)), 49, 82, p);
        c.restore();
    }
}
