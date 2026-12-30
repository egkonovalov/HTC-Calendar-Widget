package com.htc.calendarwidget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.List;
import java.util.Locale;

/**
 * Portable raster renderer for the original HTC 4x4 month scene.
 *
 * The 505x624 logical grid and 42 cell centres come from the extracted M10
 * scene model. Artwork embedded in the source APK is loaded byte-for-byte;
 * only the unavailable Sense framework panel/divider textures are recreated
 * as simple gradients and hairlines.
 */
public final class OriginalMonthSceneRenderer {
    public static final int WIDTH = 505;
    public static final int HEIGHT = 624;
    // Keep the RemoteViews bitmap below Binder's 1 MiB transaction limit.
    public static final int OUTPUT_WIDTH = 360;
    public static final int OUTPUT_HEIGHT = 445;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

    public Bitmap render(Context context, List<OriginalMonthGrid.DayCell> cells) {
        return render(context, cells, null, null);
    }

    public Bitmap render(Context context, List<OriginalMonthGrid.DayCell> cells,
                         HtcLunarCalendar lunarCalendar, HtcLunarSymbols lunarSymbols) {
        if (cells == null || cells.size() != OriginalMonthGrid.CELL_COUNT) {
            throw new IllegalArgumentException("The original HTC scene requires 42 date cells");
        }

        // Prefer scene coordinates decoded from the byte-preserved M10 source.
        // Fixed geometry remains a safe fallback if the generated asset is absent.
        OriginalM10SceneModel m10Model = OriginalM10SceneModel.load(context);
        Bitmap bitmap = Bitmap.createBitmap(OUTPUT_WIDTH, OUTPUT_HEIGHT, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.scale(OUTPUT_WIDTH / (float) WIDTH, OUTPUT_HEIGHT / (float) HEIGHT);
        drawCellSurface(context, canvas);
        boolean showLunar = HtcLunarCalendarSettings.shouldShow(context);
        drawDateLayers(context, canvas, cells, lunarCalendar, lunarSymbols, showLunar, m10Model);
        drawSceneDividers(context, canvas);
        return bitmap;
    }


    /**
     * Rebuild the dynamic tear-off page shown in the original HTC header.
     * The previously working three-calendar build contains dedicated HTC flip-calendar
     * artwork. Use that exact asset as the page base instead of reusing the
     * unrelated launcher icon from the original package.
     */
    public Bitmap renderTearoffIcon(Context context, String monthLabel, int dayOfMonth) {
        // New Desire Launcher contains the original HTC tear-off page artwork
        // without a sample date. Print the live month/day directly on that page.
        Bitmap source = decodeNamed(context, "htc_new_desire_s3cal_icon");
        if (source == null) source = decodeNamed(context, "htc_new_desire_cal_icon");
        if (source != null) {
            // The original Calendar_4x4_ListView M10 header defines the
            // month and day labels as independent rotated FxTextLabel controls.
            // Render them at their decoded 126x110 scene coordinates rather
            // than applying a guessed rotation to both labels together.
            Bitmap result = Bitmap.createBitmap(source.getWidth(), source.getHeight(),
                    Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(result);
            Paint pagePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            canvas.drawBitmap(source, 0f, 0f, pagePaint);
            OriginalM10SceneModel model = OriginalM10SceneModel.load(context);
            OriginalM10SceneModel.SceneControl monthControl = model == null ? null
                    : model.findHeaderControl("textlabel.calendar_icon_01");
            OriginalM10SceneModel.SceneControl dayControl = model == null ? null
                    : model.findHeaderControl("textlabel.calendar_icon_02");
            drawTearoffLabel(canvas, monthControl,
                    monthLabel == null ? "" : monthLabel.toUpperCase(Locale.getDefault()),
                    68f, 29f, 14, Color.WHITE);
            drawTearoffLabel(canvas, dayControl, Integer.toString(dayOfMonth),
                    50f, 67f, 43, 0xFF101820);
            return result;
        }
        // Compatibility fallback for builds where the extracted source art is absent.
        Bitmap fallback = decode(context, R.drawable.htc_flip_calendar);
        if (fallback == null) return null;
        final int size = 84;
        Bitmap result = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);
        canvas.translate(6f, 6f);
        canvas.rotate(14f, 36f, 36f);
        Paint pagePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        pagePaint.setShadowLayer(3.5f, 1.5f, 2.5f, 0x99000000);
        canvas.drawBitmap(fallback, 0f, 0f, pagePaint);
        pagePaint.clearShadowLayer();
        Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(Color.WHITE);
        textPaint.setStyle(Paint.Style.FILL);
        canvas.drawRoundRect(new RectF(11.5f, 33.5f, 53.5f, 64f), 1.8f, 1.8f, textPaint);
        textPaint.setStyle(Paint.Style.STROKE);
        textPaint.setStrokeWidth(0.65f);
        textPaint.setColor(0xFF85898D);
        canvas.drawRoundRect(new RectF(11.5f, 33.5f, 53.5f, 64f), 1.8f, 1.8f, textPaint);
        textPaint.setStyle(Paint.Style.FILL);
        textPaint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(8.5f);
        canvas.drawText(monthLabel == null ? "" : monthLabel, 36f, 27f, textPaint);
        textPaint.setColor(0xFF101820);
        textPaint.setTextSize(dayOfMonth >= 10 ? 27f : 30f);
        canvas.drawText(Integer.toString(dayOfMonth), 32f, 59f, textPaint);
        canvas.drawBitmap(fallback, new Rect(48, 40, 72, 72),
                new RectF(48f, 40f, 72f, 72f),
                new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG));
        return result;
    }

