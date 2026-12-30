package com.htc.calendarwidget;

import android.content.Context;
import android.graphics.Paint;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Runtime view of the normalized original HTC M10 scene model. */
public final class OriginalM10SceneModel {
    public static final String ASSET_NAME = "original-month-scene-model.json";
    private static final String TAG = "HtcM10SceneModel";

    private final float[] cellCentersX;
    private final float[] cellCentersY;
    private final int cellCount;
    private final int templateControlCount;
    private final int headerControlCount;
    private final int externalImageCount;
    private final int dynamicImageStubCount;
    private final int timelineControlCount;
    private final float dayTextOffsetX;
    private final float smallDayTextOffsetX;
    private final float lunarTextOffsetX;
    private final float dayTextBaselineOffset;
    private final float smallDayTextBaselineOffset;
    private final float lunarTextBaselineOffset;
    private final float eventIndicatorOffsetX;
    private final float eventIndicatorOffsetY;
    private final float eventIndicatorWidth;
    private final float eventIndicatorHeight;
    private final float todayPlateWidth;
    private final float todayPlateHeight;
    private final int dayTextSize;
    private final int smallDayTextSize;
    private final int lunarTextSize;
    private final List<SceneControl> monthTemplateControls;
    private final List<SceneControl> headerControls;
    private final Map<String, List<SceneControl>> sceneControls;

    private OriginalM10SceneModel(JSONObject root) throws Exception {
        JSONObject grid = root.getJSONObject("month_grid");
        if (grid.getInt("columns") != 7 || grid.getInt("rows") != 6) {
            throw new IllegalArgumentException("M10 month grid must be 7x6");
        }
        cellCount = grid.getInt("cell_count");
        if (cellCount != OriginalMonthGrid.CELL_COUNT) {
            throw new IllegalArgumentException("M10 month scene must contain 42 cells");
        }
        cellCentersX = readFloatArray(grid.getJSONArray("cell_centers_x"), 7);
        cellCentersY = readFloatArray(grid.getJSONArray("cell_centers_y"), 6);
        JSONArray cells = grid.getJSONArray("cells");
        if (cells.length() != cellCount) {
            throw new IllegalArgumentException("M10 cell identity table is incomplete");
        }
        for (int i = 0; i < cells.length(); i++) {
            String expected = String.format(java.util.Locale.ROOT, "Calendar_Item_%02d", i + 1);
            if (!expected.equals(cells.getJSONObject(i).getString("name"))) {
                throw new IllegalArgumentException("Unexpected M10 cell identity at index " + i);
            }
        }
        JSONArray template = grid.getJSONArray("template_controls");
        JSONArray header = root.getJSONArray("header_controls");
        templateControlCount = template.length();
        headerControlCount = header.length();
        monthTemplateControls = parseControls(template);
        headerControls = parseControls(header);
        sceneControls = parseSceneControls(root.optJSONObject("scene_controls"));
        externalImageCount = root.getJSONArray("image_references").length();
        dynamicImageStubCount = root.getJSONArray("dynamic_image_stubs").length();
        timelineControlCount = countTimelineControls(root.getJSONArray("scene_inventory"));
        if (templateControlCount == 0 || headerControlCount == 0) {
            throw new IllegalArgumentException("M10 scene model has no control hierarchy");
        }

        // The text controls are positioned independently from their Calendar_Item
        // parent. Preserve those original offsets instead of assuming every label
        // is centred on the parent. Small corrections account only for Android
        // Paint's baseline convention; the source positions remain M10-derived.
        float firstCellY = (float) cells.getJSONObject(0).getJSONArray("position").getDouble(1);
        dayTextOffsetX = readLabelOffsetX(template, "textlabel.calendar_day_b", cellCentersX[0], 0f);
        smallDayTextOffsetX = readLabelOffsetX(template, "textlabel.calendar_day_s", cellCentersX[0], 0f);
        lunarTextOffsetX = readLabelOffsetX(template, "textlabel.calendar_day_lunar", cellCentersX[0], 0f);
        dayTextBaselineOffset = readLabelBaselineOffset(
                template, "textlabel.calendar_day_b", firstCellY, 1.5f, 8f);
        smallDayTextBaselineOffset = readLabelBaselineOffset(
                template, "textlabel.calendar_day_s", firstCellY, 1.5f, -5.5f);
        lunarTextBaselineOffset = readLabelBaselineOffset(
                template, "textlabel.calendar_day_lunar", firstCellY, 5.5f, 38.5f);
        float[] indicatorPosition = readControlPosition(
                template, "dynamicimage.calendar_indicator", 58.94726f, 13.05616f);
        eventIndicatorOffsetX = indicatorPosition[0] - cellCentersX[0];
        eventIndicatorOffsetY = indicatorPosition[1] - cellCentersY[0];
        float[] indicatorSize = readControlSize(
                template, "dynamicimage.calendar_indicator", 20f, 20f);
        eventIndicatorWidth = indicatorSize[0];
        eventIndicatorHeight = indicatorSize[1];
        float[] todaySize = readControlSize(
                template, "dynamicimage.calendar_today", 69f, 102f);
        todayPlateWidth = todaySize[0];
        todayPlateHeight = todaySize[1];
        dayTextSize = readLabelFontSize(template, "textlabel.calendar_day_b", 24);
        smallDayTextSize = readLabelFontSize(template, "textlabel.calendar_day_s", 22);
        lunarTextSize = readLabelFontSize(template, "textlabel.calendar_day_lunar", 16);
    }

