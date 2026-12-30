package com.egkonovalov.htcsenseclock;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

public class HtcM10SceneHitTesterTest {
    @Test public void transformsScenePointIntoMaskParentLocalSpace() throws Exception {
        Map<String,HtcM10SceneAssetLoader.Property> parentProperties=new LinkedHashMap<>();
        parentProperties.put("Position",HtcM10SceneAssetLoader.Property.value(new JSONArray("[100,50,0]")));
        parentProperties.put("Scale",HtcM10SceneAssetLoader.Property.value(new JSONArray("[2,3,1]")));
        HtcM10SceneAssetLoader.Control parent=new HtcM10SceneAssetLoader.Control(
                "p",null,Collections.emptyList(),"parent","FxTransformNode",null,null,false,
                new JSONObject(),new JSONObject(),Collections.emptyList(),parentProperties);

        Map<String,HtcM10SceneAssetLoader.Property> maskProperties=new LinkedHashMap<>();
        maskProperties.put("Type",HtcM10SceneAssetLoader.Property.value(0));
        maskProperties.put("Keyframes",HtcM10SceneAssetLoader.Property.value(new JSONArray("[30]")));
        maskProperties.put("MaskVertices",HtcM10SceneAssetLoader.Property.raw("header"));
        maskProperties.put("MaskNormals",HtcM10SceneAssetLoader.Property.raw(
                "normals",new JSONArray("[[0,0,1]]")));
        maskProperties.put("MaskPlanes",HtcM10SceneAssetLoader.Property.raw(
                "planes",new JSONArray("[[0,1,0]]")));
        Map<String,List<HtcM10SceneAssetLoader.Property>> instances=new LinkedHashMap<>();
        instances.put("MaskVertices",Collections.singletonList(
                HtcM10SceneAssetLoader.Property.raw("frame",
                        new JSONArray("[[0,0,0],[10,0,0],[0,10,0]]"))));
        HtcM10SceneAssetLoader.Control mask=new HtcM10SceneAssetLoader.Control(
                "m","p",Collections.emptyList(),"mask","unmapped",null,null,false,
                new JSONObject(),new JSONObject(),Collections.emptyList(),maskProperties,
                instances,Collections.emptyList());

        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene(
                "fixture.m10",java.util.Arrays.asList(parent,mask),Collections.emptyMap());
        assertTrue(HtcM10SceneHitTester.containsScenePoint(scene,mask,Collections.emptyMap(),
                30f,102f,53f,0f));
        assertTrue(HtcM10SceneHitTester.containsScenePoint(scene,mask,Collections.emptyMap(),
                30f,102f,53f,1f));
        assertFalse(HtcM10SceneHitTester.containsScenePoint(scene,mask,Collections.emptyMap(),
                30f,118f,77f,0f));
    }
}
