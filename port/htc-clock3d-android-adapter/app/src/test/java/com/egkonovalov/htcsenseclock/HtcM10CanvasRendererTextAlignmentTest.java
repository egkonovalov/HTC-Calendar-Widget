package com.egkonovalov.htcsenseclock;

import android.graphics.Paint;

import org.json.JSONObject;
import org.junit.Test;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.Assert.*;

public class HtcM10CanvasRendererTextAlignmentTest {
    private HtcM10SceneAssetLoader.Control label(long alignment) throws Exception {
        Map<String,HtcM10SceneAssetLoader.Property> properties=new LinkedHashMap<>();
        properties.put("VertAlignment",HtcM10SceneAssetLoader.Property.raw(
                "marker",null,alignment,"0x00000000"));
        return new HtcM10SceneAssetLoader.Control("0x1",null,Collections.emptyList(),
                "label","FxTextLabel",null,null,false,new JSONObject(),new JSONObject(),
                Collections.emptyList(),properties);
    }

    @Test public void readsNativeVerticalAlignmentEnumFromWrapperWord() throws Exception {
        assertEquals(0,HtcM10CanvasRenderer.verticalAlignmentFromControl(label(0L)));
        assertEquals(1,HtcM10CanvasRenderer.verticalAlignmentFromControl(label(1L)));
        assertEquals(2,HtcM10CanvasRenderer.verticalAlignmentFromControl(label(2L)));
        assertEquals(0,HtcM10CanvasRenderer.verticalAlignmentFromControl(label(99L)));
    }

    @Test public void offsetsBaselineForTopCenterAndBottomAlignment() {
        Paint.FontMetrics metrics=new Paint.FontMetrics();
        metrics.ascent=-10f;
        metrics.descent=3f;
        assertEquals(10f,HtcM10CanvasRenderer.verticalBaselineOffset(metrics,0),0f);
        assertEquals(3.5f,HtcM10CanvasRenderer.verticalBaselineOffset(metrics,1),0f);
        assertEquals(-3f,HtcM10CanvasRenderer.verticalBaselineOffset(metrics,2),0f);
        assertEquals(10f,HtcM10CanvasRenderer.verticalBaselineOffset(metrics,99),0f);
    }
}
