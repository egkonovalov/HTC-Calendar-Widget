package com.egkonovalov.htcsenseclock;

import java.util.List;

/**
 * Local-space Type-2 mask hit testing recovered from Fusion's
 * Mask::PointInMask implementation. MaskVertices is a triangle list:
 * each consecutive group of three Vector3 values is one triangle.
 */
public final class HtcM10MaskHitTester {
    private static final float EPSILON = 1.0e-4f;

    private HtcM10MaskHitTester() {}

    /**
     * Tests a point already transformed into the mask's local coordinate space.
     * The original half-size clock mask is serialized as Type 0, which native
     * Mask::Load promotes to runtime Type 2.
     */
    public static boolean containsLocalPoint(HtcM10SceneAssetLoader.Control mask,
                                             float frame, float x, float y, float z) {
        if (mask == null || !mask.isMask() || mask.maskRuntimeType() != 2) return false;
        List<float[][]> frames = mask.maskVertexFrames();
        if (frames.isEmpty()) return false;
        int frameIndex = selectKeyframeIndex(frame, mask.maskKeyframes(), frames.size());
        if (frameIndex < 0 || frameIndex >= frames.size()) return false;
        float[][] vertices = frames.get(frameIndex);
        if (vertices.length < 3 || vertices.length % 3 != 0) return false;
        for (int i = 0; i < vertices.length; i += 3) {
            if (containsTriangle(vertices[i], vertices[i + 1], vertices[i + 2], x, y, z))
                return true;
        }
        return false;
    }

    /** Native Mask::InternalUpdate selects the greatest keyframe time <= frame, clamped to the ends. */
    static int selectKeyframeIndex(float frame, float[] keyframes, int frameCount) {
        if (frameCount <= 0) return -1;
        if (keyframes == null || keyframes.length == 0 || Float.isNaN(frame)) return 0;
        int searchable = Math.min(keyframes.length, frameCount);
        int low = 0;
        int high = searchable - 1;
        int selected = 0;
        while (low <= high) {
            int middle = (low + high) >>> 1;
            if (frame < keyframes[middle]) {
                high = middle - 1;
            } else {
                selected = middle;
                low = middle + 1;
            }
        }
        return Math.min(selected, frameCount - 1);
    }

    private static boolean containsTriangle(float[] a, float[] b, float[] c,
                                             float x, float y, float z) {
        // The recovered clock mesh is planar in local Z. Reject points outside
        // that plane before applying the three oriented edge half-space tests.
        if (Math.abs(a[2] - b[2]) > EPSILON || Math.abs(a[2] - c[2]) > EPSILON
                || Math.abs(z - a[2]) > EPSILON) return false;
        float d0 = cross2(b[0] - a[0], b[1] - a[1], x - a[0], y - a[1]);
        float d1 = cross2(c[0] - b[0], c[1] - b[1], x - b[0], y - b[1]);
        float d2 = cross2(a[0] - c[0], a[1] - c[1], x - c[0], y - c[1]);
        boolean negative = d0 < -EPSILON || d1 < -EPSILON || d2 < -EPSILON;
        boolean positive = d0 > EPSILON || d1 > EPSILON || d2 > EPSILON;
        return !(negative && positive);
    }

    private static float cross2(float ax, float ay, float bx, float by) {
        return ax * by - ay * bx;
    }
}