    public static OriginalM10SceneModel load(Context context) {
        try (InputStream input = context.getAssets().open(ASSET_NAME);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
            JSONObject root = new JSONObject(new String(output.toByteArray(), StandardCharsets.UTF_8));
            OriginalM10SceneModel model = new OriginalM10SceneModel(root);
            Log.i(TAG, "Loaded original M10 model: " + model.cellCount + " cells, "
                    + model.templateControlCount + " template controls, "
                    + model.headerControlCount + " header controls, "
                    + model.externalImageCount + " external image refs, "
                    + model.timelineControlCount + " timeline controls");
            return model;
        } catch (Exception error) {
            Log.w(TAG, "Original M10 model unavailable; using compatibility geometry", error);
            return null;
        }
    }

    public float centerX(int column) {
        if (column < 0 || column >= cellCentersX.length) throw new IndexOutOfBoundsException();
        return cellCentersX[column];
    }

    public float centerY(int row) {
        if (row < 0 || row >= cellCentersY.length) throw new IndexOutOfBoundsException();
        return cellCentersY[row];
    }

    public float dayTextOffsetX() { return dayTextOffsetX; }
    public float smallDayTextOffsetX() { return smallDayTextOffsetX; }
    public float lunarTextOffsetX() { return lunarTextOffsetX; }
    public float dayTextBaselineOffset() { return dayTextBaselineOffset; }
    public float smallDayTextBaselineOffset() { return smallDayTextBaselineOffset; }
    public float lunarTextBaselineOffset() { return lunarTextBaselineOffset; }
    public float eventIndicatorOffsetX() { return eventIndicatorOffsetX; }
    public float eventIndicatorOffsetY() { return eventIndicatorOffsetY; }
    public float eventIndicatorWidth() { return eventIndicatorWidth; }
    public float eventIndicatorHeight() { return eventIndicatorHeight; }
    public float todayPlateWidth() { return todayPlateWidth; }
    public float todayPlateHeight() { return todayPlateHeight; }
    public int dayTextSize() { return dayTextSize; }
    public int smallDayTextSize() { return smallDayTextSize; }
    public int lunarTextSize() { return lunarTextSize; }

    /** Returns the original M10 RGBA text colour, converted to Android ARGB. */
    public int textColor(String controlName, int fallback) {
        for (SceneControl control : monthTemplateControls) {
            if (!controlName.equals(control.name) || control.fontColor == null) continue;
            float[] rgba = control.fontColor;
            int red = channel(rgba[0]);
            int green = channel(rgba[1]);
            int blue = channel(rgba[2]);
            int alpha = Math.max(0, Math.min(255,
                    Math.round(channel(rgba[3]) * control.opacity)));
            return (alpha << 24) | (red << 16) | (green << 8) | blue;
        }
        return fallback;
    }

    public int headerTextColor(String controlName, int fallback) {
        for (SceneControl control : headerControls) {
            if (!controlName.equals(control.name) || control.fontColor == null) continue;
            float[] rgba = control.fontColor;
            int alpha = Math.max(0, Math.min(255, Math.round(channel(rgba[3]) * control.opacity)));
            return (alpha << 24) | (channel(rgba[0]) << 16)
                    | (channel(rgba[1]) << 8) | channel(rgba[2]);
        }
        return fallback;
    }

