package com.egkonovalov.htcsenseclock;

/**
 * Native CameraGL2 view and perspective matrices for the default device camera.
 * Matrices use the same column-major 4x4 layout as Fusion Matrix4/OpenGL.
 */
public final class HtcM10CameraMatrices {
    public static final class ProjectedPoint {
        public final float x;
        public final float y;
        public final float depth;
        public final float clipW;
        public final boolean insideClipVolume;

        private ProjectedPoint(float x, float y, float depth,
                               float clipW, boolean insideClipVolume) {
            this.x = x;
            this.y = y;
            this.depth = depth;
            this.clipW = clipW;
            this.insideClipVolume = insideClipVolume;
        }
    }

    private final HtcM10DeviceCameraSetup camera;
    private final float[] position;

    public HtcM10CameraMatrices(HtcM10DeviceCameraSetup camera) {
        if (camera == null) throw new IllegalArgumentException("camera is required");
        this.camera = camera;
        this.position = camera.cameraPosition();
    }

    /** Inverse of the identity-rotation CameraGL2 world transform. */
    public float[] viewMatrix() {
        float[] matrix = identity();
        matrix[12] = -position[0];
        matrix[13] = -position[1];
        matrix[14] = -position[2];
        return matrix;
    }

    /** CameraGL2::CalculateProjection() perspective branch, column-major. */
    public float[] projectionMatrix() {
        float[] matrix = new float[16];
        float verticalRadians = (float) Math.toRadians(
                camera.verticalFovDegrees());
        float f = 1.0f / (float) Math.tan(verticalRadians * 0.5f);
        float[] viewport = camera.viewport();
        float width = viewport[2] - viewport[0];
        float height = viewport[3] - viewport[1];
        float aspect = width / height;
        float near = camera.nearClip();
        float far = camera.farClip();

        matrix[0] = f / aspect;
        matrix[5] = f;
        matrix[10] = (far + near) / (near - far);
        matrix[11] = -1.0f;
        matrix[14] = (2.0f * far * near) / (near - far);
        return matrix;
    }

    public float[] cameraPosition() { return position.clone(); }
    public int widthPixels() { return camera.widthPixels(); }
    public int heightPixels() { return camera.heightPixels(); }

    /** Unnormalized world-space ray direction through a top-left-origin device pixel. */
    public float[] rayDirectionForPixel(float pixelX, float pixelY) {
        if (!Float.isFinite(pixelX) || !Float.isFinite(pixelY))
            throw new IllegalArgumentException("finite pixel coordinates required");
        float ndcX = 2.0f * pixelX / camera.widthPixels() - 1.0f;
        float ndcY = 1.0f - 2.0f * pixelY / camera.heightPixels();
        float[] projection = projectionMatrix();
        if (projection[0] == 0.0f || projection[5] == 0.0f)
            throw new IllegalStateException("camera projection is singular");
        return new float[]{ndcX / projection[0], ndcY / projection[5], -1.0f};
    }

    public float cameraSpaceX(float worldX) { return worldX - position[0]; }
    public float cameraSpaceY(float worldY) { return worldY - position[1]; }
    public float cameraSpaceZ(float worldZ) { return worldZ - position[2]; }

    /** Returns homogeneous OpenGL clip coordinates [x,y,z,w] for a world point. */
    public float[] clipCoordinates(float worldX, float worldY, float worldZ) {
        float cameraX = worldX - position[0];
        float cameraY = worldY - position[1];
        float cameraZ = worldZ - position[2];
        float[] projection = projectionMatrix();
        return new float[] {
                projection[0] * cameraX,
                projection[5] * cameraY,
                projection[10] * cameraZ + projection[14],
                -cameraZ
        };
    }

    /** Projects an M10 world point into top-left-origin device pixels. */
    public ProjectedPoint project(float worldX, float worldY, float worldZ) {
        float cameraX = worldX - position[0];
        float cameraY = worldY - position[1];
        float cameraZ = worldZ - position[2];
        float[] projection = projectionMatrix();

        float clipX = projection[0] * cameraX;
        float clipY = projection[5] * cameraY;
        float clipZ = projection[10] * cameraZ + projection[14];
        float clipW = -cameraZ;
        if (clipW == 0.0f) {
            return new ProjectedPoint(Float.NaN, Float.NaN, Float.NaN,
                    clipW, false);
        }

        float ndcX = clipX / clipW;
        float ndcY = clipY / clipW;
        float ndcZ = clipZ / clipW;
        float x = (ndcX + 1.0f) * 0.5f * camera.widthPixels();
        float y = (1.0f - ndcY) * 0.5f * camera.heightPixels();
        float depth = (ndcZ + 1.0f) * 0.5f;
        boolean inside = clipW > 0.0f
                && ndcX >= -1.0f && ndcX <= 1.0f
                && ndcY >= -1.0f && ndcY <= 1.0f
                && ndcZ >= -1.0f && ndcZ <= 1.0f;
        return new ProjectedPoint(x, y, depth, clipW, inside);
    }

    private static float[] identity() {
        return new float[] {
                1, 0, 0, 0,
                0, 1, 0, 0,
                0, 0, 1, 0,
                0, 0, 0, 1
        };
    }
}
