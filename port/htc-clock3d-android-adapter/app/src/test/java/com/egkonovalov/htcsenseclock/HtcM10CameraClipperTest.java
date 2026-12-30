package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import java.util.List;
import static org.junit.Assert.*;

public class HtcM10CameraClipperTest {
    @Test public void keepsQuadInsideClipVolume() {
        float[][] quad = {
                {-0.5f,-0.5f,0f,1f,0f,0f},
                { 0.5f,-0.5f,0f,1f,1f,0f},
                { 0.5f, 0.5f,0f,1f,1f,1f},
                {-0.5f, 0.5f,0f,1f,0f,1f}
        };
        List<float[]> result = HtcM10CameraClipper.clip(quad);
        assertEquals(4,result.size());
        assertArrayEquals(quad[0],result.get(0),0f);
    }

    @Test public void clipsSidePlaneAndInterpolatesTextureCoordinates() {
        float[][] triangle = {
                {-2f,0f,0f,1f,0f,0.5f},
                { 0f,-0.5f,0f,1f,1f,0f},
                { 0f, 0.5f,0f,1f,1f,1f}
        };
        List<float[]> result=HtcM10CameraClipper.clip(triangle);
        assertEquals(4,result.size());
        for(float[] v:result) assertTrue(v[0] >= -v[3]-1e-6f);
        boolean foundInterpolated=false;
        for(float[] v:result) if(Math.abs(v[0]+v[3])<1e-5f
                && Math.abs(v[4]-0.5f)<1e-5f) foundInterpolated=true;
        assertTrue(foundInterpolated);
    }

    @Test public void clipsNearPlaneInsteadOfDiscardingWholeQuad() {
        float[][] triangle = {
                {-0.5f,-0.5f,0f,1f,0f,0f},
                { 0.5f,-0.5f,0f,1f,1f,0f},
                { 0f,0.5f,-2f,1f,0.5f,1f}
        };
        List<float[]> result=HtcM10CameraClipper.clip(triangle);
        assertEquals(4,result.size());
        for(float[] v:result) assertTrue(v[2] >= -v[3]-1e-6f);
    }

    @Test public void rejectsPolygonEntirelyBehindNearPlane() {
        float[][] triangle = {
                {-0.5f,-0.5f,-2f,1f,0f,0f},
                { 0.5f,-0.5f,-2f,1f,1f,0f},
                { 0f,0.5f,-2f,1f,0.5f,1f}
        };
        assertTrue(HtcM10CameraClipper.clip(triangle).isEmpty());
    }
}
