package com.egkonovalov.htcsenseclock;

import android.content.res.AssetManager;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads the normalized runtime representation exported from original M10 v14
 * files. Raw M10 parsing remains in the verified offline decoder; this Android
 * loader consumes its loss-aware JSON export from assets/htc_m10/.
 */
public final class HtcM10SceneAssetLoader {
    private static final String FORMAT = "htc-fusion-m10-runtime";
    private static final int VERSION = 1;
    private HtcM10SceneAssetLoader() {}

    public static Scene load(AssetManager assets, String sceneFile)
            throws IOException, JSONException {
        return loadFromDirectory(assets,"htc_m10",sceneFile);
    }

    /** Load a same-release HTC M10 v14 weather condition scene. */
    public static Scene loadWeatherConditionScene(AssetManager assets,String sceneFile)
            throws IOException,JSONException {
        return loadFromDirectory(assets,"htc_m10_weather",sceneFile);
    }

    /** Load the original HTC clock widget's animated s_XX M10 v2 scene. */
    public static Scene loadOriginalClockWeatherScene(AssetManager assets,String sceneFile)
            throws IOException,JSONException {
        return loadFromDirectory(assets,"htc_m10_weather_clock",sceneFile);
    }
    private static Scene loadFromDirectory(AssetManager assets,String directory,String sceneFile)
            throws IOException,JSONException {
        if (sceneFile == null || !sceneFile.matches("[A-Za-z0-9_.-]+\\.m10")
                || directory==null || !directory.matches("[A-Za-z0-9_-]+"))
            throw new IllegalArgumentException("invalid M10 scene asset path");
        String path = directory + "/" + sceneFile + ".json";
        try (InputStream input = assets.open(path)) {
            JSONObject root = new JSONObject(readUtf8(input));
            if (!FORMAT.equals(root.optString("format")) || root.optInt("format_version", -1) != VERSION)
                throw new JSONException("unsupported HTC M10 runtime asset format");
            if (!sceneFile.equals(root.optString("scene")))
                throw new JSONException("scene filename does not match asset payload");
            JSONArray sourceControls = root.getJSONArray("controls");
            if (root.optInt("control_count", -1) != sourceControls.length())
                throw new JSONException("control count mismatch");
            List<Control> controls = new ArrayList<>();
            Map<String, Control> byName = new LinkedHashMap<>();
            Map<String, Control> byOffset = new LinkedHashMap<>();
            for (int i = 0; i < sourceControls.length(); i++) {
                JSONObject item = sourceControls.getJSONObject(i);
                Control control = parseControl(item);
                controls.add(control);
                if (!control.name.isEmpty() && !byName.containsKey(control.name))
                    byName.put(control.name, control);
                if (!control.offset.isEmpty() && !byOffset.containsKey(control.offset))
                    byOffset.put(control.offset, control);
            }
            return new Scene(sceneFile, controls, byName, byOffset);
        }
    }