    /** Applies the source M10 shadow parameters for a named text control. */
    public void applyTextShadow(Paint target, String controlName, int fallbackColor) {
        for (SceneControl control : monthTemplateControls) {
            if (!controlName.equals(control.name)) continue;
            if (!control.fontShadow) { target.clearShadowLayer(); return; }
            int color = fallbackColor;
            if (control.shadowColor != null) {
                float[] rgba = control.shadowColor;
                color = (channel(rgba[3]) << 24) | (channel(rgba[0]) << 16)
                        | (channel(rgba[1]) << 8) | channel(rgba[2]);
            }
            float shadowOpacity = control.fontShadowOpacity > 1f
                    ? control.fontShadowOpacity / 255f : control.fontShadowOpacity;
            int alpha = Math.max(0, Math.min(255, Math.round(
                    ((color >>> 24) & 255) * shadowOpacity)));
            color = (color & 0x00FFFFFF) | (alpha << 24);
            float dx = control.shadowDistance == null ? 0f : control.shadowDistance[0];
            float dy = control.shadowDistance == null ? 0f : control.shadowDistance[1];
            target.setShadowLayer(1f, dx, dy, color);
            return;
        }
    }
    private static int channel(float value) {
        float normalized = value > 1f ? value / 255f : value;
        return Math.max(0, Math.min(255, Math.round(normalized * 255f)));
    }
    public List<SceneControl> getSceneControls(String sceneName) {
        List<SceneControl> controls = sceneControls.get(sceneName);
        return controls == null ? Collections.emptyList() : controls;
    }
    public SceneControl findSceneControl(String sceneName, String controlName) {
        for (SceneControl control : getSceneControls(sceneName)) {
            if (controlName.equals(control.name)) return control;
        }
        return null;
    }
    private static Map<String, List<SceneControl>> parseSceneControls(JSONObject scenes) throws Exception {
        if (scenes == null) return Collections.emptyMap();
        Map<String, List<SceneControl>> parsed = new HashMap<>();
        Iterator<String> names = scenes.keys();
        while (names.hasNext()) {
            String name = names.next();
            JSONArray controls = scenes.optJSONArray(name);
            if (controls != null) parsed.put(name, parseControls(controls));
        }
        return Collections.unmodifiableMap(parsed);
    }
    public int getCellCount() { return cellCount; }
    public List<SceneControl> getMonthTemplateControls() { return monthTemplateControls; }
    public List<SceneControl> getHeaderControls() { return headerControls; }
    public SceneControl findHeaderControl(String name) {
        for (SceneControl control : headerControls) {
            if (name.equals(control.name)) return control;
        }
        return null;
    }
    public int getTemplateControlCount() { return templateControlCount; }
    public int getHeaderControlCount() { return headerControlCount; }
    public int getExternalImageCount() { return externalImageCount; }
    public int getDynamicImageStubCount() { return dynamicImageStubCount; }
    public int getTimelineControlCount() { return timelineControlCount; }


    /**
     * Typed, immutable projection of one original M10 control. Keeping the
     * source control tree available at runtime prevents the renderer from
     * silently collapsing the scene to a handful of hard-coded labels.
     */
    public static final class SceneControl {
        public final String name;
        public final String nativeClass;
        public final String parent;
        public final float[] position;
        public final float[] size;
        public final String font;
        public final int fontSize;
        public final float[] fontColor;
        public final float[] rotation;
        public final float[] scale;
        public final float[] shadowColor;
        public final float[] shadowDistance;
        public final boolean fontShadow;
        public final float fontShadowOpacity;
        public final String horizontalAlignment;
        public final String verticalAlignment;
        public final String imageStub;
        public final String stringId;
        public final String text;
        public final boolean visible;
        public final float opacity;

        SceneControl(JSONObject json) throws Exception {
            name = json.optString("name", "");
            nativeClass = json.optString("class", "");
            parent = json.optString("parent", "");
            position = optionalVector(json.optJSONArray("position"), 3);
            JSONArray rawSize = json.optJSONArray("size");
            if (rawSize == null) rawSize = json.optJSONArray("dimensions");
            size = optionalVector(rawSize, 2);
            font = json.optString("font", "");
            fontSize = fontSizeFromFontId(font, 18);
            fontColor = optionalVector(json.optJSONArray("font_color"), 4);
            rotation = optionalVector(json.optJSONArray("rotation"), 3);
            scale = optionalVector(json.optJSONArray("scale"), 3);
            shadowColor = optionalVector(json.optJSONArray("shadow_color"), 4);
            shadowDistance = optionalVector(json.optJSONArray("shadow_distance"), 2);
            fontShadow = json.optBoolean("font_shadow", false);
            fontShadowOpacity = (float) json.optDouble("font_shadow_opacity", 1d);
            horizontalAlignment = json.optString("horizontal_alignment", "");
            verticalAlignment = json.optString("vertical_alignment", "");
            imageStub = json.optString("image_stub", "");
            stringId = json.optString("string_id", "");
            text = json.optString("string", "");
            visible = !json.has("visible") || json.isNull("visible")
                    || json.optBoolean("visible", true);
            opacity = (float) json.optDouble("opacity", 1d);
        }

        private static float[] optionalVector(JSONArray array, int length) throws Exception {
            if (array == null || array.length() < length) return null;
            float[] values = new float[length];
            for (int i = 0; i < length; i++) {
                double value = array.getDouble(i);
                if (!Double.isFinite(value)) return null;
                values[i] = (float) value;
            }
            return values;
        }
    }

