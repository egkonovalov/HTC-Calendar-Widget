package com.egkonovalov.htcsenseclock;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import static org.junit.Assert.*;

public class HtcM10HierarchyTransformTest {
    private static HtcM10SceneAssetLoader.Control control(String offset,String parent,
            Map<String,HtcM10SceneAssetLoader.Property> properties) {
        return new HtcM10SceneAssetLoader.Control(offset,parent,Collections.emptyList(),
                offset,"FxDynamicImage",null,null,false,new JSONObject(),new JSONObject(),
                Collections.emptyList(),properties);
    }
    @Test public void childInheritsParentTranslationAndScale() throws org.json.JSONException {
        Map<String,HtcM10SceneAssetLoader.Property> parentProps=new LinkedHashMap<>();
        parentProps.put("Position",HtcM10SceneAssetLoader.Property.value(new JSONArray("[100,50]")));
        parentProps.put("Scale",HtcM10SceneAssetLoader.Property.value(new JSONArray("[2,3]")));
        Map<String,HtcM10SceneAssetLoader.Property> childProps=new LinkedHashMap<>();
        childProps.put("Position",HtcM10SceneAssetLoader.Property.value(new JSONArray("[10,5]")));
        childProps.put("Scale",HtcM10SceneAssetLoader.Property.value(new JSONArray("[0.5,0.25]")));
        HtcM10SceneAssetLoader.Control parent=control("p",null,parentProps);
        HtcM10SceneAssetLoader.Control child=control("c","p",childProps);
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene("fixture.m10",
                Arrays.asList(parent,child),Collections.emptyMap());
        HtcM10HierarchyTransform.World world=HtcM10HierarchyTransform.resolve(scene,child,
                Collections.emptyMap());
        assertEquals(120f,world.x,0f);
        assertEquals(65f,world.y,0f);
        assertEquals(1f,world.scaleX,0f);
        assertEquals(.75f,world.scaleY,0f);
        HtcM10HierarchyTransform.Point point=world.map(4,4,0);
        assertEquals(124f,point.x,0f);
        assertEquals(68f,point.y,0f);
        HtcM10HierarchyTransform.Point local=world.unmap(point.x,point.y,point.z);
        assertEquals(4f,local.x,1e-5f);
        assertEquals(4f,local.y,1e-5f);
        assertEquals(0f,local.z,1e-5f);
    }
    @Test public void reconstructsMissingParentOffsetFromOwnersChildOffsets() throws Exception {
        Map<String,HtcM10SceneAssetLoader.Property> parentProps=new LinkedHashMap<>();
        parentProps.put("Position",HtcM10SceneAssetLoader.Property.value(new JSONArray("[390,172]")));
        parentProps.put("PivotPosition",HtcM10SceneAssetLoader.Property.value(new JSONArray("[-500,-172]")));
        Map<String,HtcM10SceneAssetLoader.Property> childProps=new LinkedHashMap<>();
        childProps.put("Position",HtcM10SceneAssetLoader.Property.value(new JSONArray("[500,300]")));
        childProps.put("PivotPosition",HtcM10SceneAssetLoader.Property.value(new JSONArray("[-240,-45]")));
        HtcM10SceneAssetLoader.Control parent=new HtcM10SceneAssetLoader.Control(
                "parent",null,Collections.singletonList("child"),"timeline.tiltan",
                "FxTimelineControl",null,null,false,new JSONObject(),new JSONObject(),
                Collections.emptyList(),parentProps);
        HtcM10SceneAssetLoader.Control child=new HtcM10SceneAssetLoader.Control(
                "child",null,Collections.emptyList(),"clock_weather_panel.pn",
                "unmapped",null,null,false,new JSONObject(),new JSONObject(),
                Collections.emptyList(),childProps);
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene(
                "clock_weather_half.m10",Arrays.asList(parent,child),Collections.emptyMap());
        HtcM10HierarchyTransform.World world=HtcM10HierarchyTransform.resolve(
                scene,child,Collections.emptyMap());
        HtcM10HierarchyTransform.Point origin=world.map(0,0,0);
        // Parent T*R*S and pivot compensation must be applied to flattened
        // image records just as they are for controls with explicit parent_offset.
        assertEquals(150f,origin.x,0.001f);
        assertEquals(255f,origin.y,0.001f);
    }

