package com.htc.calendarwidget;

import static org.junit.Assert.*;

import java.util.Calendar;
import org.junit.Test;

public class OriginalMonthWindowTest {
    @Test public void createsPreviousCurrentAndNextMonthSlots() {
        OriginalMonthWindow window = new OriginalMonthWindow(2026, Calendar.JANUARY);
        assertMonth(window.monthAt(OriginalMonthWindow.PREVIOUS_SLOT), 2025, Calendar.DECEMBER);
        assertMonth(window.monthAt(OriginalMonthWindow.CURRENT_SLOT), 2026, Calendar.JANUARY);
        assertMonth(window.monthAt(OriginalMonthWindow.NEXT_SLOT), 2026, Calendar.FEBRUARY);
    }

    @Test public void movingWindowAcrossYearBoundaryKeepsThreeAdjacentMonths() {
        OriginalMonthWindow window = new OriginalMonthWindow(2026, Calendar.DECEMBER);
        Calendar center = window.move(1);
        assertMonth(center, 2027, Calendar.JANUARY);
        assertMonth(window.monthAt(OriginalMonthWindow.PREVIOUS_SLOT), 2026, Calendar.DECEMBER);
        assertMonth(window.monthAt(OriginalMonthWindow.NEXT_SLOT), 2027, Calendar.FEBRUARY);
    }

    @Test public void offsetMovesDisplayedMonthInBothDirections() {
        Calendar base = Calendar.getInstance();
        base.clear();
        base.set(2026, Calendar.MARCH, 15, 12, 0, 0);

        OriginalMonthWindow previous = OriginalMonthWindow.atOffset(base, -1);
        OriginalMonthWindow next = OriginalMonthWindow.atOffset(base, 1);

        assertMonth(previous.monthAt(OriginalMonthWindow.CURRENT_SLOT),
                2026, Calendar.FEBRUARY);
        assertMonth(next.monthAt(OriginalMonthWindow.CURRENT_SLOT),
                2026, Calendar.APRIL);
    }

    @Test public void offsetNavigationCrossesYearBoundary() {
        Calendar base = Calendar.getInstance();
        base.clear();
        base.set(2026, Calendar.DECEMBER, 15, 12, 0, 0);

        OriginalMonthWindow nextYear = OriginalMonthWindow.atOffset(base, 1);
        OriginalMonthWindow previousYear = OriginalMonthWindow.atOffset(base, -11);

        assertMonth(nextYear.monthAt(OriginalMonthWindow.CURRENT_SLOT),
                2027, Calendar.JANUARY);
        assertMonth(previousYear.monthAt(OriginalMonthWindow.CURRENT_SLOT),
                2026, Calendar.JANUARY);
    }

    @Test public void zeroOffsetKeepsCurrentMonth() {
        Calendar base = Calendar.getInstance();
        base.clear();
        base.set(2026, Calendar.JULY, 20, 12, 0, 0);

        OriginalMonthWindow window = OriginalMonthWindow.atOffset(base, 0);

        assertMonth(window.monthAt(OriginalMonthWindow.CURRENT_SLOT),
                2026, Calendar.JULY);
    }

    @Test public void originalSelectionEventChoosesPreviousSlot() {
        OriginalMonthWindow.Selection selection = OriginalMonthWindow.resolveSelection(
                OriginalMonthWindow.EVENT_SELECTION, 749, 1000);
        assertTrue(selection.accepted);
        assertEquals(-1, selection.direction);
        assertEquals(OriginalMonthWindow.PREVIOUS_SLOT, selection.monthDataSlot);
    }

    @Test public void originalSelectionEventChoosesNextSlot() {
        OriginalMonthWindow.Selection selection = OriginalMonthWindow.resolveSelection(
                OriginalMonthWindow.EVENT_SELECTION, 1251, 1000);
        assertTrue(selection.accepted);
        assertEquals(1, selection.direction);
        assertEquals(OriginalMonthWindow.NEXT_SLOT, selection.monthDataSlot);
    }

    @Test public void selectionAtOrBelowOriginal250ThresholdIsIgnored() {
        assertFalse(OriginalMonthWindow.resolveSelection(30, 750, 1000).accepted);
        assertFalse(OriginalMonthWindow.resolveSelection(30, 1250, 1000).accepted);
    }

    @Test public void nonSelectionListEventsDoNotChangeMonth() {
        assertFalse(OriginalMonthWindow.resolveSelection(1, 1500, 1000).accepted);
        assertFalse(OriginalMonthWindow.resolveSelection(2, 500, 1000).accepted);
    }

    private static void assertMonth(Calendar actual, int year, int month) {
        assertEquals(year, actual.get(Calendar.YEAR));
        assertEquals(month, actual.get(Calendar.MONTH));
        assertEquals(1, actual.get(Calendar.DAY_OF_MONTH));
    }
}
