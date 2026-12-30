package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import static org.junit.Assert.*;

public class HtcM10CanvasRendererFontIdTest {
    @Test public void parsesRobotoFamilyAndAuthoredSize() {
        assertEquals("sans-serif",HtcM10CanvasRenderer.fontFamilyFromFontId("Roboto20"));
        assertEquals(20f,HtcM10CanvasRenderer.fontSizeFromFontId("Roboto20",13f),0f);
        assertEquals(26f,HtcM10CanvasRenderer.fontSizeFromFontId("Roboto26",13f),0f);
    }

    @Test public void parsesBoldAndItalicWeightSuffixes() {
        assertEquals("sans-serif",HtcM10CanvasRenderer.fontFamilyFromFontId("Roboto22B"));
        assertEquals(22f,HtcM10CanvasRenderer.fontSizeFromFontId("Roboto22B",13f),0f);
        assertEquals(android.graphics.Typeface.BOLD,
                HtcM10CanvasRenderer.fontStyleFromFontId("Roboto22B"));
        assertEquals(android.graphics.Typeface.ITALIC,
                HtcM10CanvasRenderer.fontStyleFromFontId("Roboto20I"));
        assertEquals(android.graphics.Typeface.BOLD_ITALIC,
                HtcM10CanvasRenderer.fontStyleFromFontId("Roboto18BI"));
    }

    @Test public void mapsUnavailableHtcHelveticaThinToAndroidThinSans() {
        assertEquals("sans-serif-thin",HtcM10CanvasRenderer.fontFamilyFromFontId(
                "HelveticaNeueLT Pro 35 Th140"));
        assertEquals(140f,HtcM10CanvasRenderer.fontSizeFromFontId(
                "HelveticaNeueLT Pro 35 Th140",13f),0f);
    }

    @Test public void fallsBackForMissingOrMalformedFontIds() {
        assertEquals("sans-serif",HtcM10CanvasRenderer.fontFamilyFromFontId(null));
        assertEquals("sans-serif",HtcM10CanvasRenderer.fontFamilyFromFontId("Roboto"));
        assertEquals(13f,HtcM10CanvasRenderer.fontSizeFromFontId(null,13f),0f);
        assertEquals(13f,HtcM10CanvasRenderer.fontSizeFromFontId("Roboto",13f),0f);
        assertEquals(13f,HtcM10CanvasRenderer.fontSizeFromFontId("Roboto0",13f),0f);
    }
}
