package com.egkonovalov.htcsenseclock;

/**
 * Typed bridge from the Python M10 decoder's decoded_track.samples to the
 * frame sampler. Construct this from complete samples only; keep the decoder's
 * terminal object separately because it does not contain a complete value.
 */
public final class HtcM10DecodedTrack {
    public enum Kind { SCALAR, VECTOR3, QUATERNION }

    private final Kind kind;
    private final int[] frames;
    private final float[] scalars;
    private final float[][] vectors;

    private HtcM10DecodedTrack(Kind kind, int[] frames, float[] scalars, float[][] vectors) {
        this.kind = kind;
        this.frames = frames.clone();
        this.scalars = scalars == null ? null : scalars.clone();
        if (vectors == null) {
            this.vectors = null;
        } else {
            this.vectors = new float[vectors.length][];
            for (int i = 0; i < vectors.length; i++) this.vectors[i] = vectors[i].clone();
        }
    }

    public static HtcM10DecodedTrack scalar(int[] frames, float[] values) {
        validateFrames(frames, values == null ? -1 : values.length);
        for (float value : values) finite(value);
        return new HtcM10DecodedTrack(Kind.SCALAR, frames, values, null);
    }

    public static HtcM10DecodedTrack vector3(int[] frames, float[][] values) {
        validateFrames(frames, values == null ? -1 : values.length);
        for (float[] value : values) validateVector(value, 3);
        return new HtcM10DecodedTrack(Kind.VECTOR3, frames, null, values);
    }

    public static HtcM10DecodedTrack quaternion(int[] frames, float[][] values) {
        validateFrames(frames, values == null ? -1 : values.length);
        for (float[] value : values) validateVector(value, 4);
        return new HtcM10DecodedTrack(Kind.QUATERNION, frames, null, values);
    }

    public Kind kind() { return kind; }
    public int keyCount() { return frames.length; }
    public int[] frames() { return frames.clone(); }

    public float sampleScalar(float frame, FusionFxTimeMapFunction timeMap) {
        requireKind(Kind.SCALAR);
        return HtcM10FrameSampler.scalar(frames, scalars, frame, timeMap);
    }

    /** Hold the preceding keyframe; used by original HTC digit-surface opacity tracks. */
    public float sampleScalarStep(float frame) {
        requireKind(Kind.SCALAR);
        if(frames.length==0)return 0f;
        int selected=0;
        while(selected+1<frames.length&&frame>=frames[selected+1])selected++;
        return scalars[selected];
    }

    public float[] sampleVector3(float frame, FusionFxTimeMapFunction timeMap) {
        requireKind(Kind.VECTOR3);
        return HtcM10FrameSampler.vector3(frames, vectors, frame, timeMap);
    }

    public float[] sampleQuaternion(float frame, FusionFxTimeMapFunction timeMap) {
        requireKind(Kind.QUATERNION);
        return HtcM10FrameSampler.quaternion(frames, vectors, frame, timeMap);
    }

    private void requireKind(Kind expected) {
        if (kind != expected) throw new IllegalStateException("track is " + kind + ", not " + expected);
    }

    private static void validateFrames(int[] frames, int count) {
        if (frames == null || frames.length == 0 || count != frames.length)
            throw new IllegalArgumentException("non-empty frame/value arrays must have equal lengths");
        for (int i = 1; i < frames.length; i++)
            if (frames[i] <= frames[i - 1]) throw new IllegalArgumentException("frames must increase");
    }

    private static void validateVector(float[] value, int length) {
        if (value == null || value.length != length) throw new IllegalArgumentException("invalid vector length");
        for (float component : value) finite(component);
    }

    private static void finite(float value) {
        if (!Float.isFinite(value)) throw new IllegalArgumentException("track values must be finite");
    }
}
