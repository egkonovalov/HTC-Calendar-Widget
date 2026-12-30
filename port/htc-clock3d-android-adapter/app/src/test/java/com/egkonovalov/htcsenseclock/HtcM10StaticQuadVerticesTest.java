package com.egkonovalov.htcsenseclock;

import org.json.JSONArray;
import org.junit.Test;
import static org.junit.Assert.*;

public class HtcM10StaticQuadVerticesTest {
    @Test public void readsFourStaticQuadCorners() throws Exception {
        HtcM10SceneAssetLoader.Property property =
                HtcM10SceneAssetLoader.Property.value(
                        new JSONArray("[[0,0,0],[102,0,0],[102,68,0],[0,68,0]]"));
        float[][] vertices = property.staticFloatMatrix(4, 3);
        assertNotNull(vertices);
        assertArrayEquals(new float[]{0f, 0f, 0f}, vertices[0], 0f);
        assertArrayEquals(new float[]{102f, 0f, 0f}, vertices[1], 0f);
        assertArrayEquals(new float[]{102f, 68f, 0f}, vertices[2], 0f);
        assertArrayEquals(new float[]{0f, 68f, 0f}, vertices[3], 0f);
    }

    @Test public void rejectsUnexpectedVertexShape() throws Exception {
        HtcM10SceneAssetLoader.Property property =
                HtcM10SceneAssetLoader.Property.value(new JSONArray("[[0,0],[1,0]]"));
        assertNull(property.staticFloatMatrix(4, 3));
    }
}
