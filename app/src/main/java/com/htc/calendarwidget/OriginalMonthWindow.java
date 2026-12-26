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

    /**
     * Creates the original three-slot window centred on a month offset from the
     * supplied date. This is the same offset calculation used by widget taps.
     */
    public static OriginalMonthWindow atOffset(Calendar date, int monthOffset) {
        OriginalMonthWindow window = around(date);
        if (monthOffset == 0) return window;
        int direction = monthOffset < 0 ? -1 : 1;
        for (int step = 0; step < Math.abs(monthOffset); step++) {
            window.move(direction);
        }
        return window;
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

    /** Original MonthViewWidget uses FxListViewEvent type 30 for selection. */
    public static final int EVENT_SELECTION = 30;
    public static final int MIN_SELECTION_DISTANCE = 250;

    /**
     * Decodes the original MonthViewWidget$3 selection branch.
     * Event type 30 is accepted only when |selectedIndex-currentIndex| > 250.
     * A lower selected index selects MonthData[0], a higher one MonthData[2].
     */
    public static Selection resolveSelection(
            int eventType, int selectedIndex, int currentIndex) {
        if (eventType != EVENT_SELECTION) return Selection.ignored();
        long distance = Math.abs((long) selectedIndex - currentIndex);
        if (distance <= MIN_SELECTION_DISTANCE) return Selection.ignored();
        return selectedIndex < currentIndex
                ? new Selection(true, -1, PREVIOUS_SLOT)
                : new Selection(true, 1, NEXT_SLOT);
    }

    /** Compatibility helper for callers that only need the direction. */
    public static int directionForSelection(int selectedIndex, int currentIndex) {
        Selection selection = resolveSelection(
                EVENT_SELECTION, selectedIndex, currentIndex);
        return selection.accepted ? selection.direction : 0;
    }

    public static final class Selection {
        public final boolean accepted;
        /** -1 = previous month, +1 = next month, 0 = ignored. */
        public final int direction;
        /** Index in the original three-entry MonthData array. */
        public final int monthDataSlot;

        private Selection(boolean accepted, int direction, int monthDataSlot) {
            this.accepted = accepted;
            this.direction = direction;
            this.monthDataSlot = monthDataSlot;
        }

        private static Selection ignored() {
            return new Selection(false, 0, CURRENT_SLOT);
        }
    }

    private static void checkSlot(int slot) {
        if (slot < 0 || slot >= SLOT_COUNT) {
            throw new IndexOutOfBoundsException("slot=" + slot);
        }
    }
}
