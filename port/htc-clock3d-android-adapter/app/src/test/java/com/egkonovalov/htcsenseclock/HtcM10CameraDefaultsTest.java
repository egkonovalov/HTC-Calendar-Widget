package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import static org.junit.Assert.*;

public class HtcM10CameraDefaultsTest {
    @Test public void constructorDefaultsMatchNativeCameraProperties() {
        assertFalse(HtcM10CameraDefaults.ORTHOGRAPHIC);
        assertEquals(0.0f, HtcM10CameraDefaults.HORIZONTAL_FOV_DEGREES, 0.0f);
        assertEquals(45.0f, HtcM10CameraDefaults.VERTICAL_FOV_DEGREES, 0.0f);
        assertEquals(0.1f, HtcM10CameraDefaults.NEAR_CLIP, 0.000001f);
        assertEquals(2.0f, HtcM10CameraDefaults.FAR_CLIP, 0.0f);
    }

    @Test public void constructorViewportIsEightHundredByFourHundredEighty() {
        assertArrayEquals(new float[]{0f, 0f, 800f, 480f},
                HtcM10CameraDefaults.viewport(), 0.0f);
        assertEquals(800.0f, HtcM10CameraDefaults.viewportWidth(), 0.0f);
        assertEquals(480.0f, HtcM10CameraDefaults.viewportHeight(), 0.0f);
        assertEquals(5f / 3f, HtcM10CameraDefaults.viewportAspectRatio(), 0.000001f);
    }

    @Test public void viewportIsReturnedAsDefensiveCopy() {
        float[] viewport = HtcM10CameraDefaults.viewport();
        viewport[2] = 1f;
        assertEquals(800f, HtcM10CameraDefaults.viewport()[2], 0.0f);
    }

    @Test public void zeroHorizontalFovIsNotTreatedAsConfigured() {
        assertFalse(HtcM10CameraDefaults.hasHorizontalFovDefault());
    }
}
