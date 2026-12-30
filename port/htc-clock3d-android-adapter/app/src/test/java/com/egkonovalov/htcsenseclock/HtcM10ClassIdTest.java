package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import static org.junit.Assert.*;

public class HtcM10ClassIdTest {
    @Test public void cameraClassIdMatchesNativeDjb2Hash() {
        assertEquals(0x2b4171ce, HtcM10ClassId.hash("Camera"));
        assertEquals(HtcM10ClassId.CAMERA, HtcM10ClassId.hash("Camera"));
    }

    @Test public void timelineClassIdMatchesNativeDjb2Hash() {
        assertEquals(0x19930c9c, HtcM10ClassId.hash("Timeline"));
        assertEquals(HtcM10ClassId.TIMELINE, HtcM10ClassId.hash("Timeline"));
    }

    @Test public void nativeIdsAlwaysClearTheSignBit() {
        assertEquals(5381, HtcM10ClassId.hash(""));
        assertTrue(HtcM10ClassId.hash("TransformNode") >= 0);
    }

    @Test(expected = IllegalArgumentException.class)
    public void nullNameIsRejected() {
        HtcM10ClassId.hash(null);
    }
}
