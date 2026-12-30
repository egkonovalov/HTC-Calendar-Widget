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
}
