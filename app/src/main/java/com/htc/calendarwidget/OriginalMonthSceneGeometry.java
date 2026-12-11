package com.htc.calendarwidget;

/**
 * Geometry recovered from the original HTC M10 Calendar_4x4_ListItem scene.
 *
 * Coordinates are expressed in the scene's 505 x 624 logical canvas. Keeping
 * this model independent from Android lets JVM tests verify date-cell mapping
 * and lets the bitmap renderer scale the original scene without accumulating
 * rounding errors from widget pixel dimensions.
 */
public final class OriginalMonthSceneGeometry {
    public static final float SCENE_WIDTH = 505f;
    public static final float SCENE_HEIGHT = 624f;
    public static final int COLUMNS = 7;
    public static final int ROWS = 6;
    public static final float CELL_CENTER_X = 36.5f;
    public static final float CELL_CENTER_Y = 52f;
    public static final float COLUMN_PITCH = 73f;
    public static final float ROW_PITCH = 104f;
    public static final float HIT_RADIUS_X = COLUMN_PITCH / 2f;
    public static final float HIT_RADIUS_Y = ROW_PITCH / 2f;

    private OriginalMonthSceneGeometry() { }

    public static float centerX(int column) {
        checkColumn(column);
        return CELL_CENTER_X + column * COLUMN_PITCH;
    }

    public static float centerY(int row) {
        checkRow(row);
        return CELL_CENTER_Y + row * ROW_PITCH;
    }

    /**
     * Returns the original 0..41 date-cell index, or -1 outside the 42-cell
     * date grid. The grid occupies x=[0,505), y=[0,624) in scene coordinates.
     */
    public static int hitTest(float x, float y) {
        if (Float.isNaN(x) || Float.isNaN(y)
                || x < 0f || x >= SCENE_WIDTH
                || y < 0f || y >= SCENE_HEIGHT) return -1;

        int column = Math.round((x - CELL_CENTER_X) / COLUMN_PITCH);
        int row = Math.round((y - CELL_CENTER_Y) / ROW_PITCH);
        if (column < 0 || column >= COLUMNS || row < 0 || row >= ROWS) return -1;

        float dx = Math.abs(x - centerX(column));
        float dy = Math.abs(y - centerY(row));
        return dx <= HIT_RADIUS_X && dy <= HIT_RADIUS_Y
                ? row * COLUMNS + column : -1;
    }

    /** Convert widget pixels to the source scene's logical coordinate space. */
    public static float toSceneX(float pixelX, float renderedWidth) {
        if (renderedWidth <= 0f) throw new IllegalArgumentException("renderedWidth must be > 0");
        return pixelX * SCENE_WIDTH / renderedWidth;
    }

    public static float toSceneY(float pixelY, float renderedHeight) {
        if (renderedHeight <= 0f) throw new IllegalArgumentException("renderedHeight must be > 0");
        return pixelY * SCENE_HEIGHT / renderedHeight;
    }

    private static void checkColumn(int column) {
        if (column < 0 || column >= COLUMNS) throw new IndexOutOfBoundsException("column=" + column);
    }

    private static void checkRow(int row) {
        if (row < 0 || row >= ROWS) throw new IndexOutOfBoundsException("row=" + row);
    }
}
