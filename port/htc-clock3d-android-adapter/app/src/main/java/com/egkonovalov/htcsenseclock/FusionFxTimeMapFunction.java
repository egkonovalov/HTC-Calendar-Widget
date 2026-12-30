package com.egkonovalov.htcsenseclock;

/** Easing identifiers recovered from the original HTC FxTimeMapFunction class. */
public enum FusionFxTimeMapFunction {
    LINEAR(0),
    EASE_IN_QUAD(1), EASE_OUT_QUAD(2), EASE_IN_OUT_QUAD(3), EASE_OUT_IN_QUAD(4),
    EASE_IN_CUBIC(5), EASE_OUT_CUBIC(6), EASE_IN_OUT_CUBIC(7), EASE_OUT_IN_CUBIC(8),
    EASE_IN_QUART(9), EASE_OUT_QUART(10), EASE_IN_OUT_QUART(11), EASE_OUT_IN_QUART(12),
    EASE_IN_QUINT(13), EASE_OUT_QUINT(14), EASE_IN_OUT_QUINT(15), EASE_OUT_IN_QUINT(16),
    EASE_IN_SINE(17), EASE_OUT_SINE(18), EASE_IN_OUT_SINE(19), EASE_OUT_IN_SINE(20),
    EASE_IN_EXPO(21), EASE_OUT_EXPO(22), EASE_IN_OUT_EXPO(23), EASE_OUT_IN_EXPO(24),
    EASE_IN_CIRC(25), EASE_OUT_CIRC(26), EASE_IN_OUT_CIRC(27), EASE_OUT_IN_CIRC(28),
    EASE_IN_ELASTIC(29), EASE_OUT_ELASTIC(30), EASE_IN_OUT_ELASTIC(31), EASE_OUT_IN_ELASTIC(32),
    EASE_IN_BACK(33), EASE_OUT_BACK(34), EASE_IN_OUT_BACK(35), EASE_OUT_IN_BACK(36),
    EASE_IN_BOUNCE(37), EASE_OUT_BOUNCE(38), EASE_IN_OUT_BOUNCE(39), EASE_OUT_IN_BOUNCE(40);

    private final int nativeValue;

    FusionFxTimeMapFunction(int nativeValue) {
        this.nativeValue = nativeValue;
    }

    public int nativeValue() {
        return nativeValue;
    }

    public static FusionFxTimeMapFunction fromNativeValue(int value) {
        for (FusionFxTimeMapFunction function : values()) {
            if (function.nativeValue == value) return function;
        }
        throw new IllegalArgumentException("Unknown HTC Fusion FX time-map function: " + value);
    }
}
