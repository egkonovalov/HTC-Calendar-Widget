package com.egkonovalov.htcsenseclock;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Evaluates every decoded property on one original M10 control at an absolute
 * Fusion FX frame. Static values remain untouched; animated values are sampled
 * only from complete keys. Easing is explicit per property because M10's
 * frame_delta_to_next is timing metadata, not an easing identifier.
 */
public final class HtcM10ControlFrame {
    public final String controlName, controlOffset;
    public final float frame;
    private final Map<String, Object> values;

    private HtcM10ControlFrame(String controlName, String controlOffset, float frame, Map<String, Object> values) {
        this.controlName = controlName;
        this.controlOffset = controlOffset;
        this.frame = frame;
        this.values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }

    public static HtcM10ControlFrame evaluate(
            HtcM10SceneAssetLoader.Control control,
            float frame,
            Map<String, FusionFxTimeMapFunction> easingByProperty) {
        if (control == null) throw new IllegalArgumentException("control is required");
        if (!Float.isFinite(frame)) throw new IllegalArgumentException("frame must be finite");
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, HtcM10SceneAssetLoader.Property> entry : control.properties.entrySet()) {
            String name = entry.getKey();
            HtcM10SceneAssetLoader.Property property = entry.getValue();
            if (!property.isAnimated()) {
                result.put(name, property.value);
                continue;
            }
            FusionFxTimeMapFunction easing = easingByProperty == null
                    ? null : easingByProperty.get(name);
            if (easing == null) {
                throw new IllegalArgumentException("explicit easing required for animated property: " + name);
            }
            HtcM10DecodedTrack track = property.track;
            switch (track.kind()) {
                case SCALAR:
                    float scalar;
                    if("Opacity".equals(name)&&isDigitSurface(control)) {
                        int terminal=property.terminalMetadata==null?Integer.MAX_VALUE:
                                property.terminalMetadata.optInt("frame",Integer.MAX_VALUE);
                        if(frame>=terminal) {
                            float base=property.wrapperFloat();
                            scalar=staticVisible(control)?base:0f;
                        } else {
                            scalar=track.sampleScalarStep(frame);
                        }
                    } else {
                        scalar=track.sampleScalar(frame,easing);
                    }
                    result.put(name,new float[]{scalar});
                    break;
                case VECTOR3:
                    result.put(name, track.sampleVector3(frame, easing));
                    break;
                case QUATERNION:
                    result.put(name, track.sampleQuaternion(frame, easing));
                    break;
                default:
                    throw new IllegalStateException("unsupported M10 track kind: " + track.kind());
            }
        }
        return new HtcM10ControlFrame(control.name, control.offset, frame, result);
    }

    private static boolean isDigitSurface(HtcM10SceneAssetLoader.Control control) {
        if(control==null||control.name==null)return false;
        return control.name.trim().matches("[0-9]_(top|bottom)");
    }

    /** Static Visible is the base state restored when the short digit opacity track ends. */
    private static boolean staticVisible(HtcM10SceneAssetLoader.Control control) {
        HtcM10SceneAssetLoader.Property property=control.properties.get("Visible");
        if(property==null)return true;
        if(property.value instanceof Boolean)return (Boolean)property.value;
        if(property.value instanceof Number)return ((Number)property.value).doubleValue()!=0d;
        if("22".equals(property.rawHex)) {
            float value=property.wrapperFloat();
            if(Float.isFinite(value))return value!=0f;
            return property.wrapperWord!=0L;
        }
        return true;
    }

    public boolean has(String propertyName) { return values.containsKey(propertyName); }

    /** Returns an immutable static JSON value or a defensive copy of sampled floats. */
    public Object value(String propertyName) {
        Object value = values.get(propertyName);
        if (value instanceof float[]) return ((float[]) value).clone();
        return value;
    }

    public float[] floats(String propertyName) {
        Object value = values.get(propertyName);
        if (!(value instanceof float[]))
            throw new IllegalStateException("property is not a sampled numeric track: " + propertyName);
        return ((float[]) value).clone();
    }

    public Map<String, Object> values() {
        Map<String, Object> copy = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            Object value = entry.getValue();
            copy.put(entry.getKey(), value instanceof float[] ? ((float[]) value).clone() : value);
        }
        return Collections.unmodifiableMap(copy);
    }
}
