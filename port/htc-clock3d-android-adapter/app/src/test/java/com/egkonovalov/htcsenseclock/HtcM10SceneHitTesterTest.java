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
    @Test public void unprojectsScreenPixelOntoMaskPlane() throws Exception {
        Map<String,HtcM10SceneAssetLoader.Property> properties=new LinkedHashMap<>();
        properties.put("Type",HtcM10SceneAssetLoader.Property.value(0));
        properties.put("Keyframes",HtcM10SceneAssetLoader.Property.value(new JSONArray("[30,31]")));
        properties.put("MaskVertices",HtcM10SceneAssetLoader.Property.raw("header"));
        properties.put("MaskNormals",HtcM10SceneAssetLoader.Property.raw(
                "normals",new JSONArray("[[0,0,1]]")));
        properties.put("MaskPlanes",HtcM10SceneAssetLoader.Property.raw(
                "planes",new JSONArray("[[0,1,0]]")));
        Map<String,List<HtcM10SceneAssetLoader.Property>> instances=new LinkedHashMap<>();
        instances.put("MaskVertices",Collections.singletonList(
                HtcM10SceneAssetLoader.Property.raw("frame",
                        new JSONArray("[[0,0,0],[10,0,0],[0,10,0]]"))));
        HtcM10SceneAssetLoader.Control mask=new HtcM10SceneAssetLoader.Control(
                "m",null,Collections.emptyList(),"mask","unmapped",null,null,false,
                new JSONObject(),new JSONObject(),Collections.emptyList(),properties,
                instances,Collections.emptyList());
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene(
                "fixture.m10",Collections.singletonList(mask),Collections.emptyMap());
        HtcM10CameraMatrices camera=new HtcM10CameraMatrices(
                HtcM10DeviceCameraSetup.create(100,100));
        HtcM10CameraMatrices.ProjectedPoint inside=camera.project(1f,1f,0f);
        HtcM10CameraMatrices.ProjectedPoint outside=camera.project(9f,9f,0f);
        assertTrue(inside.insideClipVolume);
        assertTrue(HtcM10SceneHitTester.containsScreenPoint(scene,mask,Collections.emptyMap(),
                30f,camera,inside.x,inside.y));
        assertFalse(HtcM10SceneHitTester.containsScreenPoint(scene,mask,Collections.emptyMap(),
                30f,camera,outside.x,outside.y));
        HtcM10SceneHitTester.Bounds bounds=HtcM10SceneHitTester.screenBoundsForMask(
                scene,mask,Collections.emptyMap(),30f,camera,1f,0f,0f);
        assertNotNull(bounds);
        assertTrue(bounds.width()>0f);
        assertTrue(bounds.height()>0f);
    }

    @Test public void selectsSeparateVertexListForEachNativeMaskKeyframe() throws Exception {
        Map<String,HtcM10SceneAssetLoader.Property> properties=new LinkedHashMap<>();
        properties.put("Type",HtcM10SceneAssetLoader.Property.value(0));
        properties.put("Keyframes",HtcM10SceneAssetLoader.Property.value(new JSONArray("[30,31]")));
        properties.put("MaskVertices",HtcM10SceneAssetLoader.Property.raw("header"));
        properties.put("MaskNormals",HtcM10SceneAssetLoader.Property.raw("normals",new JSONArray("[[0,0,1]]")));
        properties.put("MaskPlanes",HtcM10SceneAssetLoader.Property.raw("planes",new JSONArray("[[0,1,0]]")));
        Map<String,List<HtcM10SceneAssetLoader.Property>> instances=new LinkedHashMap<>();
        List<HtcM10SceneAssetLoader.Property> vertexLists=new ArrayList<>();
        vertexLists.add(HtcM10SceneAssetLoader.Property.raw("frame30",
                new JSONArray("[[0,0,0],[10,0,0],[0,10,0]]")));
        vertexLists.add(HtcM10SceneAssetLoader.Property.raw("frame31",
                new JSONArray("[[20,0,0],[30,0,0],[20,10,0]]")));
        instances.put("MaskVertices",vertexLists);
        HtcM10SceneAssetLoader.Control mask=new HtcM10SceneAssetLoader.Control(
                "m",null,Collections.emptyList(),"mask","unmapped",null,null,false,
                new JSONObject(),new JSONObject(),Collections.emptyList(),properties,
                instances,Collections.emptyList());
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene(
                "fixture.m10",Collections.singletonList(mask),Collections.emptyMap());
        HtcM10CameraMatrices camera=new HtcM10CameraMatrices(HtcM10DeviceCameraSetup.create(200,100));
        HtcM10SceneHitTester.Bounds first=HtcM10SceneHitTester.screenBoundsForMask(
                scene,mask,Collections.emptyMap(),30f,camera,1f,0f,0f);
        HtcM10SceneHitTester.Bounds second=HtcM10SceneHitTester.screenBoundsForMask(
                scene,mask,Collections.emptyMap(),31f,camera,1f,0f,0f);
        assertNotNull(first);assertNotNull(second);
        assertTrue(second.left>first.left);
        assertTrue(second.right>first.right);
    }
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
        HtcM10CameraMatrices camera=new HtcM10CameraMatrices(
                HtcM10DeviceCameraSetup.create(600,600));
        HtcM10CameraMatrices.ProjectedPoint inside=camera.project(102f,53f,0f);
        HtcM10CameraMatrices.ProjectedPoint outside=camera.project(118f,77f,0f);
        assertTrue(inside.insideClipVolume);
        assertTrue(HtcM10SceneHitTester.containsScreenPoint(scene,mask,Collections.emptyMap(),
                30f,camera,inside.x,inside.y));
        assertFalse(HtcM10SceneHitTester.containsScreenPoint(scene,mask,Collections.emptyMap(),
                30f,camera,outside.x,outside.y));
    }
}
