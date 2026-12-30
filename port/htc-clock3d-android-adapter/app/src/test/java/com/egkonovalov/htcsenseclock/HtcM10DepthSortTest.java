package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.*;

public class HtcM10DepthSortTest {
    @Test public void depthQueueDrawsFarObjectsBeforeNearObjects() {
        List<HtcM10DepthSort.Entry<String>> entries = Arrays.asList(
                new HtcM10DepthSort.Entry<>("near", 0, 0, true, "timeline", 2, -100f),
                new HtcM10DepthSort.Entry<>("far", 0, 1, true, "timeline", 2, -900f),
                new HtcM10DepthSort.Entry<>("middle", 0, 2, true, "timeline", 2, -400f));
        assertEquals(Arrays.asList("far", "middle", "near"), HtcM10DepthSort.order(entries));
    }

    @Test public void nativeComplementedFloatKeyPreservesBackToFrontDepthOrder() {
        int farKey = HtcM10NativeFloatRadixSort.cameraSpaceDepthKey(-900f);
        int nearKey = HtcM10NativeFloatRadixSort.cameraSpaceDepthKey(-100f);
        assertTrue(Integer.compareUnsigned(farKey, nearKey) < 0);
        assertEquals(~Float.floatToRawIntBits(-900f), farKey);
    }

    @Test public void nativeDepthKeyMatchesComplementedCameraZBitsAcrossNegativeDomain() {
        float[] depths = { -0.1f, -900f, -100f, -Float.MAX_VALUE, -Float.MIN_VALUE };
        int[] keys = new int[depths.length];
        for (int i = 0; i < depths.length; i++) {
            assertTrue("native queue accepts only negative camera Z", depths[i] < 0f);
            keys[i] = HtcM10NativeFloatRadixSort.cameraSpaceDepthKey(depths[i]);
            assertEquals(~Float.floatToRawIntBits(depths[i]), keys[i]);
        }
        // Farther negative camera-space Z must have the smaller unsigned key.
        assertTrue(Integer.compareUnsigned(
                HtcM10NativeFloatRadixSort.cameraSpaceDepthKey(-900f),
                HtcM10NativeFloatRadixSort.cameraSpaceDepthKey(-100f)) < 0);
        assertTrue(Integer.compareUnsigned(
                HtcM10NativeFloatRadixSort.cameraSpaceDepthKey(-Float.MAX_VALUE),
                HtcM10NativeFloatRadixSort.cameraSpaceDepthKey(-Float.MIN_VALUE)) < 0);
        // Both signed zero and positive Z fail the native strict-negative gate.
        assertFalse(-0.0f < 0f);
        assertFalse(0.0f < 0f);
        assertFalse(0.1f < 0f);
    }

    @Test public void duplicateNativeDepthKeysKeepOriginalQueueOrder() {
        List<HtcM10DepthSort.Entry<String>> entries = Arrays.asList(
                new HtcM10DepthSort.Entry<>("same-a", 0, 4, true, "timeline", 2, -12.5f),
                new HtcM10DepthSort.Entry<>("far", 0, 1, true, "timeline", 2, -900f),
                new HtcM10DepthSort.Entry<>("same-b", 0, 7, true, "timeline", 2, -12.5f),
                new HtcM10DepthSort.Entry<>("near", 0, 9, true, "timeline", 2, -1f));
        assertEquals(Arrays.asList("far", "same-a", "same-b", "near"),
                HtcM10DepthSort.order(entries));
    }

    @Test public void nonDepthSortedNodeFlushesQueueAndKeepsTraversalOrder() {
        List<HtcM10DepthSort.Entry<String>> entries = Arrays.asList(
                new HtcM10DepthSort.Entry<>("near-a", 0, 0, true, "timeline", 2, -100f),
                new HtcM10DepthSort.Entry<>("far-a", 0, 1, true, "timeline", 2, -900f),
                new HtcM10DepthSort.Entry<>("barrier", 0, 2, false, null, 0, -500f),
                new HtcM10DepthSort.Entry<>("near-b", 0, 3, true, "timeline", 2, -50f),
                new HtcM10DepthSort.Entry<>("far-b", 0, 4, true, "timeline", 2, -700f));
        assertEquals(Arrays.asList("far-a", "near-a", "barrier", "far-b", "near-b"),
                HtcM10DepthSort.order(entries));
    }

    @Test public void differentTimelineOrLevelFlushesCurrentQueue() {
        List<HtcM10DepthSort.Entry<String>> entries = Arrays.asList(
                new HtcM10DepthSort.Entry<>("first-near", 0, 0, true, "a", 2, -10f),
                new HtcM10DepthSort.Entry<>("first-far", 0, 1, true, "a", 2, -100f),
                new HtcM10DepthSort.Entry<>("second-near", 0, 2, true, "b", 3, -20f),
                new HtcM10DepthSort.Entry<>("second-far", 0, 3, true, "b", 3, -200f));
        assertEquals(Arrays.asList("first-far", "first-near", "second-far", "second-near"),
                HtcM10DepthSort.order(entries));
    }

    @Test public void layerOrderRemainsOuterOrdering() {
        List<HtcM10DepthSort.Entry<String>> entries = Arrays.asList(
                new HtcM10DepthSort.Entry<>("layer-2-near", 2, 0, true, "b", 1, -10f),
                new HtcM10DepthSort.Entry<>("layer-1-far", 1, 1, true, "a", 1, -100f),
                new HtcM10DepthSort.Entry<>("layer-2-far", 2, 2, true, "b", 1, -100f));
        assertEquals(Arrays.asList("layer-1-far", "layer-2-far", "layer-2-near"),
                HtcM10DepthSort.order(entries));
    }
}
