package com.egkonovalov.htcsenseclock;

/** Digit-layer selection for the port: hours and minutes always render as two digits. */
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
        // Keep a leading zero for every single-digit hour (00..09) as well as minutes.
        // The center-only shortcut from the original control is intentionally disabled.
        boolean useDouble = true;
        return new HtcDigitLayoutState(tens, ones, useDouble);
    }
}
