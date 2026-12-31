package com.egkonovalov.htcsenseclock;

import org.json.JSONObject;
import org.junit.Test;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import static org.junit.Assert.*;

public class HtcDigitFlipControllerTest {
    private static final class FakeScheduler implements HtcM10TimelineExecutor.Scheduler {
        long now;
        final List<Runnable> queue = new ArrayList<>();
        public long nowMillis() { return now; }
        public void postDelayed(Runnable task, long delayMillis) { queue.add(task); }
        public void remove(Runnable task) { queue.remove(task); }
        void runUntilIdle() {
            int guard = 0;
            while (!queue.isEmpty() && guard++ < 1000) {
                Runnable task = queue.remove(0);
                now += 1;
                task.run();
            }
            assertTrue("scheduler did not become idle", queue.isEmpty());
        }
    }

    private HtcM10SceneAssetLoader.Control control(String offset, String parent,
            String name, String type) {
        return new HtcM10SceneAssetLoader.Control(offset, parent,
                java.util.Collections.emptyList(), name, type, null, null, false,
                new JSONObject(), new JSONObject(), java.util.Collections.emptyList(),
                java.util.Collections.emptyMap());
    }

    private HtcM10SceneAssetLoader.Scene scene() {
        List<HtcM10SceneAssetLoader.Control> controls = new ArrayList<>();
        LinkedHashMap<String,HtcM10SceneAssetLoader.Control> byName = new LinkedHashMap<>();
        HtcM10SceneAssetLoader.Control root =
                control("0x10", null, "timeline.flip_minu", "FxTimelineControl");
        controls.add(root);
        byName.put(root.name, root);
        HtcM10SceneAssetLoader.Control tile=control("0x15",root.offset,
                ClockWeatherControlNames.MINUTE_FLIP_ANIMATION,"FxTimelineControl");
        controls.add(tile);byName.put(tile.name,tile);
        String[] layers={"bottom_0","bottom_1","top_0","top_1"};
        int offset=0x20;
        for(String layer:layers) {
            HtcM10SceneAssetLoader.Control layerRoot=control(
                    "0x"+Integer.toHexString(offset),null,
                    "timeline."+layer+"_minu","FxTimelineControl");
            controls.add(layerRoot);byName.putIfAbsent(layerRoot.name,layerRoot);
            int childOffset=offset+1;
            for(String timeline:new String[]{"timeline.first","timeline.second","timeline.center"}) {
                HtcM10SceneAssetLoader.Control child=control(
                        "0x"+Integer.toHexString(childOffset++),layerRoot.offset,
                        timeline,"FxTimelineControl");
                controls.add(child);
            }
            if(layer.startsWith("bottom_")) {
                controls.add(control("0x"+Integer.toHexString(childOffset),
                        layerRoot.offset,"timeline.am_pm","FxTimelineControl"));
            }
            offset+=0x10;
        }
        return new HtcM10SceneAssetLoader.Scene("clock_weather_half.m10",
                controls, byName);
    }

    @Test public void oneStepFlipRunsThroughRootCompletionAndFinishes() {
        HtcM10SceneAssetLoader.Scene scene = scene();
        FakeScheduler scheduler = new FakeScheduler();
        HtcM10TimelineExecutor executor = new HtcM10TimelineExecutor(scene,
                scheduler, (root, frame, frames, completed, trigger) -> {},
                null, 1L);
        final int[] completed = {-1};
        HtcDigitFlipController controller = new HtcDigitFlipController(scene,
                executor, "timeline.flip_minu", 8, 60,
                number -> completed[0] = number);

        assertTrue(controller.setDestination(9, 1));
        assertTrue(controller.isRunning());
        scheduler.runUntilIdle();
        assertFalse(controller.isRunning());
        assertEquals(9, completed[0]);
        assertEquals(Float.valueOf(9f),
                executor.manualFrames().get("0x23"));
        assertEquals(Boolean.TRUE,executor.visibilityAtOffset("0x21"));
        assertEquals(Boolean.TRUE,executor.visibilityAtOffset("0x22"));
        assertEquals(Boolean.FALSE,executor.visibilityAtOffset("0x23"));
    }

    @Test public void twoStepFlipWaitsForTwoRootCompletionEvents() {
        HtcM10SceneAssetLoader.Scene scene = scene();
        FakeScheduler scheduler = new FakeScheduler();
        HtcM10TimelineExecutor executor = new HtcM10TimelineExecutor(scene,
                scheduler, (root, frame, frames, completed, trigger) -> {},
                null, 1L);
        final int[] completed = {-1};
        HtcDigitFlipController controller = new HtcDigitFlipController(scene,
                executor, "timeline.flip_minu", 8, 60,
                number -> completed[0] = number);

        assertTrue(controller.setDestination(10, 2));
        scheduler.runUntilIdle();
        assertEquals(10, completed[0]);
        assertEquals(Float.valueOf(1f),
                executor.manualFrames().get("0x21"));
        assertEquals(Float.valueOf(0f),
                executor.manualFrames().get("0x22"));
    }
}
