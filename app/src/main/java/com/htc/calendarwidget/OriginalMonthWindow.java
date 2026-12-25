package com.htc.calendarwidget;

import java.util.Calendar;

/**
 * Portable state model for HTC MonthViewWidget's three-slot month list.
 *
 * DEX trace evidence: MonthViewWidget keeps three MonthData entries around the
 * selected month. FxListViewEvent.selectedIndex is compared with the selected
 * index; crossing to an adjacent slot changes the selected month, updates the
 * title, and reloads event days. This class models that window without relying
 * on the unavailable HTC Fusion list-view classes.
 */
public final class OriginalMonthWindow {
    public static final int SLOT_COUNT = 3;
    public static final int PREVIOUS_SLOT = 0;
    public static final int CURRENT_SLOT = 1;
    public static final int NEXT_SLOT = 2;

    private final Calendar[] months = new Calendar[SLOT_COUNT];

    public OriginalMonthWindow(int year, int zeroBasedMonth) {
        Calendar center = Calendar.getInstance();
        center.clear();
        center.set(year, zeroBasedMonth, 1, 12, 0, 0);
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            Calendar month = (Calendar) center.clone();
            month.add(Calendar.MONTH, slot - CURRENT_SLOT);
            months[slot] = month;
        }
    }

    /** Creates the three-month window around the supplied date. */
    public static OriginalMonthWindow around(Calendar date) {
        if (date == null) throw new IllegalArgumentException("date == null");
        return new OriginalMonthWindow(
                date.get(Calendar.YEAR), date.get(Calendar.MONTH));
    }

    /** Returns a defensive copy of one of the three month values. */
    public Calendar monthAt(int slot) {
        checkSlot(slot);
        return (Calendar) months[slot].clone();
    }

    /**
     * Moves the window by one month and returns the new centre month.
     * direction is -1 for previous and +1 for next.
     */
    public Calendar move(int direction) {
        if (direction != -1 && direction != 1) {
            throw new IllegalArgumentException("direction must be -1 or +1");
        }
        Calendar nextCenter = (Calendar) months[CURRENT_SLOT].clone();
        nextCenter.add(Calendar.MONTH, direction);
        OriginalMonthWindow shifted = new OriginalMonthWindow(
                nextCenter.get(Calendar.YEAR), nextCenter.get(Calendar.MONTH));
        for (int i = 0; i < SLOT_COUNT; i++) {
            months[i].setTimeInMillis(shifted.months[i].getTimeInMillis());
        }
        return monthAt(CURRENT_SLOT);
    }

    /**
     * Mirrors the original list's swipe acceptance rule: ignore a displacement
     * within 250 index units; otherwise use the sign to choose the month.
     */
    public static int directionForSelection(int selectedIndex, int currentIndex) {
        long distance = Math.abs((long) selectedIndex - currentIndex);
        if (distance <= 250L) return 0;
        return selectedIndex < currentIndex ? -1 : 1;
    }

    private static void checkSlot(int slot) {
        if (slot < 0 || slot >= SLOT_COUNT) {
            throw new IndexOutOfBoundsException("slot=" + slot);
        }
    }
}
