package com.egkonovalov.htcsenseclock;

import org.json.JSONObject;
import org.junit.Test;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import static org.junit.Assert.*;

public class HtcDigitControlBindingTest {
    private HtcM10SceneAssetLoader.Control control(String offset, String parent,
            String name, String type) {
        return new HtcM10SceneAssetLoader.Control(offset, parent,
                java.util.Collections.emptyList(), name, type, null, null, false,
                new JSONObject(), new JSONObject(), java.util.Collections.emptyList(),
                java.util.Collections.emptyMap());
    }

    private HtcM10SceneAssetLoader.Scene scene(boolean omitBottomAmPm) {
        List<HtcM10SceneAssetLoader.Control> controls = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            for (String prefix : new String[]{"top_", "bottom_"}) {
                String layer = prefix + i;
                String offset = "L" + layer;
                controls.add(control(offset, null, layer, "FxSceneContainer"));
                for (String timeline : new String[]{"timeline.first",
                        "timeline.second", "timeline.center"}) {
                    controls.add(control(offset + "/" + timeline, offset,
                            timeline, "FxTimelineControl"));
                }
                if (prefix.equals("bottom_") && !omitBottomAmPm) {
                    controls.add(control(offset + "/timeline.am_pm", offset,
                            "timeline.am_pm", "FxTimelineControl"));
                }
            }
        }
        return new HtcM10SceneAssetLoader.Scene("test.m10", controls,
                new LinkedHashMap<String, HtcM10SceneAssetLoader.Control>());
    }

    private HtcDigitSlotState state() {
        return new HtcDigitFlipSequence.Step(8, 9, 1, 0.5f, 60).slotState();
    }

    @Test public void bindsEachLogicalSlotToMatchingTopAndBottomLayers() {
        HtcDigitControlBinding binding = HtcDigitControlBinding.bind(scene(false), state());
        assertEquals(4, binding.slots().size());
        for (int i = 0; i < 4; i++) {
            HtcDigitControlBinding.BoundSlot slot = binding.slot(i);
            assertEquals(i, slot.index);
            assertEquals("Ltop_" + i, slot.topLayerOffset);
            assertEquals("Lbottom_" + i, slot.bottomLayerOffset);
            assertEquals("Ltop_" + i + "/timeline.first", slot.top.first);
            assertEquals("Lbottom_" + i + "/timeline.center", slot.bottom.center);
            assertNotNull(slot.bottom.amPm);
            assertNull(slot.top.amPm);
        }
    }

    @Test public void allowsAbsentAmPmTimelineWithoutGuessingOne() {
        HtcDigitControlBinding binding = HtcDigitControlBinding.bind(scene(true), state());
        assertNull(binding.slot(0).bottom.amPm);
    }

    @Test public void appliesGlyphFramesAndCenterVisibilityToBothHalves() {
        HtcDigitControlBinding binding = HtcDigitControlBinding.bind(scene(false), state());
        HtcM10TimelineExecutor executor = new HtcM10TimelineExecutor(
                scene(false),
                new HtcM10TimelineExecutor.Scheduler() {
                    public long nowMillis() { return 0L; }
                    public void postDelayed(Runnable task, long delayMillis) {}
                    public void remove(Runnable task) {}
                },
                (root, frame, frames, completed, trigger) -> {},
                null, 16L);
        binding.applyTo(executor);
        assertEquals(Float.valueOf(0f),
                executor.manualFrames().get("Ltop_0/timeline.first"));
        assertEquals(Float.valueOf(9f),
                executor.manualFrames().get("Lbottom_0/timeline.center"));
        assertEquals(Boolean.FALSE,
                executor.visibilityAtOffset("Ltop_0/timeline.first"));
        assertEquals(Boolean.TRUE,
                executor.visibilityAtOffset("Lbottom_0/timeline.center"));
        assertEquals(Boolean.FALSE,
                executor.visibilityAtOffset("Ltop_0/timeline.second"));
    }

    @Test public void exposesPerLayerVisibilityForCanvasComposition() {
        HtcDigitControlBinding binding = HtcDigitControlBinding.bind(scene(false), state());
        java.util.Map<String, Boolean> visibility = binding.visibilityOverrides();
        assertEquals(24, visibility.size());
        assertEquals(Boolean.FALSE, visibility.get("Ltop_0/timeline.first"));
        assertEquals(Boolean.FALSE, visibility.get("Lbottom_0/timeline.second"));
        assertEquals(Boolean.TRUE, visibility.get("Ltop_0/timeline.center"));
        assertEquals(Boolean.TRUE, visibility.get("Lbottom_0/timeline.center"));
    }

    @Test public void rejectsSceneWithoutCompleteEightLayerTopology() {
        HtcM10SceneAssetLoader.Scene incomplete = scene(false);
        List<HtcM10SceneAssetLoader.Control> controls =
                new ArrayList<>(incomplete.controls);
        controls.removeIf(c -> "top_3".equals(c.name));
        HtcM10SceneAssetLoader.Scene broken = new HtcM10SceneAssetLoader.Scene(
                "broken.m10", controls,
                new LinkedHashMap<String, HtcM10SceneAssetLoader.Control>());
        try {
            HtcDigitControlBinding.bind(broken, state());
            fail("expected incomplete topology rejection");
        } catch (IllegalStateException expected) {
            assertTrue(expected.getMessage().contains("top_i"));
        }
    }
}
