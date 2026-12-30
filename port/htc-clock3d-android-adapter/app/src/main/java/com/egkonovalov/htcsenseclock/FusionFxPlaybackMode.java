package com.egkonovalov.htcsenseclock;

/** Values recovered from com.htc.fusion.fx.FxPlaybackMode in the original HTC framework. */
public enum FusionFxPlaybackMode {
    NOT_SET(-1),
    STOP_AT_END(0),
    LOOPING(1),
    PING_PONG(2);

    private final int nativeValue;

    FusionFxPlaybackMode(int nativeValue) {
        this.nativeValue = nativeValue;
    }

    public int nativeValue() {
        return nativeValue;
    }

    public static FusionFxPlaybackMode fromNativeValue(int value) {
        for (FusionFxPlaybackMode mode : values()) {
            if (mode.nativeValue == value) return mode;
        }
        throw new IllegalArgumentException("Unknown HTC Fusion FX playback mode: " + value);
    }
}
