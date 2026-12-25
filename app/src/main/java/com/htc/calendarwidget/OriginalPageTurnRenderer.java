package com.htc.calendarwidget;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Camera;

/**
 * Software page-turn frame renderer for the HTC month scene.
 *
 * The original M10 scene exposes the transition markers (empty_page,
 * main_page, up_to_down and down_to_up), but the exported transform report
 * does not contain keyframe curves. This renderer therefore provides a
 * deterministic, parameterized Android equivalent; it does not claim to
 * reproduce the proprietary Fusion interpolation curve.
 *
 * Call renderFrame repeatedly from a real View/Surface host. AppWidget
 * RemoteViews cannot display a continuous sequence of frames.
 */
public final class OriginalPageTurnRenderer {
    public static final int PREVIOUS_MONTH = -1;
    public static final int NEXT_MONTH = 1;

    private final Camera camera = new Camera();
    private final Matrix matrix = new Matrix();
    private final Paint bitmapPaint =
            new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    /**
     * Renders one page-turn frame. progress is clamped to [0,1].
     * direction: NEXT_MONTH turns the current page left; PREVIOUS_MONTH turns right.
     */
    public Bitmap renderFrame(Bitmap outgoing, Bitmap incoming,
                              float progress, int direction) {
        if (outgoing == null || incoming == null) {
            throw new IllegalArgumentException("Both page bitmaps are required");
        }
        if (direction != PREVIOUS_MONTH && direction != NEXT_MONTH) {
            throw new IllegalArgumentException("direction must be -1 or +1");
        }
        if (outgoing.getWidth() != incoming.getWidth()
                || outgoing.getHeight() != incoming.getHeight()) {
            throw new IllegalArgumentException("Page bitmaps must have equal dimensions");
        }

        float t = Math.max(0f, Math.min(1f, progress));
        float eased = t * t * (3f - 2f * t);
        int width = outgoing.getWidth();
        int height = outgoing.getHeight();
        Bitmap frame = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(frame);
        canvas.drawBitmap(incoming, 0f, 0f, bitmapPaint);

        // Rotate around the page's outside edge, as in a physical leaf turn.
        float hingeX = direction == NEXT_MONTH ? 0f : width;
        float angle = (direction == NEXT_MONTH ? -1f : 1f) * 180f * eased;
        camera.save();
        camera.rotateY(angle);
        camera.getMatrix(matrix);
        camera.restore();
        matrix.preTranslate(-hingeX, -height / 2f);
        matrix.postTranslate(hingeX, height / 2f);

        canvas.save();
        canvas.concat(matrix);
        canvas.drawBitmap(outgoing, 0f, 0f, bitmapPaint);
        canvas.restore();

        // A narrow moving fold shadow gives depth without altering source art.
        float fold = direction == NEXT_MONTH
                ? width * eased : width * (1f - eased);
        float shadowWidth = Math.max(2f, width * 0.055f);
        float left = Math.max(0f, fold - shadowWidth);
        float right = Math.min(width, fold + shadowWidth);
        if (right > left) {
            shadowPaint.setShader(new LinearGradient(left, 0f, right, 0f,
                    new int[]{0x00000000, 0x66000000, 0x00000000},
                    new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawRect(new RectF(left, 0f, right, height), shadowPaint);
            shadowPaint.setShader(null);
        }
        return frame;
    }
}
