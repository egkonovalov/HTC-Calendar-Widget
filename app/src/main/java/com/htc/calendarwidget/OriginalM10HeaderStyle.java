package com.htc.calendarwidget;

import android.content.Context;
import android.graphics.Color;
import android.util.TypedValue;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Applies the recovered M10 month-header label typography to the RemoteViews
 * compatibility host. Values are read from the same normalized scene export
 * used by the month renderer; safe defaults keep the widget usable if the
 * optional scene model is unavailable.
 */
final class OriginalM10HeaderStyle {
    private static final String ASSET = "original-month-scene-model.json";
    private static final String CONTROL = "textlabel.common_header_left";
    private static final float DEFAULT_SIZE_SP = 18f;
    private static final int DEFAULT_COLOR = Color.WHITE;

    private OriginalM10HeaderStyle() {}

    static void apply(Context context, RemoteViews views, int viewId) {
        float sizeSp = DEFAULT_SIZE_SP;
        int color = DEFAULT_COLOR;
        try (InputStream input = context.getAssets().open(ASSET);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            JSONObject root = new JSONObject(
                    new String(output.toByteArray(), StandardCharsets.UTF_8));
            JSONArray controls = root.optJSONArray("header_controls");
            if (controls != null) {
                for (int i = 0; i < controls.length(); i++) {
                    JSONObject control = controls.optJSONObject(i);
                    if (control == null || !CONTROL.equals(control.optString("name"))) continue;
                    sizeSp = fontSize(control.optString("font", ""), DEFAULT_SIZE_SP);
                    color = readColor(control.optJSONArray("font_color"), DEFAULT_COLOR);
                    break;
                }
            }
        } catch (Exception ignored) {
            // Compatibility fallback: the original M10 model is optional at runtime.
        }
        views.setTextViewTextSize(viewId, TypedValue.COMPLEX_UNIT_SP, sizeSp);
        views.setTextColor(viewId, color);
    }

    private static float fontSize(String fontId, float fallback) {
        if (fontId == null) return fallback;
        StringBuilder digits = new StringBuilder();
        boolean started = false;
        for (int i = 0; i < fontId.length(); i++) {
            char c = fontId.charAt(i);
            if (Character.isDigit(c)) {
                digits.append(c);
                started = true;
            } else if (started) {
                break;
            }
        }
        if (digits.length() == 0) return fallback;
        try {
            int value = Integer.parseInt(digits.toString());
            return value >= 8 && value <= 48 ? value : fallback;
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static int readColor(JSONArray rgba, int fallback) {
        if (rgba == null || rgba.length() < 3) return fallback;
        try {
            int red = channel(rgba.getDouble(0));
            int green = channel(rgba.getDouble(1));
            int blue = channel(rgba.getDouble(2));
            int alpha = rgba.length() > 3 ? channel(rgba.getDouble(3)) : 255;
            return Color.argb(alpha, red, green, blue);
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private static int channel(double value) {
        if (!Double.isFinite(value)) throw new IllegalArgumentException("Non-finite M10 color");
        double scaled = value >= 0d && value <= 1d ? value * 255d : value;
        return (int) Math.max(0d, Math.min(255d, Math.round(scaled)));
    }
}
