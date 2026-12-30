package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import static org.junit.Assert.*;

public class HtcM10FrameSamplerTest {
    @Test public void scalarSamplesByAbsoluteFrame() {
        assertEquals(5f, HtcM10FrameSampler.scalar(
                new int[]{10, 20}, new float[]{0f, 10f}, 15f,
                FusionFxTimeMapFunction.LINEAR), 1e-6f);
    }

    @Test public void vectorHoldsOutsideDecodedKeyRange() {
        int[] frames = {5, 15};
        float[][] values = {{1f,2f,3f},{11f,12f,13f}};
        assertArrayEquals(values[0], HtcM10FrameSampler.vector3(
                frames, values, 0f, FusionFxTimeMapFunction.LINEAR), 0f);
        assertArrayEquals(values[1], HtcM10FrameSampler.vector3(
                frames, values, 99f, FusionFxTimeMapFunction.LINEAR), 0f);
    }

    @Test public void quaternionSamplerReturnsNormalizedResult() {
        float[] q = HtcM10FrameSampler.quaternion(
                new int[]{0, 10},
                new float[][]{{0f,0f,0f,1f},{0f,1f,0f,0f}},
                5f, FusionFxTimeMapFunction.LINEAR);
        float norm = (float)Math.sqrt(q[0]*q[0]+q[1]*q[1]+q[2]*q[2]+q[3]*q[3]);
        assertEquals(1f, norm, 1e-6f);
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsNonIncreasingFrames() {
        HtcM10FrameSampler.scalar(new int[]{4,4}, new float[]{0f,1f}, 4f,
                FusionFxTimeMapFunction.LINEAR);
    }
}
