package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import static org.junit.Assert.*;

public class HtcDigitLayoutStateTest {
    @Test public void twentyFourHourClockCentersSingleDigitHours() {
        HtcDigitLayoutState zero=HtcDigitLayoutState.forNumber(0,24);
        HtcDigitLayoutState nine=HtcDigitLayoutState.forNumber(9,24);
        HtcDigitLayoutState ten=HtcDigitLayoutState.forNumber(10,24);
        assertFalse(zero.showDoubleDigits);
        assertTrue(zero.showCenterDigit);
        assertFalse(nine.showDoubleDigits);
        assertTrue(nine.showCenterDigit);
        assertTrue(ten.showDoubleDigits);
        assertFalse(ten.showCenterDigit);
    }

    @Test public void minuteCounterAlwaysUsesTwoDigitSlots() {
        for(int minute=0;minute<60;minute++) {
            HtcDigitLayoutState state=HtcDigitLayoutState.forNumber(minute,60);
            assertTrue("minute "+minute,state.showDoubleDigits);
            assertFalse("minute "+minute,state.showCenterDigit);
            assertEquals(minute/10,state.tensFrame);
            assertEquals(minute%10,state.onesFrame);
        }
    }

    @Test public void valuesWrapAtConfiguredMaximum() {
        HtcDigitLayoutState wrapped=HtcDigitLayoutState.forNumber(60,60);
        assertTrue(wrapped.showDoubleDigits);
        assertEquals(0,wrapped.tensFrame);
        assertEquals(0,wrapped.onesFrame);
    }
}
