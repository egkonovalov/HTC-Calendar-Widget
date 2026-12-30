package com.egkonovalov.htcsenseclock;

import static org.junit.Assert.assertEquals;

import org.json.JSONObject;
import org.junit.Test;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public class HtcM10ConditionSceneRendererTest {
    private HtcM10SceneAssetLoader.Scene scene(String dimensionsRaw) {
        Map<String,HtcM10SceneAssetLoader.Property> properties=new LinkedHashMap<>();
        if(dimensionsRaw!=null)
            properties.put("Dimensions",HtcM10SceneAssetLoader.Property.raw(dimensionsRaw));
        HtcM10SceneAssetLoader.Control root=new HtcM10SceneAssetLoader.Control(
                "0x10",null,Collections.emptyList(),"forecast_0","unmapped",
                null,null,false,new JSONObject(),new JSONObject(),
                Collections.emptyList(),properties);
        return new HtcM10SceneAssetLoader.Scene("weather_m_01.m10",
                Collections.singletonList(root),Collections.singletonMap(root.name,root));
    }

    @Test public void readsThe120UnitSourceDimensionsOfWeatherMScenes() {
        assertEquals(120,HtcM10ConditionSceneRenderer.sceneSize(
                scene("22474a0e78000000")));
    }

    @Test public void keepsThe480UnitFallbackForLegacyConditionScenes() {
        assertEquals(480,HtcM10ConditionSceneRenderer.sceneSize(scene(null)));
    }

    @Test public void samplesWeatherIconAtItsFullyVisibleLoadedFrame() {
        HtcM10SceneAssetLoader.Control root=new HtcM10SceneAssetLoader.Control(
                "0x10",null,Collections.emptyList(),"forecast_0","unmapped",
                null,null,false,new JSONObject(),new JSONObject(),
                Collections.emptyList(),Collections.emptyMap());
        Map<String,HtcM10SceneAssetLoader.Property> properties=new LinkedHashMap<>();
        properties.put("Opacity",HtcM10SceneAssetLoader.Property.track(
                HtcM10DecodedTrack.scalar(new int[]{0,30,40},new float[]{0f,1f,0f}),
                new JSONObject(),"header"));
        HtcM10SceneAssetLoader.Control icon=new HtcM10SceneAssetLoader.Control(
                "0x20","0x10",Collections.emptyList(),"weather_m_01.pn","unmapped",
                null,null,false,new JSONObject(),new JSONObject(),
                Collections.emptyList(),properties);
        Map<String,HtcM10SceneAssetLoader.Control> byName=new LinkedHashMap<>();
        byName.put(root.name,root);byName.put(icon.name,icon);
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene(
                "weather_m_01.m10",java.util.Arrays.asList(root,icon),byName);
        HtcM10ControlFrame frame=HtcM10ConditionSceneRenderer
                .staticFrameOverrides(scene,30f).get("0x20");
        assertEquals(1f,frame.floats("Opacity")[0],0.0001f);
    }
}
