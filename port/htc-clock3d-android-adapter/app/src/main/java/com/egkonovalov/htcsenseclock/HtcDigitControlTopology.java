package com.egkonovalov.htcsenseclock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lossless structural index for the original DigitControl layers.
 *
 * M10 legitimately repeats names (notably tile_all_ and timeline.first), so
 * every result is keyed by source offset and parent offset. This class does
 * not infer which visual half is front/back or invent a slot mapping.
 */
public final class HtcDigitControlTopology {
    private static final String[] LAYER_NAMES = {
            "bottom_0", "bottom_1", "bottom_2", "bottom_3",
            "top_0", "top_1", "top_2", "top_3"
    };
    private static final String[] TILE_TIMELINES = {
            "timeline.first", "timeline.second", "timeline.center", "timeline.am_pm"
    };

    public static final class Layer {
        public final String name;
        public final String offset;
        public final String parentOffset;
        public final Map<String, List<String>> timelineOffsets;

        private Layer(HtcM10SceneAssetLoader.Control control,
                      Map<String, List<String>> timelines) {
            name = control.name;
            offset = control.offset;
            parentOffset = control.parentOffset;
            Map<String, List<String>> copy = new LinkedHashMap<>();
            for (Map.Entry<String, List<String>> entry : timelines.entrySet())
                copy.put(entry.getKey(), Collections.unmodifiableList(
                        new ArrayList<>(entry.getValue())));
            timelineOffsets = Collections.unmodifiableMap(copy);
        }

        public boolean hasTimeline(String name) {
            List<String> offsets = timelineOffsets.get(name);
            return offsets != null && !offsets.isEmpty();
        }
    }

    private final List<Layer> layers;

    private HtcDigitControlTopology(List<Layer> layers) {
        this.layers = Collections.unmodifiableList(new ArrayList<>(layers));
    }

    public List<Layer> layers() { return layers; }

    /** Finds all exact layer-name matches and their direct child tile timelines. */
    public static HtcDigitControlTopology inspect(HtcM10SceneAssetLoader.Scene scene) {
        if (scene == null) throw new IllegalArgumentException("scene is required");
        List<Layer> result = new ArrayList<>();
        for (String layerName : LAYER_NAMES) {
            for (HtcM10SceneAssetLoader.Control layer : scene.controls) {
                if (!layerName.equals(layer.name)) continue;
                Map<String, List<String>> timelines = new LinkedHashMap<>();
                for (String tileName : TILE_TIMELINES) timelines.put(tileName, new ArrayList<>());
                for (HtcM10SceneAssetLoader.Control child : scene.controls) {
                    if (!layer.offset.equals(child.parentOffset) || !child.isTimeline()) continue;
                    List<String> matches = timelines.get(child.name);
                    if (matches != null) matches.add(child.offset);
                }
                result.add(new Layer(layer, timelines));
            }
        }
        return new HtcDigitControlTopology(result);
    }

    /** True only when all eight named layers are present exactly once. */
    public boolean hasCompleteLayerSet() {
        if (layers.size() != LAYER_NAMES.length) return false;
        for (String name : LAYER_NAMES) {
            int count = 0;
            for (Layer layer : layers) if (name.equals(layer.name)) count++;
            if (count != 1) return false;
        }
        return true;
    }

    /** Returns false rather than silently choosing between duplicate child timelines. */
    public boolean hasUnambiguousTileTimelines() {
        for (Layer layer : layers) {
            for (String name : TILE_TIMELINES) {
                List<String> offsets = layer.timelineOffsets.get(name);
                if (offsets != null && offsets.size() > 1) return false;
            }
        }
        return true;
    }
}
