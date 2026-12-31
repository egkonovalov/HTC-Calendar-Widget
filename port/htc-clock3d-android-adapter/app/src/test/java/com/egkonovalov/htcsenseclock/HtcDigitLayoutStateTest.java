package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import static org.junit.Assert.*;

public class HtcDigitLayoutStateTest {
    @Test public void everyHourUsesTwoDigitSlotsIncludingLeadingZero() {
        for(int hour=0;hour<24;hour++) {
            HtcDigitLayoutState state=HtcDigitLayoutState.forNumber(hour,24);
            assertTrue("hour "+hour,state.showDoubleDigits);
            assertFalse("hour "+hour,state.showCenterDigit);
            assertEquals(hour/10,state.tensFrame);
            assertEquals(hour%10,state.onesFrame);
        }
        HtcDigitLayoutState seven=HtcDigitLayoutState.forNumber(7,24);
        assertEquals(0,seven.tensFrame);
        assertEquals(7,seven.onesFrame);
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
