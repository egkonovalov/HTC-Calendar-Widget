package com.egkonovalov.htcsenseclock;

import java.util.Collection;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Resolves M10 surface names to exact extracted HTC texture-map keys. */
public final class HtcM10TextureNameResolver {
    private static final Pattern DIGIT_SURFACE =
            Pattern.compile("^([0-9])_(?:top|bottom)$", Pattern.CASE_INSENSITIVE);

    private HtcM10TextureNameResolver() {}

    public static String resolve(String controlName, Collection<String> availableKeys) {
        if (controlName == null || availableKeys == null || availableKeys.isEmpty()) return null;
        String name = controlName.trim();
        if (name.isEmpty()) return null;

        Matcher digit = DIGIT_SURFACE.matcher(name);
        String requested = digit.matches()
                ? "common_digit_" + digit.group(1) + ".png" : name;
        String key = findIgnoreCase(availableKeys, requested);
        if (key != null) return key;

        // M10 scene names use the historical ".pn" suffix while APK entries
        // are PNG files. This is an extension alias only, not a fuzzy match.
        if (requested.toLowerCase(Locale.ROOT).endsWith(".pn")) {
            String png = requested.substring(0, requested.length() - 3) + ".png";
            key = findIgnoreCase(availableKeys, png);
            if (key != null) return key;
        }
        return null;
    }

    public static boolean looksLikeTextureControl(String controlName) {
        if (controlName == null) return false;
        String name = controlName.trim();
        return DIGIT_SURFACE.matcher(name).matches()
                || name.toLowerCase(Locale.ROOT).endsWith(".pn")
                || name.toLowerCase(Locale.ROOT).endsWith(".png");
    }

    private static String findIgnoreCase(Collection<String> keys, String requested) {
        for (String key : keys)
            if (key.equalsIgnoreCase(requested)) return key;
        return null;
    }
}