    @Test public void animatedQuaternionRotatesLocalPoint() {
        Map<String,HtcM10SceneAssetLoader.Property> props=new LinkedHashMap<>();
        props.put("Rotation",HtcM10SceneAssetLoader.Property.track(
                HtcM10DecodedTrack.quaternion(new int[]{0},new float[][]{{0,0,1,0}}),null,null));
        HtcM10SceneAssetLoader.Control item=control("q",null,props);
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene("fixture.m10",
                Collections.singletonList(item),Collections.emptyMap());
        Map<String,FusionFxTimeMapFunction> easing=Collections.singletonMap("Rotation",
                FusionFxTimeMapFunction.LINEAR);
        HtcM10ControlFrame frame=HtcM10ControlFrame.evaluate(item,0,easing);
        HtcM10HierarchyTransform.World world=HtcM10HierarchyTransform.resolve(scene,item,
                Collections.singletonMap("q",frame));
        HtcM10HierarchyTransform.Point point=world.map(1,0,0);
        assertEquals(-1f,point.x,1e-5f);
        assertEquals(0f,point.y,1e-5f);
        HtcM10HierarchyTransform.Point local=world.unmap(point.x,point.y,point.z);
        assertEquals(1f,local.x,1e-5f);
        assertEquals(0f,local.y,1e-5f);
        assertEquals(0f,local.z,1e-5f);
        assertTrue(world.rotationResolved);
    }
    @Test public void resolvesStaticXyzwQuaternionFromLegacyM10V2Scene() throws Exception {
        float half=(float)Math.sqrt(.5);
        Map<String,HtcM10SceneAssetLoader.Property> props=new LinkedHashMap<>();
        props.put("Rotation",HtcM10SceneAssetLoader.Property.value(
                new JSONArray("["+half+",0,0,"+half+"]")));
        HtcM10SceneAssetLoader.Control item=control("v2","root",props);
        HtcM10SceneAssetLoader.Control root=control("root",null,Collections.emptyMap());
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene("s_01.m10",
                Arrays.asList(root,item),Collections.emptyMap());
        HtcM10HierarchyTransform.World world=HtcM10HierarchyTransform.resolve(scene,item,
                Collections.emptyMap());
        HtcM10HierarchyTransform.Point point=world.map(0,1,0);
        assertEquals(0f,point.y,1e-5f);
        assertEquals(1f,point.z,1e-5f);
        assertTrue(world.rotationResolved);
    }

