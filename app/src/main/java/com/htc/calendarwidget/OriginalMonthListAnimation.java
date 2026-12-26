package com.htc.calendarwidget;

/**
 * Exact Position keyframes for TBListItem_Calendar_month /
 * ListItemAnimations_month from Calendar_4x4_ListItem.m10.
 *
 * The three original markers are offscreen_first (0), onscreen_first (10),
 * and offscreen_last (20). The source timeline holds its final value through
 * frame 500. Values below are decoded from the original M10 float payload,
 * not fitted to a screenshot.
 */
public final class OriginalMonthListAnimation {
    public static final int OFFSCREEN_FIRST = 0;
    public static final int ONSCREEN_FIRST = 10;
    public static final int OFFSCREEN_LAST = 20;
    public static final int TIMELINE_END = 500;

    private static final float[] Y = {
            -377.5f,
            -348.987183f,
            -177.746521f,
            12.698968f,
            108.290955f,
            164.742538f,
            200.674835f,
            223.735168f,
            237.834183f,
            245.267975f,
            247.5f,
            275.964661f,
            446.931885f,
            637.074219f,
            732.512024f,
            788.873596f,
            824.749878f,
            847.771667f,
            861.849548f,
            869.269287f,
            871.5f
    };

    private OriginalMonthListAnimation() { }

    /** Returns the source timeline Y position at a frame in [0, 500]. */
    public static float sampleY(float frame) {
        float clamped = Math.max(0f, Math.min(TIMELINE_END, frame));
        if (clamped >= OFFSCREEN_LAST) return Y[OFFSCREEN_LAST];
        int lower = (int) Math.floor(clamped);
        float fraction = clamped - lower;
        return Y[lower] + (Y[lower + 1] - Y[lower]) * fraction;
    }

    /**
     * Returns the exact M10 list-item displacement from the on-screen marker.
     * Positive direction selects the next (higher-index) slot; negative selects previous.
     */
    public static float transitionDelta(float progress, int direction) {
        if (direction != -1 && direction != 1) {
            throw new IllegalArgumentException("direction must be -1 or +1");
        }
        float t = Math.max(0f, Math.min(1f, progress));
        float frame = direction > 0
                ? ONSCREEN_FIRST - t * ONSCREEN_FIRST
                : ONSCREEN_FIRST + t * (OFFSCREEN_LAST - ONSCREEN_FIRST);
        return sampleY(frame) - keyframeY(ONSCREEN_FIRST);
    }

    /** Returns the exact decoded Y value at one of the 21 source samples. */
    public static float keyframeY(int frame) {
        if (frame < OFFSCREEN_FIRST || frame > OFFSCREEN_LAST) {
            throw new IndexOutOfBoundsException("frame=" + frame);
        }
        return Y[frame];
    }
}
