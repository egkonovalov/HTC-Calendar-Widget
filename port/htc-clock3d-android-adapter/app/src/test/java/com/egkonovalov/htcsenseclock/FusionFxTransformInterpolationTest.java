package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import static org.junit.Assert.*;

public class FusionFxTransformInterpolationTest {
    @Test public void scalarAndVectorUsePlaybackTimeMap() {
        assertEquals(5f, FusionFxTransformInterpolation.scalar(
                0f, 10f, .5f, FusionFxTimeMapFunction.LINEAR), 1e-6f);
        float[] v = FusionFxTransformInterpolation.vector3(
                new float[]{0f, 2f, 4f}, new float[]{10f, 12f, 14f},
                .5f, FusionFxTimeMapFunction.EASE_IN_QUAD);
        assertArrayEquals(new float[]{2.5f, 4.5f, 6.5f}, v, 1e-6f);
    }

    @Test public void quaternionSlerpProducesUnitQuaternion() {
        float[] q = FusionFxTransformInterpolation.quaternion(
                new float[]{0f, 0f, 0f, 1f},
                new float[]{0f, 1f, 0f, 0f},
                .5f, FusionFxTimeMapFunction.LINEAR);
        assertEquals(1f, (float)Math.sqrt(q[0]*q[0]+q[1]*q[1]+q[2]*q[2]+q[3]*q[3]), 1e-6f);
        assertEquals((float)Math.sqrt(.5), q[1], 1e-6f);
        assertEquals((float)Math.sqrt(.5), q[3], 1e-6f);
    }

    @Test public void quaternionUsesShortestEquivalentArc() {
        float[] q = FusionFxTransformInterpolation.quaternion(
                new float[]{0f, 0f, 0f, 1f},
                new float[]{0f, 0f, 0f, -1f},
                .5f, FusionFxTimeMapFunction.LINEAR);
        assertArrayEquals(new float[]{0f, 0f, 0f, 1f}, q, 1e-6f);
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsZeroQuaternion() {
        FusionFxTransformInterpolation.quaternion(
                new float[]{0f,0f,0f,0f}, new float[]{0f,0f,0f,1f},
                .5f, FusionFxTimeMapFunction.LINEAR);
    }
}