    @Test public void animatedXRotationCarriesDepthForQuadProjection() throws Exception {
        Map<String,HtcM10SceneAssetLoader.Property> props=new LinkedHashMap<>();
        float half=(float)Math.sqrt(.5);
        props.put("Rotation",HtcM10SceneAssetLoader.Property.track(
                HtcM10DecodedTrack.quaternion(new int[]{0},new float[][]{{half,0,0,half}}),null,null));
        HtcM10SceneAssetLoader.Control item=control("qx",null,props);
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene("fixture.m10",
                Collections.singletonList(item),Collections.emptyMap());
        HtcM10ControlFrame frame=HtcM10ControlFrame.evaluate(item,0,
                Collections.singletonMap("Rotation",FusionFxTimeMapFunction.LINEAR));
        HtcM10HierarchyTransform.World world=HtcM10HierarchyTransform.resolve(scene,item,
                Collections.singletonMap("qx",frame));
        HtcM10HierarchyTransform.Point point=world.map(0,1,0);
        assertEquals(0f,point.y,1e-5f);
        assertEquals(1f,point.z,1e-5f);
        assertTrue(world.rotationResolved);
    }
    @Test public void composesChildRotationBeforeParentNonUniformScale() throws Exception {
        Map<String,HtcM10SceneAssetLoader.Property> parentProps=new LinkedHashMap<>();
        parentProps.put("Scale",HtcM10SceneAssetLoader.Property.value(new JSONArray("[2,1,1]")));
        Map<String,HtcM10SceneAssetLoader.Property> childProps=new LinkedHashMap<>();
        float half=(float)Math.sqrt(.5);
        childProps.put("Rotation",HtcM10SceneAssetLoader.Property.track(
                HtcM10DecodedTrack.quaternion(new int[]{0},new float[][]{{0,0,half,half}}),null,null));
        HtcM10SceneAssetLoader.Control parent=control("p3d",null,parentProps);
        HtcM10SceneAssetLoader.Control child=control("c3d","p3d",childProps);
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene("fixture.m10",
                Arrays.asList(parent,child),Collections.emptyMap());
        HtcM10ControlFrame frame=HtcM10ControlFrame.evaluate(child,0,
                Collections.singletonMap("Rotation",FusionFxTimeMapFunction.LINEAR));
        HtcM10HierarchyTransform.World world=HtcM10HierarchyTransform.resolve(scene,child,
                Collections.singletonMap("c3d",frame));
        HtcM10HierarchyTransform.Point point=world.map(1,0,0);
        assertEquals(0f,point.x,1e-5f);
        assertEquals(1f,point.y,1e-5f);
        assertEquals(0f,point.z,1e-5f);
    }
    @Test public void appliesDigitLayerFlipQuaternionFromFlattenedM10Timeline() throws Exception {
        float half=(float)Math.sqrt(.5);
        Map<String,HtcM10SceneAssetLoader.Property> flipProps=new LinkedHashMap<>();
        flipProps.put("Position",HtcM10SceneAssetLoader.Property.value(new JSONArray("[150,150]")));
        flipProps.put("PivotPosition",HtcM10SceneAssetLoader.Property.value(new JSONArray("[-150,-150]")));
        flipProps.put("Rotation",HtcM10SceneAssetLoader.Property.track(
                HtcM10DecodedTrack.quaternion(new int[]{0},new float[][]{{half,0,0,half}}),null,null));
        HtcM10SceneAssetLoader.Control root=named("0x10","timeline.flip_minu","FxTimelineControl",Collections.emptyMap());
        HtcM10SceneAssetLoader.Control layer=named("0x20","timeline.top_0_minu","FxTimelineControl",Collections.emptyMap());
        HtcM10SceneAssetLoader.Control flip=named("0x21","til","unmapped",flipProps);
        HtcM10SceneAssetLoader.Control first=named("0x22","timeline.fir","FxTimelineControl",Collections.emptyMap());
        Map<String,HtcM10SceneAssetLoader.Property> spriteProps=new LinkedHashMap<>();
        spriteProps.put("Position",HtcM10SceneAssetLoader.Property.value(new JSONArray("[51,34]")));
        spriteProps.put("PivotPosition",HtcM10SceneAssetLoader.Property.value(new JSONArray("[-51,-34]")));
        HtcM10SceneAssetLoader.Control sprite=named("0x23","9_top","unmapped",spriteProps);
        java.util.List<HtcM10SceneAssetLoader.Control> controls=Arrays.asList(root,layer,flip,first,sprite);
        Map<String,HtcM10SceneAssetLoader.Control> names=new LinkedHashMap<>();
        for(HtcM10SceneAssetLoader.Control c:controls) names.put(c.name,c);
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene("clock_weather_half.m10",controls,names);
        HtcM10ControlFrame flipFrame=HtcM10ControlFrame.evaluate(flip,0,
                Collections.singletonMap("Rotation",FusionFxTimeMapFunction.LINEAR));
        HtcM10HierarchyTransform.World world=HtcM10HierarchyTransform.resolve(scene,sprite,
                Collections.singletonMap(flip.offset,flipFrame));
        assertTrue(world.rotationResolved);
        assertEquals(half,world.rotation[0],1e-5f);
        assertEquals(half,world.rotation[3],1e-5f);
        HtcM10HierarchyTransform.Point point=world.map(0,1,0);
        assertEquals(-149f,point.z,1e-4f);
    }