    private static Control parseControl(JSONObject item) throws JSONException {
        String name = item.optString("name", "");
        String nativeClass = item.optString("native_class", "unmapped");
        String guid = nullableString(item, "class_guid");
        String bagUuid = nullableString(item, "bag_uuid");
        boolean truncated = item.optBoolean("bag_truncated", false);
        JSONObject bag = item.optJSONObject("properties");
        JSONObject playback = item.optJSONObject("playback");
        JSONArray markerArray = item.optJSONArray("markers");
        List<Marker> markers = new ArrayList<>();
        if (markerArray != null) {
            for (int i = 0; i < markerArray.length(); i++) {
                JSONObject marker = markerArray.getJSONObject(i);
                markers.add(new Marker(marker.optInt("frame", -1), marker.optInt("type", -1),
                        marker.optString("name", ""), marker.optBoolean("truncated", false)));
            }
        }
        JSONObject sourceProperties = item.getJSONObject("scene");
        Map<String, Property> properties = new LinkedHashMap<>();
        java.util.Iterator<String> names = sourceProperties.keys();
        while (names.hasNext()) {
            String key = names.next();
            properties.put(key, parseProperty(sourceProperties.getJSONObject(key)));
        }
        Map<String, List<Property>> maskPropertyInstances = new LinkedHashMap<>();
        JSONObject sourceMaskInstances = item.optJSONObject("mask_property_instances");
        if (sourceMaskInstances != null) {
            java.util.Iterator<String> maskNames = sourceMaskInstances.keys();
            while (maskNames.hasNext()) {
                String maskName = maskNames.next();
                JSONArray instances = sourceMaskInstances.getJSONArray(maskName);
                List<Property> parsed = new ArrayList<>();
                for (int i = 0; i < instances.length(); i++)
                    parsed.add(parseProperty(instances.getJSONObject(i)));
                maskPropertyInstances.put(maskName, parsed);
            }
        }
        List<Property> maskPropertyHeaders = new ArrayList<>();
        JSONArray sourceMaskHeaders = item.optJSONArray("mask_property_headers");
        if (sourceMaskHeaders != null) {
            for (int i = 0; i < sourceMaskHeaders.length(); i++)
                maskPropertyHeaders.add(parseProperty(sourceMaskHeaders.getJSONObject(i)));
        }
        List<String> childOffsets = new ArrayList<>();
        JSONArray childArray = item.optJSONArray("child_offsets");
        if (childArray != null) {
            for (int i = 0; i < childArray.length(); i++) childOffsets.add(childArray.getString(i));
        }
        Object parentValue=item.opt("parent_offset");
        String parentOffset=parentValue==null||JSONObject.NULL.equals(parentValue)
                ?null:String.valueOf(parentValue);
        if(parentOffset!=null&&(parentOffset.isEmpty()||"null".equalsIgnoreCase(parentOffset)))
            parentOffset=null;
        return new Control(item.optString("offset", ""), parentOffset,
                childOffsets, name, nativeClass, guid, bagUuid, truncated,
                bag == null ? new JSONObject() : bag,
                playback == null ? new JSONObject() : playback, markers, properties,
                maskPropertyInstances, maskPropertyHeaders);
    }

    private static Property parseProperty(JSONObject item) throws JSONException {
        long wrapperWord = item.optLong("wrapper_word", 0L);
        String valueTag = item.optString("value_tag", null);
        if (item.has("kind")) {
            String kind = item.getString("kind");
            JSONArray keyArray = item.getJSONArray("keys");
            int[] frames = new int[keyArray.length()];
            float[][] values = new float[keyArray.length()][];
            float[] scalars = new float[keyArray.length()];
            for (int i = 0; i < keyArray.length(); i++) {
                JSONObject key = keyArray.getJSONObject(i);
                frames[i] = key.getInt("frame");
                JSONArray vector = key.getJSONArray("value");
                if ("scalar".equals(kind)) {
                    if (vector.length() != 1) throw new JSONException("scalar key must have one component");
                    scalars[i] = finite((float) vector.getDouble(0));
                    values[i] = new float[]{scalars[i]};
                } else {
                    int expected = "vector3".equals(kind) ? 3 : "quaternion".equals(kind) ? 4 : -1;
                    if (expected < 0 || vector.length() != expected)
                        throw new JSONException("unsupported track kind or key width: " + kind);
                    values[i] = new float[expected];
                    for (int j = 0; j < expected; j++) values[i][j] = finite((float) vector.getDouble(j));
                }
                if (i > 0 && frames[i] <= frames[i - 1])
                    throw new JSONException("track frames are not strictly increasing");
            }
            HtcM10DecodedTrack track;
            if ("scalar".equals(kind)) track = HtcM10DecodedTrack.scalar(frames, scalars);
            else if ("vector3".equals(kind)) track = HtcM10DecodedTrack.vector3(frames, values);
            else if ("quaternion".equals(kind)) track = HtcM10DecodedTrack.quaternion(frames, values);
            else throw new JSONException("unknown M10 track kind: " + kind);
            return Property.track(track, item.optJSONObject("terminal"),
                    item.optString("header_hex", null), wrapperWord, valueTag);
        }
        if (item.has("value")) return Property.value(item.get("value"), wrapperWord, valueTag);
        if (item.has("raw_hex")) return Property.raw(item.getString("raw_hex"),
                item.optJSONArray("decoded_vectors"), wrapperWord, valueTag);
        throw new JSONException("property has no recognized representation");
    }

    private static String nullableString(JSONObject object, String key) {
        return object.isNull(key) ? null : object.optString(key, null);
    }

