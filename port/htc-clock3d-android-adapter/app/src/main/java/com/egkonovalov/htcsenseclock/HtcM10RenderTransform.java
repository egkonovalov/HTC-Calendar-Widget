package com.egkonovalov.htcsenseclock;

import org.json.JSONArray;
import java.util.Map;

/**
 * Resolves the per-control position, XY scale, opacity, visibility and layer
 * inputs consumed by the Android compatibility renderer.
 *
 * Scene coordinates remain in original M10 units. Three-dimensional hierarchy
 * composition, Z scale, pivot compensation and quaternion rotation are handled
 * by HtcM10HierarchyTransform; camera projection is handled separately by
 * HtcM10CameraMatrices. This class deliberately does not duplicate those
 * responsibilities or infer an Euler rotation order from incomplete data.
 */
public final class HtcM10RenderTransform {
    public final float x, y, scaleX, scaleY, opacity;
    public final boolean visible;
    public final int layer;
    public final boolean hasPosition, hasScale, hasOpacity, hasVisibility, hasLayer;

    private HtcM10RenderTransform(float x, float y, float scaleX, float scaleY,
            float opacity, boolean visible, int layer, boolean hasPosition,
            boolean hasScale, boolean hasOpacity, boolean hasVisibility, boolean hasLayer) {
        this.x=x; this.y=y; this.scaleX=scaleX; this.scaleY=scaleY; this.opacity=opacity;
        this.visible=visible; this.layer=layer; this.hasPosition=hasPosition;
        this.hasScale=hasScale; this.hasOpacity=hasOpacity; this.hasVisibility=hasVisibility;
        this.hasLayer=hasLayer;
    }

    public static HtcM10RenderTransform resolve(
            HtcM10SceneAssetLoader.Control control, HtcM10ControlFrame frameState) {
        if (control == null) throw new IllegalArgumentException("control is required");
        if (frameState != null && !control.offset.equals(frameState.controlOffset))
            throw new IllegalArgumentException("frame state belongs to another M10 control offset");
        Map<String, HtcM10SceneAssetLoader.Property> props = control.properties;
        float[] position = vector(props.get("Position"), frameState, "Position", 2, 3);
        float[] scale = vector(props.get("Scale"), frameState, "Scale", 2, 3);
        Float opacity = scalar(props.get("Opacity"), frameState, "Opacity");
        Boolean visible = bool(props.get("Visible"));
        Integer layer = integer(props.get("Layer"));
        return new HtcM10RenderTransform(
                position == null ? 0f : position[0], position == null ? 0f : position[1],
                scale == null ? 1f : scale[0], scale == null ? 1f : scale[1],
                opacity == null ? 1f : clamp(opacity), visible == null || visible,
                layer == null ? 0 : layer, position != null, scale != null,
                opacity != null, visible != null, layer != null);
    }

    private static float[] vector(HtcM10SceneAssetLoader.Property property,
            HtcM10ControlFrame state, String name, int staticWidth, int animatedWidth) {
        if (property == null) return null;
        if (property.isAnimated()) {
            if (state == null) throw new IllegalArgumentException("frame state required for " + name);
            float[] value = state.floats(name);
            if (value.length != animatedWidth)
                throw new IllegalArgumentException("unexpected animated " + name + " width");
            return new float[]{finite(value[0]), finite(value[1])};
        }
        Object value = property.value;
        if (!(value instanceof JSONArray)) return null;
        JSONArray array = (JSONArray) value;
        if (array.length() < staticWidth || array.length() > animatedWidth)
            throw new IllegalArgumentException("unexpected static " + name + " width");
        return new float[]{finite((float) array.optDouble(0, Double.NaN)),
                finite((float) array.optDouble(1, Double.NaN))};
    }

    private static Float scalar(HtcM10SceneAssetLoader.Property property,
            HtcM10ControlFrame state, String name) {
        if (property == null) return null;
        Object value;
        if (property.isAnimated()) {
            if (state == null) throw new IllegalArgumentException("frame state required for " + name);
            float[] sampled = state.floats(name);
            if (sampled.length != 1) throw new IllegalArgumentException("unexpected scalar width");
            return finite(sampled[0]);
        }
        value = property.value;
        if (!(value instanceof Number)) return null;
        return finite(((Number) value).floatValue());
    }

    private static Boolean bool(HtcM10SceneAssetLoader.Property property) {
        if (property == null || property.isAnimated()) return null;
        Object value = property.value;
        if (value instanceof Boolean) return (Boolean) value;
        if (value instanceof Number) return ((Number) value).intValue() != 0;
        return null;
    }

    private static Integer integer(HtcM10SceneAssetLoader.Property property) {
        if (property == null || property.isAnimated() || !(property.value instanceof Number)) return null;
        return ((Number) property.value).intValue();
    }

    private static float clamp(float value) { return Math.max(0f, Math.min(1f, value)); }
    private static float finite(float value) {
        if (!Float.isFinite(value)) throw new IllegalArgumentException("non-finite M10 transform");
        return value;
    }
}
