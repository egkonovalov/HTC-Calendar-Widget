package com.htc.calendarwidget;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class OriginalMonthListAnimationTest {
    @Test public void preservesOriginalOffscreenAndOnscreenMarkers() {
        assertEquals(-377.5f, OriginalMonthListAnimation.keyframeY(0), 0.0001f);
        assertEquals(247.5f, OriginalMonthListAnimation.keyframeY(10), 0.0001f);
        assertEquals(871.5f, OriginalMonthListAnimation.keyframeY(20), 0.0001f);
    }

    @Test public void interpolatesBetweenTheOriginalDenseSamples() {
        float expected = (OriginalMonthListAnimation.keyframeY(9)
                + OriginalMonthListAnimation.keyframeY(10)) / 2f;
        assertEquals(expected, OriginalMonthListAnimation.sampleY(9.5f), 0.0001f);
    }

    @Test public void holdsTheLastSourceValueUntilTimelineEnd() {
        assertEquals(871.5f, OriginalMonthListAnimation.sampleY(20f), 0.0001f);
        assertEquals(871.5f, OriginalMonthListAnimation.sampleY(500f), 0.0001f);
        assertEquals(871.5f, OriginalMonthListAnimation.sampleY(700f), 0.0001f);
    }

    @Test public void nextMonthUsesOriginalUpwardListMotion() {
        assertEquals(0f, OriginalMonthListAnimation.transitionDelta(0f, 1), 0.0001f);
        assertEquals(-625f, OriginalMonthListAnimation.transitionDelta(1f, 1), 0.001f);
    }

    @Test public void previousMonthUsesOriginalDownwardListMotion() {
        assertEquals(0f, OriginalMonthListAnimation.transitionDelta(0f, -1), 0.0001f);
        assertEquals(624f, OriginalMonthListAnimation.transitionDelta(1f, -1), 0.001f);
    }

    @Test public void clampsFramesBeforeTimelineStart() {
        assertEquals(-377.5f, OriginalMonthListAnimation.sampleY(-10f), 0.0001f);
    }
}