    private static float finite(float value) throws JSONException {
        if (!Float.isFinite(value)) throw new JSONException("non-finite M10 value");
        return value;
    }

    private static String readUtf8(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int count;
        while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
        return output.toString(StandardCharsets.UTF_8.name());
    }

    public static final class Scene {
        public final String fileName;
        public final List<Control> controls;
        private final Map<String, Control> byName;
        private final Map<String, Control> byOffset;
        Scene(String fileName, List<Control> controls, Map<String, Control> byName) {
            this(fileName, controls, byName, indexOffsets(controls));
        }
        Scene(String fileName, List<Control> controls, Map<String, Control> byName,
              Map<String, Control> byOffset) {
            this.fileName = fileName;
            this.controls = Collections.unmodifiableList(new ArrayList<>(controls));
            this.byName = Collections.unmodifiableMap(new LinkedHashMap<>(byName));
            this.byOffset = Collections.unmodifiableMap(new LinkedHashMap<>(byOffset));
        }
        private static Map<String, Control> indexOffsets(List<Control> controls) {
            Map<String, Control> result = new LinkedHashMap<>();
            for (Control control : controls)
                if (!control.offset.isEmpty() && !result.containsKey(control.offset))
                    result.put(control.offset, control);
            return result;
        }
        public Control control(String name) { return byName.get(name); }
        /** Offset is the stable identity: M10 scenes legitimately reuse names such as tile_all_. */
        public Control controlAtOffset(String offset) { return byOffset.get(offset); }
        public Control timeline(String name) {
            Control control = byName.get(name);
            return control != null && control.isTimeline() ? control : null;
        }
        public List<Control> timelines() {
            List<Control> result = new ArrayList<>();
            for (Control control : controls) if (control.isTimeline()) result.add(control);
            return Collections.unmodifiableList(result);
        }
    }

    public static final class Marker {
        public final int frame, type;
        public final String name;
        public final boolean truncated;
        Marker(int frame, int type, String name, boolean truncated) {
            this.frame = frame; this.type = type; this.name = name; this.truncated = truncated;
        }
        /** Name-based hint only; numeric marker type is not treated as a universal enum. */
        public String actionHint() {
            switch (name) {
                case "Build": return "forecast_build";
                case "Build_L": return "forecast_build_alternate";
                case "Idle": return "forecast_idle";
                case "Idle_L": return "forecast_idle_alternate";
                case "Exit": case "Exit_L": return "forecast_exit";
                case "Flip": return "clock_digit_flip";
                case "tilt_P": return "clock_tilt_prepare";
                case "tilt": return "clock_tilt";
                case "single": return "digit_single";
                case "doub": return "digit_double";
                case "position_1": return "weather_label_layout_1";
                case "position_2": return "weather_label_layout_2";
                case "position_3": return "weather_label_layout_3";
                case "position": return truncated ? "weather_label_layout_3" : "unmapped";
                case "both_on": return "weather_layers_enable";
                case "bottom_off": return "weather_bottom_layer_disable";
                default: return "unmapped";
            }
        }
    }

