package com.egkonovalov.htcsenseclock;

/**
 * Samples a decoded M10 curve at an absolute timeline frame.
 *
 * The arrays contain complete key samples only. Incomplete M10 terminal
 * records must remain metadata until their missing components are understood.
 * Playback easing is explicit because it belongs to the Fusion FX playback
 * operation, not to the frame_delta_to_next field.
 */
public final class HtcM10FrameSampler {
    private HtcM10FrameSampler() {}

    public static float scalar(int[] frames, float[] values, float frame,
                               FusionFxTimeMapFunction timeMap) {
        validate(frames, values == null ? -1 : values.length);
        for (float value : values) finite(value);
        int left = segment(frames, frame);
        if (left < 0) return values[0];
        if (left >= frames.length - 1) return values[values.length - 1];
        float t = (frame - frames[left]) / (float)(frames[left + 1] - frames[left]);
        return FusionFxTransformInterpolation.scalar(values[left], values[left + 1], t, timeMap);
    }

    public static float[] vector3(int[] frames, float[][] values, float frame,
                                  FusionFxTimeMapFunction timeMap) {
        validate(frames, values == null ? -1 : values.length);
        for (float[] value : values) length3(value);
        int left = segment(frames, frame);
        if (left < 0) return values[0].clone();
        if (left >= frames.length - 1) return values[values.length - 1].clone();
        float t = (frame - frames[left]) / (float)(frames[left + 1] - frames[left]);
        return FusionFxTransformInterpolation.vector3(values[left], values[left + 1], t, timeMap);
    }

    public static float[] quaternion(int[] frames, float[][] values, float frame,
                                     FusionFxTimeMapFunction timeMap) {
        validate(frames, values == null ? -1 : values.length);
        for (float[] value : values) length4(value);
        int left = segment(frames, frame);
        if (left < 0) return normalized(values[0]);
        if (left >= frames.length - 1) return normalized(values[values.length - 1]);
        float t = (frame - frames[left]) / (float)(frames[left + 1] - frames[left]);
        return FusionFxTransformInterpolation.quaternion(values[left], values[left + 1], t, timeMap);
    }

    private static int segment(int[] frames, float frame) {
        finite(frame);
        if (frame < frames[0]) return -1;
        for (int i = 0; i < frames.length - 1; i++) {
            if (frame < frames[i + 1]) return i;
        }
        return frames.length - 1;
    }

    private static void validate(int[] frames, int valueCount) {
        if (frames == null || frames.length == 0 || valueCount != frames.length) {
            throw new IllegalArgumentException("frames and values must be non-empty and equal length");
        }
        for (int i = 1; i < frames.length; i++) {
            if (frames[i] <= frames[i - 1]) {
                throw new IllegalArgumentException("keyframe positions must be strictly increasing");
            }
        }
    }

    private static void length3(float[] value) {
        if (value == null || value.length != 3) throw new IllegalArgumentException("expected vec3 key");
        for (float x : value) finite(x);
    }

    private static void length4(float[] value) {
        if (value == null || value.length != 4) throw new IllegalArgumentException("expected quaternion key");
        for (float x : value) finite(x);
    }

    private static float[] normalized(float[] value) {
        return FusionFxTransformInterpolation.quaternion(value, value, 0f,
                FusionFxTimeMapFunction.LINEAR);
    }

    private static void finite(float value) {
        if (!Float.isFinite(value)) throw new IllegalArgumentException("frame/key values must be finite");
    }
}
