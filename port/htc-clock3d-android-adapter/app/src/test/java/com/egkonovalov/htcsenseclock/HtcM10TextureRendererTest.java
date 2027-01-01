package com.egkonovalov.htcsenseclock;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public class HtcM10TextureRendererTest {
    private HtcM10SceneAssetLoader.Control control(Map<String,HtcM10SceneAssetLoader.Property> props) {
        return new HtcM10SceneAssetLoader.Control("0x10",null,Collections.emptyList(),
                "fogLow.png","FxDynamicImage",null,null,false,new JSONObject(),
                new JSONObject(),Collections.emptyList(),props);
    }

    @Test public void mapsBitmapSourceThroughRecoveredVerticallyFlippedUvCoordinates() throws Exception {
        Map<String,HtcM10SceneAssetLoader.Property> props=new LinkedHashMap<>();
        props.put("TextureUV",HtcM10SceneAssetLoader.Property.value(
                new JSONArray("[[0,1],[1,1],[1,0],[0,0]]")));
        assertArrayEquals(new float[]{0,200,100,200,100,0,0,0},
                HtcM10TextureRenderer.sourcePoints(control(props),100,200),0.001f);
    }

    @Test public void decodesNativeRawM10BooleanDepthSortFlag() throws Exception {
        Map<String,HtcM10SceneAssetLoader.Property> props=new LinkedHashMap<>();
        props.put("DepthSort",HtcM10SceneAssetLoader.Property.raw("22",null,
                0xffffffffL,null));
        assertTrue(HtcM10TextureRenderer.booleanProperty(control(props),"DepthSort"));
    }

    @Test public void rawM10FalseBooleanDoesNotEnableDepthSort() throws Exception {
        Map<String,HtcM10SceneAssetLoader.Property> props=new LinkedHashMap<>();
        props.put("DepthSort",HtcM10SceneAssetLoader.Property.raw("22",null,0L,null));
        assertFalse(HtcM10TextureRenderer.booleanProperty(control(props),"DepthSort"));
    }

    @Test public void visibilityOverridesFollowRecoveredChildOffsetParents() {
        HtcM10SceneAssetLoader.Control parent=new HtcM10SceneAssetLoader.Control(
                "parent",null,Collections.singletonList("child"),"timeline.parent",
                "FxTimelineControl",null,null,false,new JSONObject(),new JSONObject(),
                Collections.emptyList(),Collections.emptyMap());
        HtcM10SceneAssetLoader.Control child=new HtcM10SceneAssetLoader.Control(
                "child",null,Collections.emptyList(),"weather_icon.pn",
                "unmapped",null,null,false,new JSONObject(),new JSONObject(),
                Collections.emptyList(),Collections.emptyMap());
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene(
                "fixture.m10",java.util.Arrays.asList(parent,child),Collections.emptyMap());
        assertTrue(HtcM10TextureRenderer.hasHiddenAncestor(scene,child,
                Collections.singletonMap("parent",Boolean.FALSE)));
    }

    @Test public void digitSpritesInheritLiveFramesThroughRecoveredChildOffsetParents() {
        HtcM10SceneAssetLoader.Control parent=new HtcM10SceneAssetLoader.Control(
                "parent",null,Collections.singletonList("child"),"timeline.top_0_minu",
                "FxTimelineControl",null,null,false,new JSONObject(),new JSONObject(),
                Collections.emptyList(),Collections.emptyMap());
        HtcM10SceneAssetLoader.Control child=new HtcM10SceneAssetLoader.Control(
                "child",null,Collections.emptyList(),"digit_8.png",
                "FxDynamicImage",null,null,false,new JSONObject(),new JSONObject(),
                Collections.emptyList(),Collections.emptyMap());
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene(
                "fixture.m10",java.util.Arrays.asList(parent,child),Collections.emptyMap());
        Map<String,Float> liveFrames=Collections.singletonMap("parent",3f);
        assertTrue("flattened sprite must resolve the owning live DigitControl timeline",
                "parent".equals(HtcM10CanvasRenderer.digitTimelineForControl(
                        scene,child,liveFrames)));
    }

    @Test public void usesStandardBitmapCornersWhenNoUvPayloadExists() throws Exception {
        assertArrayEquals(new float[]{0,0,100,0,100,200,0,200},
                HtcM10TextureRenderer.sourcePoints(control(Collections.emptyMap()),100,200),0.001f);
    }
}
