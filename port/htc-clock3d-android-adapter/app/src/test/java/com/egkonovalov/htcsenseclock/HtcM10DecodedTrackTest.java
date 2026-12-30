package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import static org.junit.Assert.*;

public class HtcM10DecodedTrackTest {
    @Test public void decodedScalarTrackSamplesThroughBridge() {
        HtcM10DecodedTrack track = HtcM10DecodedTrack.scalar(
                new int[]{0, 10, 20}, new float[]{0f, 10f, 20f});
        assertEquals(HtcM10DecodedTrack.Kind.SCALAR, track.kind());
        assertEquals(10f, track.sampleScalar(10f, FusionFxTimeMapFunction.LINEAR), 0f);
        assertEquals(5f, track.sampleScalar(5f, FusionFxTimeMapFunction.LINEAR), 1e-6f);
    }

    @Test public void decodedVectorTrackSamplesThroughBridge() {
        HtcM10DecodedTrack track = HtcM10DecodedTrack.vector3(
                new int[]{0, 10},
                new float[][]{{0f,1f,2f},{10f,11f,12f}});
        assertArrayEquals(new float[]{5f,6f,7f},
                track.sampleVector3(5f, FusionFxTimeMapFunction.LINEAR), 1e-6f);
    }

    @Test public void decodedRotationTrackSamplesThroughBridge() {
        HtcM10DecodedTrack track = HtcM10DecodedTrack.quaternion(
                new int[]{0, 10},
                new float[][]{{0f,0f,0f,1f},{0f,1f,0f,0f}});
        float[] q = track.sampleQuaternion(5f, FusionFxTimeMapFunction.LINEAR);
        assertEquals((float)Math.sqrt(.5), q[1], 1e-6f);
        assertEquals((float)Math.sqrt(.5), q[3], 1e-6f);
    }

    @Test public void framesAreDefensivelyCopied() {
        int[] frames = {0, 10};
        HtcM10DecodedTrack track = HtcM10DecodedTrack.scalar(frames, new float[]{0f,1f});
        frames[1] = 1;
        assertArrayEquals(new int[]{0,10}, track.frames());
    }

    @Test(expected = IllegalStateException.class)
    public void rejectsSamplingWrongTrackKind() {
        HtcM10DecodedTrack.scalar(new int[]{0}, new float[]{1f})
                .sampleVector3(0f, FusionFxTimeMapFunction.LINEAR);
    }
}
