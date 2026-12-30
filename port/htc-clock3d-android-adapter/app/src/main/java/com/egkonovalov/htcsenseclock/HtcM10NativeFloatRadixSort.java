package com.egkonovalov.htcsenseclock;

/**
 * Java port of Fusion mode10 RadixSortF_8.
 *
 * <p>The native routine performs four stable least-significant-byte passes
 * over the raw IEEE-754 bit pattern. It sorts the key as an unsigned 32-bit
 * integer; it does not apply the usual sign-aware float-order transform.
 * Callers must therefore provide the same already-prepared key values as
 * GraphicsDevice::SortAndRender.</p>
 */
public final class HtcM10NativeFloatRadixSort {
    private HtcM10NativeFloatRadixSort() {}

    /** Native GraphicsDevice::Render(Node*) depth key: bitwise NOT of camera-space Z bits. */
    public static int cameraSpaceDepthKey(float cameraSpaceZ) {
        return ~Float.floatToRawIntBits(cameraSpaceZ);
    }

    /** Returns payload values in native unsigned-bit-key order. */
    public static int[] order(float[] keys, int[] payload) {
        if (keys == null || payload == null || keys.length != payload.length) {
            throw new IllegalArgumentException("keys and payload must have equal lengths");
        }
        final int length = keys.length;
        int[] result = payload.clone();
        if (length < 2) return result;

        int[] keyBits = new int[length];
        for (int i = 0; i < length; i++) {
            keyBits[i] = Float.floatToRawIntBits(keys[i]);
        }
        int[] tempBits = new int[length];
        int[] tempPayload = new int[length];
        int[] counts = new int[256];

        for (int shift = 0; shift < 32; shift += 8) {
            java.util.Arrays.fill(counts, 0);
            for (int bits : keyBits) counts[(bits >>> shift) & 0xff]++;
            int offset = 0;
            for (int i = 0; i < counts.length; i++) {
                int count = counts[i];
                counts[i] = offset;
                offset += count;
            }
            for (int i = 0; i < length; i++) {
                int bits = keyBits[i];
                int bucket = (bits >>> shift) & 0xff;
                int destination = counts[bucket]++;
                tempBits[destination] = bits;
                tempPayload[destination] = result[i];
            }
            int[] swapBits = keyBits;
            keyBits = tempBits;
            tempBits = swapBits;
            int[] swapPayload = result;
            result = tempPayload;
            tempPayload = swapPayload;
        }
        return result;
    }
}