    @Test public void appliesFlipQuaternionThroughRecoveredExplicitParentChain() {
        float half=(float)Math.sqrt(.5);
        Map<String,HtcM10SceneAssetLoader.Property> flipProps=new LinkedHashMap<>();
        flipProps.put("Rotation",HtcM10SceneAssetLoader.Property.track(
                HtcM10DecodedTrack.quaternion(new int[]{0},new float[][]{{half,0,0,half}}),null,null));
        HtcM10SceneAssetLoader.Control root=control("0x10",null,Collections.emptyMap());
        HtcM10SceneAssetLoader.Control layer=new HtcM10SceneAssetLoader.Control(
                "0x20","0x10",Collections.emptyList(),"timeline.top_0_minu","FxTimelineControl",
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),Collections.emptyMap());
        HtcM10SceneAssetLoader.Control flip=new HtcM10SceneAssetLoader.Control(
                "0x21","0x20",Collections.emptyList(),"til","unmapped",
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),flipProps);
        HtcM10SceneAssetLoader.Control first=new HtcM10SceneAssetLoader.Control(
                "0x22","0x21",Collections.emptyList(),"timeline.first","FxTimelineControl",
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),Collections.emptyMap());
        HtcM10SceneAssetLoader.Control sprite=new HtcM10SceneAssetLoader.Control(
                "0x23","0x22",Collections.emptyList(),"9_top","unmapped",
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),Collections.emptyMap());
        java.util.List<HtcM10SceneAssetLoader.Control> controls=Arrays.asList(root,layer,flip,first,sprite);
        Map<String,HtcM10SceneAssetLoader.Control> names=new LinkedHashMap<>();
        for(HtcM10SceneAssetLoader.Control c:controls) names.put(c.name,c);
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene("clock_weather_half.m10",controls,names);
        HtcM10ControlFrame flipFrame=HtcM10ControlFrame.evaluate(flip,0,
                Collections.singletonMap("Rotation",FusionFxTimeMapFunction.LINEAR));
        HtcM10HierarchyTransform.World world=HtcM10HierarchyTransform.resolve(scene,sprite,
                Collections.singletonMap(flip.offset,flipFrame));
        assertTrue(world.rotationResolved);
        assertEquals(half,world.rotation[0],1e-5f);
        assertEquals(half,world.rotation[3],1e-5f);
        HtcM10HierarchyTransform.Point point=world.map(0,1,0);
        assertEquals(0f,point.y,1e-5f);
        assertEquals(1f,point.z,1e-5f);
    }

    @Test public void staticSpritePivotPlacesItsTopLeftAtM10Origin() throws Exception {
        Map<String,HtcM10SceneAssetLoader.Property> props=new LinkedHashMap<>();
        props.put("Position",HtcM10SceneAssetLoader.Property.value(new JSONArray("[51,34]")));
        props.put("PivotPosition",HtcM10SceneAssetLoader.Property.value(new JSONArray("[-51,-34]")));
        HtcM10SceneAssetLoader.Control item=control("pivot",null,props);
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene("fixture.m10",
                Collections.singletonList(item),Collections.emptyMap());
        HtcM10HierarchyTransform.World world=HtcM10HierarchyTransform.resolve(scene,item,
                Collections.emptyMap());
        HtcM10HierarchyTransform.Point point=world.map(0,0,0);
        assertEquals(0f,point.x,1e-5f);
        assertEquals(0f,point.y,1e-5f);
    }

    private static HtcM10SceneAssetLoader.Control named(String offset,String name,String type,
            Map<String,HtcM10SceneAssetLoader.Property> properties) {
        return new HtcM10SceneAssetLoader.Control(offset,null,Collections.emptyList(),name,type,
                null,null,false,new JSONObject(),new JSONObject(),Collections.emptyList(),properties);
    }

    @Test public void preservesStaticZPositionAndScale() throws org.json.JSONException {
        Map<String,HtcM10SceneAssetLoader.Property> props=new LinkedHashMap<>();
        props.put("Position",HtcM10SceneAssetLoader.Property.value(new JSONArray("[1,2,3]")));
        props.put("Scale",HtcM10SceneAssetLoader.Property.value(new JSONArray("[2,3,4]")));
        HtcM10SceneAssetLoader.Control item=control("z",null,props);
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene("fixture.m10",
                Collections.singletonList(item),Collections.emptyMap());
        HtcM10HierarchyTransform.World world=HtcM10HierarchyTransform.resolve(scene,item,
                Collections.emptyMap());
        HtcM10HierarchyTransform.Point point=world.map(1,1,1);
        assertEquals(3f,point.x,0f);
        assertEquals(5f,point.y,0f);
        assertEquals(7f,point.z,0f);
        assertEquals(4f,world.scaleZ,0f);
    }
    @Test public void unresolvedStaticEulerRotationIsExplicitlyFlagged() throws org.json.JSONException {
        Map<String,HtcM10SceneAssetLoader.Property> props=new LinkedHashMap<>();
        props.put("Rotation",HtcM10SceneAssetLoader.Property.value(new JSONArray("[0,90,0]")));
        HtcM10SceneAssetLoader.Control item=control("e",null,props);
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene("fixture.m10",
                Collections.singletonList(item),Collections.emptyMap());
        HtcM10HierarchyTransform.World world=HtcM10HierarchyTransform.resolve(scene,item,
                Collections.emptyMap());
        assertFalse(world.rotationResolved);
    }
}
