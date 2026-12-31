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

    @Test public void decodesAuthoredM10LineHeightAsIntegerWrapperWord() throws Exception {
        Map<String,HtcM10SceneAssetLoader.Property> properties=new LinkedHashMap<>();
        properties.put("LineHeight",HtcM10SceneAssetLoader.Property.raw(
                "22474a0e",null,65L,"0x00000000"));
        HtcM10SceneAssetLoader.Control control=new HtcM10SceneAssetLoader.Control(
                "0x1",null,Collections.emptyList(),"label","FxTextLabel",null,null,false,
                new JSONObject(),new JSONObject(),Collections.emptyList(),properties);
        assertEquals(65,HtcM10CanvasRenderer.lineHeightFromControl(control));
    }

    @Test public void readsNativeVerticalAlignmentEnumFromWrapperWord() throws Exception {
        assertEquals(0,HtcM10CanvasRenderer.verticalAlignmentFromControl(label(0L)));
        assertEquals(1,HtcM10CanvasRenderer.verticalAlignmentFromControl(label(1L)));
        assertEquals(2,HtcM10CanvasRenderer.verticalAlignmentFromControl(label(2L)));
        assertEquals(0,HtcM10CanvasRenderer.verticalAlignmentFromControl(label(99L)));
    }

    @Test public void readsNativeEllipsisModeAsNumericLayoutSelector() throws Exception {
        HtcM10SceneAssetLoader.Control control=label(0L);
        Map<String,HtcM10SceneAssetLoader.Property> properties=new LinkedHashMap<>();
        properties.put("Ellipsis",HtcM10SceneAssetLoader.Property.raw(
                "marker",null,Float.floatToIntBits(1f)&0xffffffffL,"0x00000000"));
        control=new HtcM10SceneAssetLoader.Control("0x1",null,Collections.emptyList(),
                "label","FxTextLabel",null,null,false,new JSONObject(),new JSONObject(),
                Collections.emptyList(),properties);
        assertEquals(1,HtcM10CanvasRenderer.ellipsisModeFromControl(control));
    }

    @Test public void decodesAuthoredTextAreaWidthFromTypedSizePayload() throws Exception {
        HtcM10SceneAssetLoader.Control control=label(0L);
        Map<String,HtcM10SceneAssetLoader.Property> properties=new LinkedHashMap<>();
        properties.put("Size",HtcM10SceneAssetLoader.Property.raw(
                "22474a0e00809043",null,1065353216L,"0x00000000"));
        control=new HtcM10SceneAssetLoader.Control("0x1",null,Collections.emptyList(),
                "label","FxTextLabel",null,null,false,new JSONObject(),new JSONObject(),
                Collections.emptyList(),properties);
        assertEquals(289f,HtcM10CanvasRenderer.textAreaWidthFromControl(control),0f);
    }

    @Test public void zeroTextAreaWidthRemainsUnbounded() throws Exception {
        HtcM10SceneAssetLoader.Control control=label(0L);
        Map<String,HtcM10SceneAssetLoader.Property> properties=new LinkedHashMap<>();
        properties.put("Size",HtcM10SceneAssetLoader.Property.raw(
                "22474a0e00000000",null,1065353216L,"0x00000000"));
        control=new HtcM10SceneAssetLoader.Control("0x1",null,Collections.emptyList(),
                "label","FxTextLabel",null,null,false,new JSONObject(),new JSONObject(),
                Collections.emptyList(),properties);
        assertEquals(0f,HtcM10CanvasRenderer.textAreaWidthFromControl(control),0f);
    }

    private static final HtcM10CanvasRenderer.TextMetrics METRICS =
            new HtcM10CanvasRenderer.TextMetrics() {
        @Override public int breakText(String text,float width) {
            float used=0f;
            int count=0;
            while(count<text.length()) {
                int cp=text.codePointAt(count);
                float advance=10f;
                if(used+advance>width) break;
                used+=advance;
                count+=Character.charCount(cp);
            }
            return count;
        }
        @Override public float measureText(String text) {
            return text.codePointCount(0,text.length())*10f;
        }
    };

    @Test public void wrapsMultilineTextToAuthoredWidthAndLineLimit() {
        String[] lines=HtcM10CanvasRenderer.layoutLines("one two three four",METRICS,
                71f,true,2);
        assertEquals(2,lines.length);
        assertTrue(METRICS.measureText(lines[0])<=71f);
        assertTrue(METRICS.measureText(lines[1])<=71f);
        assertTrue(lines[1].endsWith("…"));
    }

    @Test public void keepsSingleLineWhenMultilineIsDisabled() {
        String[] lines=HtcM10CanvasRenderer.layoutLines("one two three",METRICS,10f,false,3);
        assertArrayEquals(new String[]{"one two three"},lines);
    }

    @Test public void doesNotSplitSurrogatePairsAtNarrowWidths() {
        String[] lines=HtcM10CanvasRenderer.layoutLines("😀abc",METRICS,1f,true,2);
        assertEquals(2,lines.length);
        assertEquals("😀",lines[0]);
    }

    @Test public void mirrorsNativeVerticalPositionAdjustmentFactors() {
        Paint.FontMetrics metrics=new Paint.FontMetrics();
        metrics.ascent=-10f;
        metrics.descent=3f;
        assertEquals(-6f,HtcM10CanvasRenderer.nativeVerticalPositionAdjustment(
                metrics,0,1,20f,0f,0,false,13f),0f);
        assertEquals(-13f,HtcM10CanvasRenderer.nativeVerticalPositionAdjustment(
                metrics,0,2,20f,0f,0,false,13f),0f);
        assertEquals(0f,HtcM10CanvasRenderer.nativeVerticalPositionAdjustment(
                metrics,2,20,50f,0f,0,false,13f),0f);
        assertEquals(-5f,HtcM10CanvasRenderer.nativeVerticalPositionAdjustment(
                metrics,0,20,20f,0.5f,2,false,13f),0f);
        assertEquals(4f,HtcM10CanvasRenderer.nativeVerticalPositionAdjustment(
                metrics,1,1,20f,0f,0,true,13f),0f);
    }
}
