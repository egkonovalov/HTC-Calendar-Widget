package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import static org.junit.Assert.*;

public class HtcM10CanvasRendererFontIdTest {
    @Test public void parsesRobotoFamilyAndAuthoredSize() {
        assertEquals("Roboto",HtcM10CanvasRenderer.fontFamilyFromFontId("Roboto20"));
        assertEquals(20f,HtcM10CanvasRenderer.fontSizeFromFontId("Roboto20",13f),0f);
        assertEquals(26f,HtcM10CanvasRenderer.fontSizeFromFontId("Roboto26",13f),0f);
    }

    @Test public void fallsBackForMissingOrMalformedFontIds() {
        assertEquals("sans-serif",HtcM10CanvasRenderer.fontFamilyFromFontId(null));
        assertEquals("Roboto",HtcM10CanvasRenderer.fontFamilyFromFontId("Roboto"));
        assertEquals(13f,HtcM10CanvasRenderer.fontSizeFromFontId(null,13f),0f);
        assertEquals(13f,HtcM10CanvasRenderer.fontSizeFromFontId("Roboto",13f),0f);
        assertEquals(13f,HtcM10CanvasRenderer.fontSizeFromFontId("Roboto0",13f),0f);
    }
}