    public static final class Control {
        public final String offset, parentOffset, name, nativeClass, classGuid, bagUuid;
        public final List<String> childOffsets;
        public final boolean bagTruncated;
        /** Original property-bag strings and playback words retained without semantic rewriting. */
        public final JSONObject bagProperties, playback;
        public final List<Marker> markers;
        public final Map<String, Property> properties;
        public final Map<String, List<Property>> maskPropertyInstances;
        public final List<Property> maskPropertyHeaders;
        Control(String offset, String parentOffset, List<String> childOffsets,
                String name, String nativeClass, String classGuid, String bagUuid,
                boolean bagTruncated, JSONObject bagProperties, JSONObject playback,
                List<Marker> markers, Map<String, Property> properties) {
            this(offset, parentOffset, childOffsets, name, nativeClass, classGuid, bagUuid,
                    bagTruncated, bagProperties, playback, markers, properties,
                    Collections.emptyMap(), Collections.emptyList());
        }
        Control(String offset, String parentOffset, List<String> childOffsets,
                String name, String nativeClass, String classGuid, String bagUuid,
                boolean bagTruncated, JSONObject bagProperties, JSONObject playback,
                List<Marker> markers, Map<String, Property> properties,
                Map<String, List<Property>> maskPropertyInstances,
                List<Property> maskPropertyHeaders) {
            this.offset = offset; this.parentOffset = parentOffset;
            this.childOffsets = Collections.unmodifiableList(new ArrayList<>(childOffsets));
            this.name = name; this.nativeClass = nativeClass; this.classGuid = classGuid;
            this.bagUuid = bagUuid; this.bagTruncated = bagTruncated;
            this.bagProperties = bagProperties; this.playback = playback;
            this.markers = Collections.unmodifiableList(new ArrayList<>(markers));
            this.properties = Collections.unmodifiableMap(new LinkedHashMap<>(properties));
            Map<String, List<Property>> instances = new LinkedHashMap<>();
            for (Map.Entry<String, List<Property>> entry : maskPropertyInstances.entrySet())
                instances.put(entry.getKey(), Collections.unmodifiableList(new ArrayList<>(entry.getValue())));
            this.maskPropertyInstances = Collections.unmodifiableMap(instances);
            this.maskPropertyHeaders = Collections.unmodifiableList(new ArrayList<>(maskPropertyHeaders));
        }
        public Property property(String name) { return properties.get(name); }
        /** Native Mask::Load converts serialized Type 0 (the default) to runtime Type 2. */
        public int maskRuntimeType() {
            Property type = properties.get("Type");
            if (type == null || !(type.value instanceof Number)) return 2;
            int serialized = ((Number) type.value).intValue();
            return serialized == 0 ? 2 : serialized;
        }
        /**
         * Masks are owned by TransformNode and are serialized as child records,
         * not registered in the ordinary mode10 class factory. Identify them
         * only from their complete native property signature.
         */
        public boolean isMask() {
            return properties.containsKey("MaskVertices")
                    && properties.containsKey("MaskNormals")
                    && properties.containsKey("MaskPlanes")
                    && properties.containsKey("Keyframes");
        }
        /** Original mask bytes remain available even after the vector lists are decoded. */
        public boolean hasRawMaskGeometry() {
            if (!isMask()) return false;
            Property vertices=properties.get("MaskVertices");
            Property normals=properties.get("MaskNormals");
            Property planes=properties.get("MaskPlanes");
            return vertices.rawHex!=null && normals.rawHex!=null && planes.rawHex!=null;
        }
        /** One decoded inner Vector3 list per native keyframe, in source order. */
        public List<float[][]> maskVertexFrames() {
            List<Property> frames = maskPropertyInstances.get("MaskVertices");
            List<float[][]> result = new ArrayList<>();
            if (frames != null) {
                for (Property frame : frames) {
                    float[][] vectors = frame.decodedVector3List();
                    if (vectors != null) result.add(vectors);
                }
            } else {
                Property legacy = properties.get("MaskVertices");
                if (legacy != null && legacy.decodedVectors != null)
                    result.add(legacy.decodedVector3List());
            }
            return Collections.unmodifiableList(result);
        }
        /** Native keyframe times (30, 31 in the original half-size clock scene). */
        public float[] maskKeyframes() {
            Property property = properties.get("Keyframes");
            if (property == null || !(property.value instanceof JSONArray)) return new float[0];
            JSONArray values = (JSONArray) property.value;
            float[] result = new float[values.length()];
            for (int i = 0; i < values.length(); i++) {
                try { result[i] = finite((float) values.getDouble(i)); }
                catch (JSONException exception) { return new float[0]; }
            }
            return result;
        }
        public boolean hasDecodedMaskVertices() {
            if (!isMask()) return false;
            List<float[][]> frames = maskVertexFrames();
            if (frames.isEmpty()) return false;
            for (float[][] frame : frames) if (frame.length == 0) return false;
            return true;
        }
        /** True only when per-keyframe vertices and the simple normal/plane lists are decoded. */
        public boolean hasDecodedMaskGeometry() {
            if (!hasDecodedMaskVertices()) return false;
            return properties.get("MaskNormals").decodedVectors != null
                    && properties.get("MaskPlanes").decodedVectors != null;
        }
        /** Scene containers inherit timeline behavior in Fusion FX. */
        public boolean isTimeline() {
            return "FxTimelineControl".equals(nativeClass)
                    || "FxSceneContainer".equals(nativeClass)
                    || "FxCellSceneContainer".equals(nativeClass);
        }
    }

