package com.egkonovalov.htcsenseclock;

/**
 * Reproduces the default device camera setup performed by
 * GraphicsDeviceGL2::Initialize() in the original HTC GLES2 backend.
 *
 * The native device passes (50 mm viewing distance, 36 mm * height/width
 * physical vertical extent, pixel width, pixel height, true) to
 * Camera::SetupMillimeter(). Values here are the camera's actual device
 * initialization values, not Camera::Camera() constructor defaults.
 */
public final class HtcM10DeviceCameraSetup {
    public static final float VIEWING_DISTANCE_MM = 50.0f;
    public static final float PHYSICAL_WIDTH_MM = 36.0f;
    public static final float DEGREES_PER_RADIAN_NATIVE = 57.295780181884766f;

    private final int widthPixels;
    private final int heightPixels;
    private final float physicalHeightMm;
    private final float verticalFovDegrees;
    private final float[] viewport;

    private HtcM10DeviceCameraSetup(int widthPixels, int heightPixels) {
        if (widthPixels <= 0 || heightPixels <= 0) {
            throw new IllegalArgumentException("positive surface dimensions required");
        }
        this.widthPixels = widthPixels;
        this.heightPixels = heightPixels;
        this.physicalHeightMm = PHYSICAL_WIDTH_MM
                * ((float) heightPixels / (float) widthPixels);

        // Camera::SetupMillimeter: atan((physicalHeight / 2) / distance),
        // double the half-angle, then apply the native signed conversion.
        float halfAngleRadians = (float) Math.atan(
                (physicalHeightMm * 0.5f) / VIEWING_DISTANCE_MM);
        this.verticalFovDegrees = -((halfAngleRadians * 2.0f)
                * DEGREES_PER_RADIAN_NATIVE);

        // The native Rectangle is [left, top, right, bottom]. HTC stores
        // bottom as negative height to preserve its screen-space Y direction.
        this.viewport = new float[] {
                0.0f, 0.0f, (float) widthPixels, -(float) heightPixels
        };
    }

    public static HtcM10DeviceCameraSetup create(int widthPixels, int heightPixels) {
        return new HtcM10DeviceCameraSetup(widthPixels, heightPixels);
    }

    public int widthPixels() { return widthPixels; }
    public int heightPixels() { return heightPixels; }
    public float physicalHeightMm() { return physicalHeightMm; }
    public float verticalFovDegrees() { return verticalFovDegrees; }
    public float horizontalFovDegrees() { return 0.0f; }

    /**
     * Camera::SetupMillimeter(..., true) sets TransformNode.Position to
     * [width/2, height/2, tan(2 * atan(focalLengthPixels))].
     */
    public float[] cameraPosition() {
        float halfFovRadians = (float) Math.atan(
                (physicalHeightMm * 0.5f) / VIEWING_DISTANCE_MM);
        float focalLengthPixels = (heightPixels * 0.5f)
                / (float) Math.tan(halfFovRadians);
        float z = (float) Math.tan(2.0 * Math.atan(focalLengthPixels));
        return new float[] {
                widthPixels * 0.5f, heightPixels * 0.5f, z
        };
    }
    public boolean orthographic() { return false; }
    public float nearClip() { return HtcM10CameraDefaults.NEAR_CLIP; }
    public float farClip() { return 10000.0f; }
    public float[] viewport() { return viewport.clone(); }
}
