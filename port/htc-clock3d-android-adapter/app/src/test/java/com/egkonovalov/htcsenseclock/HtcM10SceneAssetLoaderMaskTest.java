package com.egkonovalov.htcsenseclock;

import org.json.JSONObject;
import org.junit.Test;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import static org.junit.Assert.*;

public class HtcM10SceneAssetLoaderMaskTest {
    private HtcM10SceneAssetLoader.Control control(
            LinkedHashMap<String,HtcM10SceneAssetLoader.Property> properties) {
        return new HtcM10SceneAssetLoader.Control(
                "0x100",null,new ArrayList<>(),"","unmapped",null,null,false,
                new JSONObject(),new JSONObject(),new ArrayList<>(),properties);
    }

    @Test public void recognizesMaskFromNativePropertySignature() {
        LinkedHashMap<String,HtcM10SceneAssetLoader.Property> properties=new LinkedHashMap<>();
        properties.put("Keyframes",HtcM10SceneAssetLoader.Property.raw("22474a0e"));
        properties.put("MaskVertices",HtcM10SceneAssetLoader.Property.raw("22474a0e"));
        properties.put("MaskNormals",HtcM10SceneAssetLoader.Property.raw("22474a0e"));
        properties.put("MaskPlanes",HtcM10SceneAssetLoader.Property.raw("22474a0e"));
        HtcM10SceneAssetLoader.Control mask=control(properties);
        assertTrue(mask.isMask());
        assertTrue(mask.hasRawMaskGeometry());
    }

    @Test public void doesNotClassifyPartialOrOrdinaryNodesAsMasks() {
        LinkedHashMap<String,HtcM10SceneAssetLoader.Property> properties=new LinkedHashMap<>();
        properties.put("MaskVertices",HtcM10SceneAssetLoader.Property.raw("22474a0e"));
        properties.put("Position",HtcM10SceneAssetLoader.Property.value(new JSONObject()));
        HtcM10SceneAssetLoader.Control ordinary=control(properties);
        assertFalse(ordinary.isMask());
        assertFalse(ordinary.hasRawMaskGeometry());
    }

    @Test public void exposesDecodedMaskVectorsWithoutDroppingRawBytes() throws Exception {
        LinkedHashMap<String,HtcM10SceneAssetLoader.Property> properties=new LinkedHashMap<>();
        properties.put("Keyframes",HtcM10SceneAssetLoader.Property.raw("22474a0e"));
        properties.put("MaskVertices",HtcM10SceneAssetLoader.Property.raw(
                "22474a0e",new org.json.JSONArray("[[1,2,3],[4,5,6]]")));
        properties.put("MaskNormals",HtcM10SceneAssetLoader.Property.raw(
                "22474a0e",new org.json.JSONArray("[[0,0,1]]")));
        properties.put("MaskPlanes",HtcM10SceneAssetLoader.Property.raw(
                "22474a0e",new org.json.JSONArray("[[0,1,0]]")));
        HtcM10SceneAssetLoader.Control mask=control(properties);
        assertTrue(mask.hasRawMaskGeometry());
        assertTrue(mask.hasDecodedMaskGeometry());
        float[][] vertices=mask.property("MaskVertices").decodedVector3List();
        assertArrayEquals(new float[]{1f,2f,3f},vertices[0],0f);
        assertArrayEquals(new float[]{4f,5f,6f},vertices[1],0f);
        vertices[0][0]=99f;
        assertEquals(1f,mask.property("MaskVertices").decodedVector3List()[0][0],0f);
    }

    @Test public void preservesRawWrapperWordForScalarAndEnumProperties() throws Exception {
        HtcM10SceneAssetLoader.Property property=HtcM10SceneAssetLoader.Property.raw(
                "marker",null,0x41a00000L,"0x13d62c47");
        assertEquals(0x41a00000L,property.wrapperWord);
        assertEquals(20f,property.wrapperFloat(),0f);
        assertEquals("0x13d62c47",property.valueTag);
    }

    @Test public void preservesTwoKeyframeVertexListsAndTheirTimes() throws Exception {
        LinkedHashMap<String,HtcM10SceneAssetLoader.Property> properties=new LinkedHashMap<>();
        properties.put("Keyframes",HtcM10SceneAssetLoader.Property.value(
                new org.json.JSONArray("[30,31]")));
        properties.put("MaskVertices",HtcM10SceneAssetLoader.Property.raw("header-bytes"));
        properties.put("MaskNormals",HtcM10SceneAssetLoader.Property.raw(
                "normals-bytes",new org.json.JSONArray("[[0,0,1],[0,1,0]]")));
        properties.put("MaskPlanes",HtcM10SceneAssetLoader.Property.raw(
                "planes-bytes",new org.json.JSONArray("[[0,1,0],[1,0,0]]")));
        LinkedHashMap<String,java.util.List<HtcM10SceneAssetLoader.Property>> instances=
                new LinkedHashMap<>();
        java.util.List<HtcM10SceneAssetLoader.Property> frames=new ArrayList<>();
        frames.add(HtcM10SceneAssetLoader.Property.raw(
                "frame-30",new org.json.JSONArray("[[1,2,0],[3,4,0],[5,6,0]]")));
        frames.add(HtcM10SceneAssetLoader.Property.raw(
                "frame-31",new org.json.JSONArray("[[7,8,0],[9,10,0],[11,12,0]]")));
        instances.put("MaskVertices",frames);
        HtcM10SceneAssetLoader.Control mask=new HtcM10SceneAssetLoader.Control(
                "0x100",null,new ArrayList<>(),"","unmapped",null,null,false,
                new JSONObject(),new JSONObject(),new ArrayList<>(),properties,
                instances,new ArrayList<>());
        assertTrue(mask.isMask());
        assertTrue(mask.hasDecodedMaskVertices());
        assertTrue(mask.hasDecodedMaskGeometry());
        assertArrayEquals(new float[]{30f,31f},mask.maskKeyframes(),0f);
        java.util.List<float[][]> decoded=mask.maskVertexFrames();
        assertEquals(2,decoded.size());
        assertArrayEquals(new float[]{1f,2f,0f},decoded.get(0)[0],0f);
        assertArrayEquals(new float[]{7f,8f,0f},decoded.get(1)[0],0f);
        decoded.get(0)[0][0]=99f;
        assertEquals(1f,mask.maskVertexFrames().get(0)[0][0],0f);
    }

    @Test public void maskWithMissingRawPayloadIsNotReportedAsGeometryReady() {
        LinkedHashMap<String,HtcM10SceneAssetLoader.Property> properties=new LinkedHashMap<>();
        properties.put("Keyframes",HtcM10SceneAssetLoader.Property.raw("22474a0e"));
        properties.put("MaskVertices",HtcM10SceneAssetLoader.Property.value(1));
        properties.put("MaskNormals",HtcM10SceneAssetLoader.Property.raw("22474a0e"));
        properties.put("MaskPlanes",HtcM10SceneAssetLoader.Property.raw("22474a0e"));
        HtcM10SceneAssetLoader.Control mask=control(properties);
        assertTrue(mask.isMask());
        assertFalse(mask.hasRawMaskGeometry());
    }
}
