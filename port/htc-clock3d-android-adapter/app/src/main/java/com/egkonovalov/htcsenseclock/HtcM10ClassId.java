package com.egkonovalov.htcsenseclock;

import java.nio.charset.StandardCharsets;

/** Native mode10 class-name hashing recovered from libmode10.so. */
public final class HtcM10ClassId {
    private HtcM10ClassId() {}

    public static final int CAMERA = 0x2b4171ce;
    public static final int TIMELINE = 0x19930c9c;

    /**
     * Mirrors the native helper at 0x4153c:
     * hash starts at 5381, then hash = hash * 33 + each encoded byte,
     * with the sign bit cleared before returning the class/property ID.
     *
     * The recovered built-in type names are ASCII. UTF-8 preserves those
     * bytes exactly and keeps this helper deterministic for adapter inputs.
     */
    public static int hash(String name) {
        if (name == null) throw new IllegalArgumentException("name is required");
        byte[] bytes = name.getBytes(StandardCharsets.UTF_8);
        int value = 5381;
        for (byte item : bytes) {
            value = value * 33 + (item & 0xff);
        }
        return value & 0x7fffffff;
    }
}
