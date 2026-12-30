package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import static org.junit.Assert.*;

public class HtcM10NativeFloatRadixSortTest {
    @Test public void sortsRawFloatBitsAsUnsignedIntegers() {
        float[] keys = { 1.0f, 0.0f, -1.0f, 2.0f };
        int[] payload = { 10, 20, 30, 40 };
        // Native RadixSortF_8 does not use Float.compare: negative IEEE-754
        // bit patterns sort after positive patterns in unsigned bit order.
        assertArrayEquals(new int[] { 20, 10, 40, 30 },
                HtcM10NativeFloatRadixSort.order(keys, payload));
    }

    @Test public void preservesInputOrderForEqualRawKeys() {
        float[] keys = { 4.0f, 1.0f, 4.0f, 1.0f, 4.0f };
        int[] payload = { 7, 8, 9, 10, 11 };
        assertArrayEquals(new int[] { 8, 10, 7, 9, 11 },
                HtcM10NativeFloatRadixSort.order(keys, payload));
    }

    @Test public void handlesEmptyAndSingleElementInputs() {
        assertArrayEquals(new int[0],
                HtcM10NativeFloatRadixSort.order(new float[0], new int[0]));
        assertArrayEquals(new int[] { 42 },
                HtcM10NativeFloatRadixSort.order(new float[] { -0.0f }, new int[] { 42 }));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsMismatchedArrays() {
        HtcM10NativeFloatRadixSort.order(new float[] { 1.0f }, new int[0]);
    }
}
