package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import static org.junit.Assert.*;

public class HtcDigitSlotStateTest {
    private HtcDigitFlipSequence.Step step(int from, int to, int max) {
        return new HtcDigitFlipSequence.Step(from, to, 1, 0.5f, max);
    }

    @Test public void assignsOldAndIncomingLayoutsToOriginalFourSlots() {
        HtcDigitSlotState state = step(9, 10, 60).slotState();
        assertEquals(4, state.slots().size());
        assertTrue(state.slot(0).incoming);
        assertFalse(state.slot(1).incoming);
        assertFalse(state.slot(2).incoming);
        assertTrue(state.slot(3).incoming);
        assertEquals(9, state.slot(1).digits.centerFrame);
        assertEquals(9, state.slot(2).digits.centerFrame);
        assertEquals(1, state.slot(0).digits.tensFrame);
        assertEquals(0, state.slot(0).digits.onesFrame);
    }

    @Test public void centersSingleDigitHoursOnTwentyFourHourClock() {
        HtcDigitSlotState state=step(8,9,24).slotState();
        assertTrue(state.slot(0).digits.showDoubleDigits);
        assertFalse(state.slot(0).digits.showCenterDigit);
        assertEquals(0,state.slot(0).digits.tensFrame);
        assertEquals(9,state.slot(0).digits.onesFrame);
        assertEquals(9,state.slot(0).digits.centerFrame);
    }

    @Test public void rejectsInvalidSlotIndex() {
        HtcDigitSlotState state = step(1, 2, 60).slotState();
        try {
            state.slot(4);
            fail("expected index exception");
        } catch (IndexOutOfBoundsException expected) {
            // expected
        }
    }
}
