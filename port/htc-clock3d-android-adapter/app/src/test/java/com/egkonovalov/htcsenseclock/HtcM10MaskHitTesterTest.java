package com.egkonovalov.htcsenseclock;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

import static org.junit.Assert.*;

public class HtcM10MaskHitTesterTest {
    private HtcM10SceneAssetLoader.Control mask(int type) throws Exception {
        LinkedHashMap<String, HtcM10SceneAssetLoader.Property> properties = new LinkedHashMap<>();
        properties.put("Type", HtcM10SceneAssetLoader.Property.value(type));
        properties.put("Keyframes", HtcM10SceneAssetLoader.Property.value(new JSONArray("[30,31]")));
        properties.put("MaskVertices", HtcM10SceneAssetLoader.Property.raw("header"));
        properties.put("MaskNormals", HtcM10SceneAssetLoader.Property.raw(
                "normals", new JSONArray("[[0,0,1]]")));
        properties.put("MaskPlanes", HtcM10SceneAssetLoader.Property.raw(
                "planes", new JSONArray("[[0,1,0]]")));
        LinkedHashMap<String, List<HtcM10SceneAssetLoader.Property>> instances = new LinkedHashMap<>();
        List<HtcM10SceneAssetLoader.Property> frames = new ArrayList<>();
        frames.add(HtcM10SceneAssetLoader.Property.raw("frame30",
                new JSONArray("[[0,0,0],[10,0,0],[0,10,0]]")));
        frames.add(HtcM10SceneAssetLoader.Property.raw("frame31",
                new JSONArray("[[20,0,0],[30,0,0],[20,10,0]]")));
        instances.put("MaskVertices", frames);
        return new HtcM10SceneAssetLoader.Control(
                "0x2098", null, new ArrayList<>(), "", "unmapped", null, null, false,
                new JSONObject(), new JSONObject(), new ArrayList<>(), properties,
                instances, new ArrayList<>());
    }

    @Test public void serializedTypeZeroUsesNativeTypeTwoDefault() throws Exception {
        assertEquals(2, mask(0).maskRuntimeType());
        assertEquals(1, mask(1).maskRuntimeType());
    }

    @Test public void choosesTriangleMeshByNativeKeyframeFloor() throws Exception {
        HtcM10SceneAssetLoader.Control mask = mask(0);
        assertTrue(HtcM10MaskHitTester.containsLocalPoint(mask, 30f, 1f, 1f));
        assertTrue(HtcM10MaskHitTester.containsLocalPoint(mask, 30.9f, 1f, 1f));
        assertFalse(HtcM10MaskHitTester.containsLocalPoint(mask, 30.9f, 21f, 1f));
        assertTrue(HtcM10MaskHitTester.containsLocalPoint(mask, 31f, 21f, 1f));
        assertFalse(HtcM10MaskHitTester.containsLocalPoint(mask, 31f, 1f, 1f));
    }

    @Test public void acceptsTriangleEdgesAndRejectsPointsOutsideTheMesh() throws Exception {
        HtcM10SceneAssetLoader.Control mask = mask(0);
        assertTrue(HtcM10MaskHitTester.containsLocalPoint(mask, 30f, 0f, 5f));
        assertFalse(HtcM10MaskHitTester.containsLocalPoint(mask, 30f, 9f, 9f));
    }

    @Test public void followsNativeCounterClockwisePlaneOrientation() {
        float[] a={0f,0f,0f}, b={10f,0f,0f}, c={0f,10f,0f};
        assertTrue(HtcM10MaskHitTester.containsTriangle(a,b,c,1f,1f));
        assertFalse(HtcM10MaskHitTester.containsTriangle(a,c,b,1f,1f));
    }

    @Test public void doesNotApplyTypeTwoTriangleTestToTypeOneMasks() throws Exception {
        assertFalse(HtcM10MaskHitTester.containsLocalPoint(mask(1), 30f, 1f, 1f));
    }
}