    private static List<SceneControl> parseControls(JSONArray source) throws Exception {
        List<SceneControl> controls = new ArrayList<>(source.length());
        for (int i = 0; i < source.length(); i++) {
            controls.add(new SceneControl(source.getJSONObject(i)));
        }
        return Collections.unmodifiableList(controls);
    }

    private static float[] readControlPosition(JSONArray controls, String name,
                                                float fallbackX, float fallbackY) throws Exception {
        for (int i = 0; i < controls.length(); i++) {
            JSONObject control = controls.getJSONObject(i);
            if (!name.equals(control.optString("name"))) continue;
            JSONArray position = control.optJSONArray("position");
            if (position == null || position.length() < 2) break;
            double x = position.getDouble(0);
            double y = position.getDouble(1);
            if (Double.isFinite(x) && Double.isFinite(y)) {
                return new float[]{(float) x, (float) y};
            }
            break;
        }
        return new float[]{fallbackX, fallbackY};
    }

    private static float[] readControlSize(JSONArray controls, String name,
                                           float fallbackWidth, float fallbackHeight) throws Exception {
        for (int i = 0; i < controls.length(); i++) {
            JSONObject control = controls.getJSONObject(i);
            if (!name.equals(control.optString("name"))) continue;
            JSONArray size = control.optJSONArray("size");
            if (size == null) size = control.optJSONArray("dimensions");
            if (size == null || size.length() < 2) break;
            double width = size.getDouble(0);
            double height = size.getDouble(1);
            if (Double.isFinite(width) && Double.isFinite(height)
                    && width > 0d && height > 0d && width <= 128d && height <= 128d) {
                return new float[]{(float) width, (float) height};
            }
            break;
        }
        return new float[]{fallbackWidth, fallbackHeight};
    }

    private static int readLabelFontSize(JSONArray controls, String name, int fallback) throws Exception {
        for (int i = 0; i < controls.length(); i++) {
            JSONObject control = controls.getJSONObject(i);
            if (!name.equals(control.optString("name"))) continue;
            return fontSizeFromFontId(control.optString("font", ""), fallback);
        }
        return fallback;
    }

    static int fontSizeFromFontId(String fontId, int fallback) {
        if (fontId == null) return fallback;
        int start = -1;
        int end = -1;
        for (int i = 0; i < fontId.length(); i++) {
            if (Character.isDigit(fontId.charAt(i))) {
                if (start < 0) start = i;
                end = i + 1;
            } else if (start >= 0) {
                break;
            }
        }
        if (start < 0 || end <= start) return fallback;
        try {
            int size = Integer.parseInt(fontId.substring(start, end));
            return size >= 8 && size <= 96 ? size : fallback;
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }


    private static float readLabelOffsetX(JSONArray controls, String name,
                                          float parentX, float fallback) throws Exception {
        for (int i = 0; i < controls.length(); i++) {
            JSONObject control = controls.getJSONObject(i);
            if (!name.equals(control.optString("name"))) continue;
            JSONArray position = control.optJSONArray("position");
            if (position == null || position.length() < 2) break;
            double x = position.getDouble(0);
            if (Double.isFinite(x)) return (float) (x - parentX);
            break;
        }
        return fallback;
    }

    private static float readLabelBaselineOffset(JSONArray controls, String name,
                                                 float parentY, float baselineCorrection,
                                                 float fallback) throws Exception {
        for (int i = 0; i < controls.length(); i++) {
            JSONObject control = controls.getJSONObject(i);
            if (!name.equals(control.optString("name"))) continue;
            JSONArray position = control.optJSONArray("position");
            if (position == null || position.length() < 2) break;
            double y = position.getDouble(1);
            if (Double.isNaN(y) || Double.isInfinite(y)) break;
            return (float) (y - parentY + baselineCorrection);
        }
        return fallback;
    }

    private static float[] readFloatArray(JSONArray array, int expectedLength) throws Exception {
        if (array.length() != expectedLength) {
            throw new IllegalArgumentException("Unexpected M10 coordinate array length");
        }
        float[] result = new float[expectedLength];
        for (int i = 0; i < expectedLength; i++) {
            double value = array.getDouble(i);
            if (Double.isNaN(value) || Double.isInfinite(value)) {
                throw new IllegalArgumentException("Non-finite M10 coordinate");
            }
            result[i] = (float) value;
        }
        return result;
    }

    private static int countTimelineControls(JSONArray inventory) throws Exception {
        int count = 0;
        for (int i = 0; i < inventory.length(); i++) {
            count += inventory.getJSONObject(i).getInt("timeline_control_count");
        }
        return count;
    }
}
