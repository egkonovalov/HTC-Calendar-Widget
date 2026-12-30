package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import static org.junit.Assert.*;

public class HtcM10CameraMatricesTest {
    @Test public void defaultPerspectiveMapsSurfaceCornersToViewportCorners() {
        HtcM10CameraMatrices camera =
                new HtcM10CameraMatrices(HtcM10DeviceCameraSetup.create(800, 480));
        HtcM10CameraMatrices.ProjectedPoint topLeft = camera.project(0, 0, 0);
        HtcM10CameraMatrices.ProjectedPoint bottomRight = camera.project(800, 480, 0);
        HtcM10CameraMatrices.ProjectedPoint center = camera.project(400, 240, 0);

        assertEquals(0.0f, topLeft.x, 0.001f);
        assertEquals(0.0f, topLeft.y, 0.001f);
        assertEquals(800.0f, bottomRight.x, 0.001f);
        assertEquals(480.0f, bottomRight.y, 0.001f);
        assertEquals(400.0f, center.x, 0.001f);
        assertEquals(240.0f, center.y, 0.001f);
        assertTrue(topLeft.insideClipVolume);
        assertTrue(bottomRight.insideClipVolume);
    }

    @Test public void widgetSceneDimensionsMapToWidgetViewport() {
        HtcM10CameraMatrices camera =
                new HtcM10CameraMatrices(HtcM10DeviceCameraSetup.create(530, 344));
        HtcM10CameraMatrices.ProjectedPoint topLeft = camera.project(0, 0, 0);
        HtcM10CameraMatrices.ProjectedPoint bottomRight = camera.project(530, 344, 0);
        assertEquals(0.0f, topLeft.x, 0.001f);
        assertEquals(0.0f, topLeft.y, 0.001f);
        assertEquals(530.0f, bottomRight.x, 0.001f);
        assertEquals(344.0f, bottomRight.y, 0.001f);
    }

    @Test public void positiveSceneDepthMovesTowardCameraAndMagnifies() {
        HtcM10CameraMatrices camera =
                new HtcM10CameraMatrices(HtcM10DeviceCameraSetup.create(530, 344));
        HtcM10CameraMatrices.ProjectedPoint flat = camera.project(530, 172, 0);
        HtcM10CameraMatrices.ProjectedPoint raised = camera.project(530, 172, 80);
        assertTrue(raised.x > flat.x);
        assertTrue(raised.clipW < flat.clipW);
    }

    @Test public void viewMatrixIsInverseCameraTranslation() {
        HtcM10CameraMatrices camera =
                new HtcM10CameraMatrices(HtcM10DeviceCameraSetup.create(530, 344));
        float[] view = camera.viewMatrix();
        float[] position = HtcM10DeviceCameraSetup.create(530, 344).cameraPosition();
        assertEquals(-265.0f, view[12], 0.0f);
        assertEquals(-172.0f, view[13], 0.0f);
        assertEquals(-position[2], view[14], 0.0f);
        assertEquals(1.0f, view[0], 0.0f);
        assertEquals(1.0f, view[5], 0.0f);
        assertEquals(1.0f, view[10], 0.0f);
    }

    @Test public void projectionMatrixUsesOpenGlPerspectiveLayout() {
        HtcM10CameraMatrices camera =
                new HtcM10CameraMatrices(HtcM10DeviceCameraSetup.create(800, 480));
        float[] projection = camera.projectionMatrix();
        assertTrue(projection[0] > 0.0f);
        assertTrue(projection[5] < 0.0f);
        assertTrue(projection[10] < -1.0f);
        assertEquals(-1.0f, projection[11], 0.0f);
        assertEquals(0.0f, projection[15], 0.0f);
    }
}
