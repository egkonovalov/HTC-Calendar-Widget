package com.egkonovalov.htcsenseclock;

/**
 * Interpolates values between two fully decoded M10 keys.
 *
 * The caller supplies the normalized segment progress and the Fusion FX
 * time-map function selected by the playback call. M10's frame_delta_to_next
 * is used by the caller to locate the segment; it is not an easing identifier.
 *
 * Terminal records in the currently decoded M10 format are incomplete and
 * must not be passed here as full keys.
 */
public final class FusionFxTransformInterpolation {
    private static final double QUATERNION_EPSILON = 1e-8;

    private FusionFxTransformInterpolation() {}

    public static float scalar(float from, float to, float progress,
                               FusionFxTimeMapFunction timeMap) {
        requireFinite(from, "from");
        requireFinite(to, "to");
        float t = FusionFxTimeMap.map(timeMap, progress);
        return from + (to - from) * t;
    }

    public static float[] vector3(float[] from, float[] to, float progress,
                                  FusionFxTimeMapFunction timeMap) {
        requireLength(from, 3, "from");
        requireLength(to, 3, "to");
        float t = FusionFxTimeMap.map(timeMap, progress);
        return new float[] {
                from[0] + (to[0] - from[0]) * t,
                from[1] + (to[1] - from[1]) * t,
                from[2] + (to[2] - from[2]) * t
        };
    }

    /** Quaternion order is x,y,z,w, matching the decoded M10 Rotation samples. */
    public static float[] quaternion(float[] from, float[] to, float progress,
                                     FusionFxTimeMapFunction timeMap) {
        requireLength(from, 4, "from");
        requireLength(to, 4, "to");
        double t = FusionFxTimeMap.map(timeMap, progress);
        double[] a = normalize(from);
        double[] b = normalize(to);
        double dot = dot(a, b);

        // Use the shortest rotational arc. q and -q represent the same rotation.
        if (dot < 0.0) {
            dot = -dot;
            for (int i = 0; i < 4; i++) b[i] = -b[i];
        }
        dot = Math.max(-1.0, Math.min(1.0, dot));

        double[] out = new double[4];
        if (dot > 0.9995) {
            for (int i = 0; i < 4; i++) out[i] = a[i] + t * (b[i] - a[i]);
        } else {
            double theta = Math.acos(dot);
            double sinTheta = Math.sin(theta);
            double wa = Math.sin((1.0 - t) * theta) / sinTheta;
            double wb = Math.sin(t * theta) / sinTheta;
            for (int i = 0; i < 4; i++) out[i] = wa * a[i] + wb * b[i];
        }
        normalizeInPlace(out);
        return new float[] {(float) out[0], (float) out[1], (float) out[2], (float) out[3]};
    }

    private static double[] normalize(float[] q) {
        double[] out = new double[4];
        double norm2 = 0;
        for (int i = 0; i < 4; i++) {
            requireFinite(q[i], "quaternion");
            out[i] = q[i];
            norm2 += out[i] * out[i];
        }
        if (norm2 < QUATERNION_EPSILON) {
            throw new IllegalArgumentException("zero-length quaternion");
        }
        double inverse = 1.0 / Math.sqrt(norm2);
        for (int i = 0; i < 4; i++) out[i] *= inverse;
        return out;
    }

    private static void normalizeInPlace(double[] q) {
        double norm2 = dot(q, q);
        if (norm2 < QUATERNION_EPSILON) {
            throw new IllegalArgumentException("interpolated zero-length quaternion");
        }
        double inverse = 1.0 / Math.sqrt(norm2);
        for (int i = 0; i < 4; i++) q[i] *= inverse;
    }

    private static double dot(double[] a, double[] b) {
        double result = 0;
        for (int i = 0; i < 4; i++) result += a[i] * b[i];
        return result;
    }

    private static void requireLength(float[] value, int length, String name) {
        if (value == null || value.length != length) {
            throw new IllegalArgumentException(name + " must contain " + length + " values");
        }
        for (float component : value) requireFinite(component, name);
    }

    private static void requireFinite(float value, String name) {
        if (!Float.isFinite(value)) throw new IllegalArgumentException(name + " must be finite");
    }
}
