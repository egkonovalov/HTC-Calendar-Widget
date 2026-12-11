package com.htc.calendarwidget;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Public-API replacement for HTC's hidden android.util.DayOfMonthCursor.
 *
 * The original MonthViewWidget uses a six-row, seven-column (42-cell) grid
 * whose first weekday comes from Settings.System["calendar_start_weekday"].
 * This class preserves that model without linking the app to hidden APIs.
 */
public final class OriginalMonthGrid {
    public static final int COLUMNS = 7;
    public static final int ROWS = 6;
    public static final int CELL_COUNT = COLUMNS * ROWS;

    private OriginalMonthGrid() { }

    /**
     * Build the original 42-cell month window.
     * @param month zero-based month, matching java.util.Calendar
     * @param weekStartDay Calendar.SUNDAY ... Calendar.SATURDAY
     */
    public static List<DayCell> build(
            int year, int month, int weekStartDay,
            LocalDate today, Set<LocalDate> eventDates) {
        if (month < Calendar.JANUARY || month > Calendar.DECEMBER) {
            throw new IllegalArgumentException("month must be 0..11");
        }

        int start = normalizeWeekStart(weekStartDay);
        LocalDate firstOfMonth = LocalDate.of(year, month + 1, 1);
        LocalDate firstCell = firstOfMonth.with(
                TemporalAdjusters.previousOrSame(toDayOfWeek(start)));
        Set<LocalDate> events = eventDates == null
                ? Collections.<LocalDate>emptySet() : eventDates;

        List<DayCell> cells = new ArrayList<>(CELL_COUNT);
        for (int index = 0; index < CELL_COUNT; index++) {
            LocalDate date = firstCell.plusDays(index);
            cells.add(new DayCell(
                    index, index / COLUMNS, index % COLUMNS, date,
                    date.getYear() == year && date.getMonthValue() == month + 1,
                    date.equals(today), events.contains(date)));
        }
        return Collections.unmodifiableList(cells);
    }

    public static LocalDate dateAt(List<DayCell> cells, int row, int column) {
        if (cells == null || cells.size() != CELL_COUNT) {
            throw new IllegalArgumentException("cells must contain exactly 42 dates");
        }
        if (row < 0 || row >= ROWS || column < 0 || column >= COLUMNS) {
            throw new IndexOutOfBoundsException("row=" + row + ", column=" + column);
        }
        return cells.get(row * COLUMNS + column).date;
    }

    public static int normalizeWeekStart(int value) {
        return value >= Calendar.SUNDAY && value <= Calendar.SATURDAY
                ? value : Calendar.getInstance().getFirstDayOfWeek();
    }

    private static DayOfWeek toDayOfWeek(int value) {
        return value == Calendar.SUNDAY ? DayOfWeek.SUNDAY : DayOfWeek.of(value - 1);
    }

    public static final class DayCell {
        public final int index;
        public final int row;
        public final int column;
        public final LocalDate date;
        public final int dayOfMonth;
        public final boolean inCurrentMonth;
        public final boolean today;
        public final boolean hasEvents;

        private DayCell(int index, int row, int column, LocalDate date,
                        boolean inCurrentMonth, boolean today, boolean hasEvents) {
            this.index = index;
            this.row = row;
            this.column = column;
            this.date = date;
            this.dayOfMonth = date.getDayOfMonth();
            this.inCurrentMonth = inCurrentMonth;
            this.today = today;
            this.hasEvents = hasEvents;
        }
    }
}
