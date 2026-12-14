package com.htc.calendarwidget;

import org.junit.Test;
import static org.junit.Assert.*;

public class OriginalMonthSceneGeometryTest {
    @Test public void originalM10FontIdsProvideExactTextSizes() {
        assertEquals(24, OriginalM10SceneModel.fontSizeFromFontId("Droid Sans24A", 12));
        assertEquals(22, OriginalM10SceneModel.fontSizeFromFontId("Droid Sans22A", 12));
        assertEquals(16, OriginalM10SceneModel.fontSizeFromFontId("Droid Sans16A", 12));
        assertEquals(12, OriginalM10SceneModel.fontSizeFromFontId("unknown", 12));
        assertEquals(12, OriginalM10SceneModel.fontSizeFromFontId("Droid Sans4A", 12));
    }

    @Test public void recoveredCellCentersMatchM10Scene() {
        assertEquals(36.5f, OriginalMonthSceneGeometry.centerX(0), 0.001f);
        assertEquals(474.5f, OriginalMonthSceneGeometry.centerX(6), 0.001f);
        assertEquals(52f, OriginalMonthSceneGeometry.centerY(0), 0.001f);
        assertEquals(572f, OriginalMonthSceneGeometry.centerY(5), 0.001f);
    }

    @Test public void everyRecoveredCellCenterMapsToItsOriginalIndex() {
        for (int row = 0; row < 6; row++) {
            for (int column = 0; column < 7; column++) {
                int expected = row * 7 + column;
                assertEquals(expected, OriginalMonthSceneGeometry.hitTest(
                        OriginalMonthSceneGeometry.centerX(column),
                        OriginalMonthSceneGeometry.centerY(row)));
            }
        }
    }

    @Test public void sceneEdgesAndHeaderDoNotHitDateCells() {
        assertEquals(-1, OriginalMonthSceneGeometry.hitTest(-1f, 52f));
        assertEquals(-1, OriginalMonthSceneGeometry.hitTest(505f, 52f));
        assertEquals(-1, OriginalMonthSceneGeometry.hitTest(36.5f, -1f));
        assertEquals(0, OriginalMonthSceneGeometry.hitTest(36.5f, 0f));
    }

    @Test public void widgetPixelsScaleBackToSceneCoordinates() {
        assertEquals(36.5f, OriginalMonthSceneGeometry.toSceneX(73f, 1010f), 0.001f);
        assertEquals(52f, OriginalMonthSceneGeometry.toSceneY(104f, 1248f), 0.001f);
    }

    @Test(expected = IllegalArgumentException.class)
    public void zeroWidthCannotBeScaled() {
        OriginalMonthSceneGeometry.toSceneX(10f, 0f);
    }
}
