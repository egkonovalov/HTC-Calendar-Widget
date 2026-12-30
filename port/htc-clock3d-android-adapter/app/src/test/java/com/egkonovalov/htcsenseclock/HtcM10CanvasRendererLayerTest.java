package com.egkonovalov.htcsenseclock;

import org.json.JSONObject;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeSet;

import static org.junit.Assert.*;

public class HtcM10CanvasRendererLayerTest {
    private HtcM10SceneAssetLoader.Control label(String offset,String name,float layer) {
        Map<String,HtcM10SceneAssetLoader.Property> properties=new LinkedHashMap<>();
        properties.put("Layer",HtcM10SceneAssetLoader.Property.value(layer));
        return new HtcM10SceneAssetLoader.Control(offset,null,Collections.emptyList(),
                name,"FxTextLabel",null,null,false,new JSONObject(),new JSONObject(),
                Collections.emptyList(),properties);
    }

    @Test public void collectsTextLayersInNativeDrawOrder() {
        HtcM10SceneAssetLoader.Control low=label("0x1","info",500f);
        HtcM10SceneAssetLoader.Control high=label("0x2","weather",601f);
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene(
                "fixture.m10",Arrays.asList(high,low),Collections.emptyMap());
        Map<String,String> text=new LinkedHashMap<>();
        text.put("info","status");
        text.put("weather","sunny");
        assertEquals(new TreeSet<>(Arrays.asList(500,601)),
                HtcM10CanvasRenderer.textLabelLayers(scene,text,Collections.emptyMap(),null));
    }

    @Test public void excludesTextLabelsHiddenByTimelineVisibilityOverrides() {
        HtcM10SceneAssetLoader.Control low=label("0x1","info",500f);
        HtcM10SceneAssetLoader.Control high=label("0x2","weather",601f);
        HtcM10SceneAssetLoader.Scene scene=new HtcM10SceneAssetLoader.Scene(
                "fixture.m10",Arrays.asList(low,high),Collections.emptyMap());
        Map<String,String> text=new LinkedHashMap<>();
        text.put("info","status");
        text.put("weather","sunny");
        Map<String,Boolean> visibility=new LinkedHashMap<>();
        visibility.put("0x1",false);
        assertEquals(new TreeSet<>(Collections.singletonList(601)),
                HtcM10CanvasRenderer.textLabelLayers(scene,text,Collections.emptyMap(),visibility));
    }
}
