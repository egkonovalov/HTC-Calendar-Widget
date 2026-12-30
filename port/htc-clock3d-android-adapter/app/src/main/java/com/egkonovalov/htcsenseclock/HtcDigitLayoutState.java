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
        // The original special-cases 24-hour controls: always display both slots,
        // including a leading zero. Other counters use the centered glyph for 0..9.
        boolean useDouble = current >= 10 || maxNumber == 24;
        return new HtcDigitLayoutState(tens, ones, useDouble);
    }
}
