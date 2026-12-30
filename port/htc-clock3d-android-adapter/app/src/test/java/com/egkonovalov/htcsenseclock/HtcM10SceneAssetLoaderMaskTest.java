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
