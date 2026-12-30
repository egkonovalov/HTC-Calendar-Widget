package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import static org.junit.Assert.*;

public class HtcM10DeviceCameraSetupTest {
    @Test public void defaultDeviceCameraUsesNativePhysicalScreenSetup() {
        HtcM10DeviceCameraSetup setup = HtcM10DeviceCameraSetup.create(800, 480);
        assertEquals(21.6f, setup.physicalHeightMm(), 0.0001f);
        assertEquals(-24.377267f, setup.verticalFovDegrees(), 0.0001f);
        assertEquals(0.0f, setup.horizontalFovDegrees(), 0.0f);
        assertFalse(setup.orthographic());
        assertEquals(0.1f, setup.nearClip(), 0.000001f);
        assertEquals(10000.0f, setup.farClip(), 0.0f);
        assertArrayEquals(new float[]{0f, 0f, 800f, -480f},
                setup.viewport(), 0.0f);
    }

    @Test public void widgetViewportUsesActualSurfaceDimensions() {
        HtcM10DeviceCameraSetup setup = HtcM10DeviceCameraSetup.create(530, 344);
        assertEquals(23.3660377f, setup.physicalHeightMm(), 0.0001f);
        assertEquals(-26.303584f, setup.verticalFovDegrees(), 0.0001f);
        assertArrayEquals(new float[]{0f, 0f, 530f, -344f},
                setup.viewport(), 0.0f);
    }

    @Test public void setupMillimeterComputesNativeCameraCenterAndDepth() {
        HtcM10DeviceCameraSetup setup = HtcM10DeviceCameraSetup.create(800, 480);
        float[] position = setup.cameraPosition();
        assertEquals(400.0f, position[0], 0.0f);
        assertEquals(240.0f, position[1], 0.0f);
        assertEquals(-0.0018f, position[2], 0.000001f);

        HtcM10DeviceCameraSetup widget =
                HtcM10DeviceCameraSetup.create(530, 344);
        float[] widgetPosition = widget.cameraPosition();
        assertEquals(265.0f, widgetPosition[0], 0.0f);
        assertEquals(172.0f, widgetPosition[1], 0.0f);
        assertEquals(-0.002716986f, widgetPosition[2], 0.000001f);
    }

    @Test public void cameraPositionIsReturnedAsFreshVector() {
        HtcM10DeviceCameraSetup setup = HtcM10DeviceCameraSetup.create(800, 480);
        float[] position = setup.cameraPosition();
        position[0] = 0.0f;
        assertEquals(400.0f, setup.cameraPosition()[0], 0.0f);
    }

    @Test public void viewportIsReturnedAsDefensiveCopy() {
        HtcM10DeviceCameraSetup setup = HtcM10DeviceCameraSetup.create(800, 480);
        float[] viewport = setup.viewport();
        viewport[2] = 0f;
        assertEquals(800f, setup.viewport()[2], 0.0f);
    }

    @Test(expected = IllegalArgumentException.class)
    public void zeroWidthIsRejected() {
        HtcM10DeviceCameraSetup.create(0, 480);
    }

    @Test(expected = IllegalArgumentException.class)
    public void zeroHeightIsRejected() {
        HtcM10DeviceCameraSetup.create(800, 0);
    }
}