    public static final class Property {
        public final Object value;
        public final HtcM10DecodedTrack track;
        public final JSONObject terminalMetadata;
        public final String headerHex, rawHex, valueTag;
        public final long wrapperWord;
        public final float[][] decodedVectors;
        private Property(Object value, HtcM10DecodedTrack track, JSONObject terminal,
                         String headerHex, String rawHex, float[][] decodedVectors,
                         long wrapperWord, String valueTag) {
            this.value = value; this.track = track; this.terminalMetadata = terminal;
            this.headerHex = headerHex; this.rawHex = rawHex;
            this.decodedVectors = decodedVectors;
            this.wrapperWord = wrapperWord; this.valueTag = valueTag;
        }
        static Property value(Object value) { return value(value, 0L, null); }
        static Property value(Object value, long wrapperWord, String valueTag) {
            return new Property(value, null, null, null, null, null, wrapperWord, valueTag);
        }
        static Property raw(String hex) {
            return new Property(null, null, null, null, hex, null, 0L, null);
        }
        static Property raw(String hex, JSONArray vectors) throws JSONException {
            return raw(hex, vectors, 0L, null);
        }
        static Property raw(String hex, JSONArray vectors, long wrapperWord, String valueTag)
                throws JSONException {
            if (vectors == null)
                return new Property(null, null, null, null, hex, null, wrapperWord, valueTag);
            float[][] decoded = new float[vectors.length()][3];
            for (int i = 0; i < vectors.length(); i++) {
                JSONArray vector = vectors.optJSONArray(i);
                if (vector == null || vector.length() != 3)
                    throw new JSONException("mask vector must contain exactly three components");
                for (int axis = 0; axis < 3; axis++)
                    decoded[i][axis] = finite((float) vector.getDouble(axis));
            }
            if (decoded.length == 0)
                throw new JSONException("mask vector list must not be empty");
            return new Property(null, null, null, null, hex, decoded, wrapperWord, valueTag);
        }
        static Property track(HtcM10DecodedTrack track, JSONObject terminal, String header) {
            return track(track, terminal, header, 0L, null);
        }
        static Property track(HtcM10DecodedTrack track, JSONObject terminal, String header,
                              long wrapperWord, String valueTag) {
            return new Property(null, track, terminal, header, null, null, wrapperWord, valueTag);
        }
        public float wrapperFloat() { return Float.intBitsToFloat((int) wrapperWord); }
        public int wrapperInt() { return (int) wrapperWord; }
        public float[][] decodedVector3List() {
            if (decodedVectors == null) return null;
            float[][] copy = new float[decodedVectors.length][3];
            for (int i = 0; i < decodedVectors.length; i++)
                System.arraycopy(decodedVectors[i], 0, copy[i], 0, 3);
            return copy;
        }
        public boolean isAnimated() { return track != null; }

        /** Returns a static numeric matrix (for example four M10 quad vertices), or null on mismatch. */
        public float[][] staticFloatMatrix(int rows, int columns) throws JSONException {
            if (track != null || !(value instanceof JSONArray)) return null;
            JSONArray matrix = (JSONArray) value;
            if (matrix.length() != rows) return null;
            float[][] result = new float[rows][columns];
            for (int row = 0; row < rows; row++) {
                JSONArray vector = matrix.optJSONArray(row);
                if (vector == null || vector.length() != columns) return null;
                for (int column = 0; column < columns; column++)
                    result[row][column] = finite((float) vector.getDouble(column));
            }
            return result;
        }

        public float sampleScalar(float frame, FusionFxTimeMapFunction easing) {
            if (track == null) throw new IllegalStateException("property is not animated");
            return track.sampleScalar(frame, easing);
        }
        public float[] sampleVector3(float frame, FusionFxTimeMapFunction easing) {
            if (track == null) throw new IllegalStateException("property is not animated");
            return track.sampleVector3(frame, easing);
        }
        public float[] sampleQuaternion(float frame, FusionFxTimeMapFunction easing) {
            if (track == null) throw new IllegalStateException("property is not animated");
            return track.sampleQuaternion(frame, easing);
        }
    }
}