    /** Text-only date overlay for the compact 4x1 base, which already contains its paper artwork. */
    public Bitmap renderCompactTearoffText(Context context, String monthLabel, int dayOfMonth) {
        final int width = 137;
        final int height = 135;
        Bitmap result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);
        OriginalM10SceneModel model = OriginalM10SceneModel.load(context);
        OriginalM10SceneModel.SceneControl monthControl = model == null ? null
                : model.findSceneControl("Calendar_4x1.m10", "textlabel.calendar_icon_01");
        OriginalM10SceneModel.SceneControl dayControl = model == null ? null
                : model.findSceneControl("Calendar_4x1.m10", "textlabel.calendar_icon_02");
        // Coordinates and font IDs are from the native 530x142 Calendar_4x1 scene.
        // The left tear-off artwork is staged at its original scene-unit scale.
        drawTearoffLabel(canvas, monthControl,
                monthLabel == null ? "" : monthLabel.toUpperCase(Locale.getDefault()),
                81.5f, 35.5f, 16, Color.WHITE);
        drawTearoffLabel(canvas, dayControl, Integer.toString(dayOfMonth),
                59.5f, 77.5f, 46, 0xFF101820);
        return result;
    }
    private static void drawTearoffLabel(Canvas canvas, OriginalM10SceneModel.SceneControl control,
                                         String text, float fallbackX, float fallbackY,
                                         int fallbackSize, int fallbackColor) {
        float x = control == null || control.position == null ? fallbackX : control.position[0];
        float y = control == null || control.position == null ? fallbackY : control.position[1];
        int size = control == null ? fallbackSize : control.fontSize;
        int color = fallbackColor;
        if (control != null && control.fontColor != null) {
            float[] rgba = control.fontColor;
            color = (Math.round(rgba[3] * 255f) << 24)
                    | (Math.round(rgba[0] * 255f) << 16)
                    | (Math.round(rgba[1] * 255f) << 8)
                    | Math.round(rgba[2] * 255f);
            int alpha = Math.round(((color >>> 24) & 255) * control.opacity);
            color = (color & 0x00FFFFFF) | (Math.max(0, Math.min(255, alpha)) << 24);
        }
        Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(color);
        textPaint.setTextSize(size);
        canvas.save();
        if (control != null && control.rotation != null) {
            canvas.rotate((float) Math.toDegrees(control.rotation[2]), x, y);
        }
        canvas.drawText(text, x, y + size * 0.35f, textPaint);
        canvas.restore();
    }
    /**
     * Render one frame of the original three-slot vertical month-list motion.
     * @param current month currently on screen
     * @param adjacent previous month for -1, next month for +1
     * @param progress 0..1 from the on-screen marker to the off-screen marker
     * @param direction -1 for previous month, +1 for next month
     */
    public Bitmap renderMonthListChangeFrame(Bitmap current, Bitmap adjacent,
                                             float progress, int direction) {
        if (current == null || adjacent == null) {
            throw new IllegalArgumentException("Both month bitmaps are required");
        }
        if (current.getWidth() != adjacent.getWidth()
                || current.getHeight() != adjacent.getHeight()) {
            throw new IllegalArgumentException("Month bitmaps must have equal dimensions");
        }
        if (direction != -1 && direction != 1) {
            throw new IllegalArgumentException("direction must be -1 or +1");
        }
        float t = Math.max(0f, Math.min(1f, progress));
        // Higher list indices are below the current item. The selected month
        // enters from the corresponding side as the current slot leaves.
        float sceneDelta = OriginalMonthListAnimation.transitionDelta(t, direction);
        float deltaY = sceneDelta * (current.getHeight() / (float) HEIGHT);
        int width = current.getWidth();
        int height = current.getHeight();
        Bitmap frame = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(frame);
        canvas.save();
        canvas.clipRect(0, 0, width, height);
        float adjacentY = direction > 0 ? deltaY + height : deltaY - height;
        Paint framePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        canvas.drawBitmap(adjacent, 0f, adjacentY, framePaint);
        canvas.drawBitmap(current, 0f, deltaY, framePaint);
        canvas.restore();
        return frame;
    }

    private void drawCellSurface(Context context, Canvas canvas) {
        // Use the exact HTC Sense 3D widget panel texture when it is available.
        // The resource is staged byte-for-byte from New Desire Launcher by CI.
        Bitmap originalPanel = decodeNamed(context, "htc_new_desire_s3cal_panel");
        if (originalPanel != null) {
            Paint layerPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            // The source panel is the complete 513x761 widget body. The M10
            // month-grid scene begins directly below the 121px top strip;
            // crop that exact 624px region instead of vertically squeezing
            // the header and rounded panel corners into the date grid.
            Rect gridPanelSource = new Rect(0, 121,
                    originalPanel.getWidth(), Math.min(744, originalPanel.getHeight()));
            canvas.drawBitmap(originalPanel, gridPanelSource,
                    new RectF(0f, 0f, WIDTH, HEIGHT), layerPaint);

            // Original HTC scene exports the six vertical separators as individual
            // 3px textures. Their names encode the source M10 x-coordinates.
            String[] vertical = {"77", "150", "223", "296", "368", "440"};
            for (String x : vertical) {
                Bitmap line = decodeNamed(context, "htc_new_desire_s3cal_vline_" + x);
                if (line == null) continue;
                float left = Float.parseFloat(x) - 1.5f;
                canvas.drawBitmap(line, null,
                        new RectF(left, 0f, left + 3f, HEIGHT), layerPaint);
            }
            Bitmap horizontal = decodeNamed(context, "htc_new_desire_s3cal_hline");
            if (horizontal != null) {
                for (int row = 1; row < OriginalMonthSceneGeometry.ROWS; row++) {
                    float top = row * OriginalMonthSceneGeometry.ROW_PITCH - 1.5f;
                    canvas.drawBitmap(horizontal, null,
                            new RectF(0f, top, WIDTH, top + 3f), layerPaint);
                }
            }
            return;
        }

        // Compatibility fallback for older extraction artifacts.
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        for (int row = 0; row < OriginalMonthSceneGeometry.ROWS; row++) {
            for (int col = 0; col < OriginalMonthSceneGeometry.COLUMNS; col++) {
                float left = col * OriginalMonthSceneGeometry.COLUMN_PITCH;
                float top = row * OriginalMonthSceneGeometry.ROW_PITCH;
                float right = Math.min(WIDTH, left + OriginalMonthSceneGeometry.COLUMN_PITCH);
                float bottom = Math.min(HEIGHT, top + OriginalMonthSceneGeometry.ROW_PITCH);
                int lift = (row == 0 ? 5 : 0) + ((col & 1) == 0 ? 1 : 0);
                paint.setShader(new LinearGradient(left, top, left, bottom,
                        new int[]{0xFF303030 + (lift << 16) + (lift << 8) + lift,
                                  0xFF1B1B1B, 0xFF080808},
                        new float[]{0f, 0.58f, 1f}, Shader.TileMode.CLAMP));
                canvas.drawRect(left, top, right, bottom, paint);
            }
        }
        paint.setShader(null);
    }

    private static Bitmap decodeNamed(Context context, String name) {
        int id = context.getResources().getIdentifier(name, "drawable", context.getPackageName());
        return id == 0 ? null : decode(context, id);
    }

    private void drawDateLayers(Context context, Canvas canvas,
                                List<OriginalMonthGrid.DayCell> cells,
                                HtcLunarCalendar lunarCalendar,
                                HtcLunarSymbols lunarSymbols,
                                boolean showLunar,
                                OriginalM10SceneModel m10Model) {
        Bitmap todayPlate = decodeNamed(context, "htc_new_desire_s3cal_today");
        if (todayPlate == null) todayPlate = decode(context, R.drawable.htc_calendar_today);
        Bitmap eventGreen = decodeNamed(context, "htc_new_desire_s3cal_ind_green");
        if (eventGreen == null) eventGreen = decode(context, R.drawable.htc_calendar_green_indicator);
        Bitmap eventGrey = decodeNamed(context, "htc_new_desire_s3cal_ind_grey");
        if (eventGrey == null) eventGrey = decode(context, R.drawable.htc_calendar_grey_indicator);

        paint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(24f);
        paint.setShadowLayer(1f, 0.6f, 0.8f, 0x7F000000);

        // Bitmap marker artwork must not inherit the date text's grey tint or shadow.
        // A separate neutral paint preserves the original indicator colours for every day.
        Paint markerPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        markerPaint.setColor(Color.WHITE);

        for (OriginalMonthGrid.DayCell day : cells) {
            float cx = m10Model == null
                    ? OriginalMonthSceneGeometry.centerX(day.column) : m10Model.centerX(day.column);
            float cy = m10Model == null
                    ? OriginalMonthSceneGeometry.centerY(day.row) : m10Model.centerY(day.row);

            if (day.today && todayPlate != null) {
                drawCentered(canvas, todayPlate, cx, cy,
                        m10Model == null ? 69f : m10Model.todayPlateWidth(),
                        m10Model == null ? 102f : m10Model.todayPlateHeight());
            }

            // The original MonthViewWidget sets each cell timeline to frame 10
            // when lunar mode is active (small date + lunar label), and frame 0
            // otherwise (large date only). Keep those two M10 text states distinct.
            boolean lunarLayout = showLunar;
            paint.setColor(day.inCurrentMonth
                    ? (m10Model == null ? Color.WHITE
                        : m10Model.textColor(lunarLayout
                            ? "textlabel.calendar_day_s" : "textlabel.calendar_day_b", Color.WHITE))
                    : 0xFFB7B7B7);
            paint.setTextSize(m10Model == null
                    ? (lunarLayout ? 22f : 24f)
                    : (lunarLayout ? m10Model.smallDayTextSize() : m10Model.dayTextSize()));
            float dayBaseline = m10Model == null
                    ? (lunarLayout ? -5.5f : 8f)
                    : (lunarLayout ? m10Model.smallDayTextBaselineOffset()
                                   : m10Model.dayTextBaselineOffset());
            // M10 child-label positions are stored relative to Calendar_Item_01.
            // Apply the same original local X offset to each repeated cell instance.
            float dayTextX = cx + (m10Model == null ? 0f
                    : (lunarLayout ? m10Model.smallDayTextOffsetX()
                                   : m10Model.dayTextOffsetX()));
            if (m10Model != null) {
                m10Model.applyTextShadow(paint,
                        lunarLayout ? "textlabel.calendar_day_s" : "textlabel.calendar_day_b",
                        0x7F000000);
            }
            canvas.drawText(Integer.toString(day.dayOfMonth), dayTextX, cy + dayBaseline, paint);

            if (showLunar && lunarCalendar != null && lunarSymbols != null) {
                String lunarLabel = lunarSymbols.labelFor(day.date, lunarCalendar);
                if (!lunarLabel.isEmpty()) {
                    paint.setTextSize(m10Model == null ? 16f : m10Model.lunarTextSize());
                    paint.setColor(day.inCurrentMonth
                            ? (m10Model == null ? Color.WHITE
                                : m10Model.textColor("textlabel.calendar_day_lunar", Color.WHITE))
                            : 0xFFB7B7B7);
                    paint.setShadowLayer(1f, 0.6f, 0.8f, 0x7F000000);
                    // The M10 calendar_day_lunar control is centred at cellY + 33
                    // with a 16-unit Droid Sans line; the baseline includes the M10 control's vertical-centre offset.
                    float lunarBaseline = m10Model == null ? 38.5f : m10Model.lunarTextBaselineOffset();
                    float lunarTextX = cx + (m10Model == null ? 0f : m10Model.lunarTextOffsetX());
                    if (m10Model != null) {
                        m10Model.applyTextShadow(paint, "textlabel.calendar_day_lunar", 0x7F000000);
                    }
                    canvas.drawText(lunarLabel, lunarTextX, cy + lunarBaseline, paint);
                    paint.setTextSize(24f);
                }
            }

            if (day.hasEvents) {
                Bitmap marker = day.today ? eventGreen : eventGrey;
                if (marker != null) {
                    // Use the dynamic-image control's original M10 position and integer Dimensions
                    // relative to its Calendar_Item parent.
                    float markerCenterX = cx + (m10Model == null
                            ? 22.5f : m10Model.eventIndicatorOffsetX());
                    float markerCenterY = cy + (m10Model == null
                            ? -39f : m10Model.eventIndicatorOffsetY());
                    float markerWidth = m10Model == null
                            ? 20f : m10Model.eventIndicatorWidth();
                    float markerHeight = m10Model == null
                            ? 20f : m10Model.eventIndicatorHeight();
                    RectF target = new RectF(markerCenterX - markerWidth / 2f,
                            markerCenterY - markerHeight / 2f,
                            markerCenterX + markerWidth / 2f,
                            markerCenterY + markerHeight / 2f);
                    canvas.drawBitmap(marker, null, target, markerPaint);
                }
            }
        }
        paint.clearShadowLayer();
    }

    private void drawSceneDividers(Context context, Canvas canvas) {
        paint.setShader(null);
        if (decodeNamed(context, "htc_new_desire_s3cal_panel") != null) {
            // Original HTC panel already carries the surface treatment and
            // separator artwork. Only retain the thin outer metal keyline.
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1f);
            paint.setColor(0xFF777777);
            canvas.drawRoundRect(new RectF(0.8f, 0.8f, WIDTH - 0.8f, HEIGHT - 0.8f),
                    4f, 4f, paint);
            paint.setStyle(Paint.Style.FILL);
            return;
        }
        paint.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT);
        paint.setStrokeWidth(1f);
        paint.setColor(0x665F5F5F);

        for (int col = 0; col <= OriginalMonthSceneGeometry.COLUMNS; col++) {
            float x = col * OriginalMonthSceneGeometry.COLUMN_PITCH;
            if (col == OriginalMonthSceneGeometry.COLUMNS) x = WIDTH - 0.5f;
            canvas.drawLine(x, 0, x, HEIGHT, paint);
        }
        for (int row = 0; row <= OriginalMonthSceneGeometry.ROWS; row++) {
            float y = row * OriginalMonthSceneGeometry.ROW_PITCH;
            if (row == OriginalMonthSceneGeometry.ROWS) y = HEIGHT - 0.5f;
            canvas.drawLine(0, y, WIDTH, y, paint);
        }
        paint.setColor(0xFF080808);
        paint.setStrokeWidth(1f);
        for (int col = 1; col < OriginalMonthSceneGeometry.COLUMNS; col++) {
            float x = col * OriginalMonthSceneGeometry.COLUMN_PITCH;
            canvas.drawLine(x + 1f, 0, x + 1f, HEIGHT, paint);
        }
        for (int row = 1; row < OriginalMonthSceneGeometry.ROWS; row++) {
            float y = row * OriginalMonthSceneGeometry.ROW_PITCH;
            canvas.drawLine(0, y + 1f, WIDTH, y + 1f, paint);
        }
        // The source preview has a narrow metallic outer lip and a dark inner
        // keyline around the complete grid, matching the Sense panel edge.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1f);
        paint.setColor(0xFF777777);
        canvas.drawRoundRect(new RectF(0.8f, 0.8f, WIDTH - 0.8f, HEIGHT - 0.8f),
                10f, 10f, paint);
        paint.setStrokeWidth(1f);
        paint.setColor(0xFF050505);
        canvas.drawRoundRect(new RectF(2f, 2f, WIDTH - 2f, HEIGHT - 2f),
                8.5f, 8.5f, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private static Bitmap decode(Context context, int resource) {
        try {
            return BitmapFactory.decodeResource(context.getResources(), resource);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static void drawCentered(Canvas canvas, Bitmap bitmap,
                                     float cx, float cy, float width, float height) {
        RectF target = new RectF(cx - width / 2f, cy - height / 2f,
                cx + width / 2f, cy + height / 2f);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        canvas.drawBitmap(bitmap, null, target, p);
    }
}
