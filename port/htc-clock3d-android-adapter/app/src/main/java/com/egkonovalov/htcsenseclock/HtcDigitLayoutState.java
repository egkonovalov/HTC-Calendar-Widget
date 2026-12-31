package com.egkonovalov.htcsenseclock;

/** Exact digit-layer selection rules recovered from the original HTC DigitControl.setDigit(). */
public final class HtcDigitLayoutState {
    public final int tensFrame;
    public final int onesFrame;
    public final int centerFrame;
    public final boolean showDoubleDigits;
    public final boolean showCenterDigit;

    private HtcDigitLayoutState(int tens, int ones, boolean useDouble) {
        tensFrame = tens;
        onesFrame = ones;
        centerFrame = ones;
        showDoubleDigits = useDouble;
        showCenterDigit = !useDouble;
    }

    public static HtcDigitLayoutState forNumber(int number, int maxNumber) {
        if (maxNumber <= 0) throw new IllegalArgumentException("maxNumber must be positive");
        int current = Math.floorMod(number, maxNumber);
        int tens = current / 10;
        int ones = current % 10;
        // Original DigitControl.setDigit(): only 24-hour controls center 0..9.
        // Other counters (notably minutes, maxNumber=60) always show two slots.
        boolean useDouble = current >= 10 || maxNumber != 24;
        return new HtcDigitLayoutState(tens, ones, useDouble);
    }
}
