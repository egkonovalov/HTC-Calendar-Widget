package com.egkonovalov.htcsenseclock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;

/**
 * Resolves each of the four logical DigitControl slots to its paired top_i /
 * bottom_i M10 layers and their direct tile timelines. All identities remain
 * source offsets; repeated M10 names are never resolved by name alone.
 */
public final class HtcDigitControlBinding {
    public static final class TileTimelines {
        public final String first, second, center, amPm;
        private TileTimelines(HtcDigitControlTopology.Layer layer, boolean bottom) {
            first = unique(layer, "timeline.first", true);
            second = unique(layer, "timeline.second", true);
            center = unique(layer, "timeline.center", true);
            amPm = bottom ? unique(layer, "timeline.am_pm", false) : null;
        }
    }

    public static final class BoundSlot {
        public final int index;
        public final HtcDigitLayoutState digits;
        public final String topLayerOffset, bottomLayerOffset;
        public final TileTimelines top, bottom;

        private BoundSlot(int index, HtcDigitSlotState.Slot slot,
                          HtcDigitControlTopology.Layer topLayer,
                          HtcDigitControlTopology.Layer bottomLayer) {
            this.index = index;
            digits = slot.digits;
            topLayerOffset = topLayer.offset;
            bottomLayerOffset = bottomLayer.offset;
            top = new TileTimelines(topLayer, false);
            bottom = new TileTimelines(bottomLayer, true);
        }

        /** Applies the recovered glyph frames to both top/bottom M10 tile sets. */
        public void applyTo(HtcM10TimelineExecutor executor) {
            if (executor == null) throw new IllegalArgumentException("executor is required");
            applyLayer(executor, top, digits);
            applyLayer(executor, bottom, digits);
        }

        private static void applyLayer(HtcM10TimelineExecutor executor,
                                       TileTimelines timelines,
                                       HtcDigitLayoutState digits) {
            executor.setFrameAtOffset(timelines.first, digits.tensFrame);
            executor.setFrameAtOffset(timelines.second, digits.onesFrame);
            executor.setFrameAtOffset(timelines.center, digits.centerFrame);
            executor.setVisibleAtOffset(timelines.first, digits.showDoubleDigits);
            executor.setVisibleAtOffset(timelines.second, digits.showDoubleDigits);
            executor.setVisibleAtOffset(timelines.center, digits.showCenterDigit);
        }
    }

    private final List<BoundSlot> slots;
    private HtcDigitControlBinding(List<BoundSlot> slots) {
        this.slots = Collections.unmodifiableList(new ArrayList<>(slots));
    }

    /** Applies all four slot assignments to the executor before root flip playback. */
    public void applyTo(HtcM10TimelineExecutor executor) {
        if (executor == null) throw new IllegalArgumentException("executor is required");
        for (BoundSlot slot : slots) slot.applyTo(executor);
    }

    /** Exact per-layer visibility for the currently selected old/new digit faces. */
    public Map<String, Boolean> visibilityOverrides() {
        Map<String, Boolean> result = new LinkedHashMap<>();
        for (BoundSlot slot : slots) {
            putVisibility(result, slot.top, slot.digits);
            putVisibility(result, slot.bottom, slot.digits);
        }
        return Collections.unmodifiableMap(result);
    }

    private static void putVisibility(Map<String, Boolean> result,
            TileTimelines timelines, HtcDigitLayoutState digits) {
        result.put(timelines.first, digits.showDoubleDigits);
        result.put(timelines.second, digits.showDoubleDigits);
        result.put(timelines.center, digits.showCenterDigit);
    }

    public List<BoundSlot> slots() { return slots; }
    public BoundSlot slot(int index) {
        if (index < 0 || index >= slots.size())
            throw new IndexOutOfBoundsException("slot " + index);
        return slots.get(index);
    }

    public static HtcDigitControlBinding bind(HtcM10SceneAssetLoader.Scene scene,
                                                HtcDigitSlotState state) {
        if (scene == null || state == null)
            throw new IllegalArgumentException("scene and digit state are required");
        HtcDigitControlTopology topology = HtcDigitControlTopology.inspect(scene);
        if (!topology.hasCompleteLayerSet())
            throw new IllegalStateException("expected exactly one top_i and bottom_i layer for i=0..3");
        if (!topology.hasUnambiguousTileTimelines())
            throw new IllegalStateException("duplicate direct tile timeline names in digit layer");
        List<BoundSlot> result = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            HtcDigitControlTopology.Layer top = find(topology, "top_" + i);
            HtcDigitControlTopology.Layer bottom = find(topology, "bottom_" + i);
            if (top == null || bottom == null)
                throw new IllegalStateException("missing paired digit layer " + i);
            result.add(new BoundSlot(i, state.slot(i), top, bottom));
        }
        return new HtcDigitControlBinding(result);
    }

    private static HtcDigitControlTopology.Layer find(HtcDigitControlTopology topology,
                                                       String name) {
        for (HtcDigitControlTopology.Layer layer : topology.layers())
            if (name.equals(layer.name)) return layer;
        return null;
    }

    private static String unique(HtcDigitControlTopology.Layer layer, String name,
                                 boolean required) {
        List<String> offsets = layer.timelineOffsets.get(name);
        if (offsets == null || offsets.isEmpty()) {
            if (required) throw new IllegalStateException(
                    "missing " + name + " under " + layer.name + "@" + layer.offset);
            return null;
        }
        if (offsets.size() != 1)
            throw new IllegalStateException("ambiguous " + name + " under " + layer.name);
        return offsets.get(0);
    }
}
