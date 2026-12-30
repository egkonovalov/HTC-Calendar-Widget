package com.egkonovalov.htcsenseclock;

/**
 * Exact Camera::Camera() property defaults recovered from the pinned
 * libmode10.so ARM/Thumb constructor at 0x44ef8.
 *
 * These are constructor defaults only. They are not asserted to be the
 * effective Rosie clock viewport or final host projection.
 */
public final class HtcM10CameraDefaults {
    private HtcM10CameraDefaults() {}

    public static final boolean ORTHOGRAPHIC = false;
    public static final float HORIZONTAL_FOV_DEGREES = 0.0f;
    public static final float VERTICAL_FOV_DEGREES = 45.0f;
    public static final float NEAR_CLIP = 0.1f;
    public static final float FAR_CLIP = 2.0f;

    private static final float VIEWPORT_LEFT = 0.0f;
    private static final float VIEWPORT_TOP = 0.0f;
    private static final float VIEWPORT_RIGHT = 800.0f;
    private static final float VIEWPORT_BOTTOM = 480.0f;

    public static float[] viewport() {
        return new float[] {
                VIEWPORT_LEFT, VIEWPORT_TOP, VIEWPORT_RIGHT, VIEWPORT_BOTTOM
        };
    }

    public static float viewportWidth() {
        return VIEWPORT_RIGHT - VIEWPORT_LEFT;
    }

    public static float viewportHeight() {
        return VIEWPORT_BOTTOM - VIEWPORT_TOP;
    }

    public static float viewportAspectRatio() {
        return viewportWidth() / viewportHeight();
    }

    public static boolean hasHorizontalFovDefault() {
        return HORIZONTAL_FOV_DEGREES > 0.0f;
    }
}
