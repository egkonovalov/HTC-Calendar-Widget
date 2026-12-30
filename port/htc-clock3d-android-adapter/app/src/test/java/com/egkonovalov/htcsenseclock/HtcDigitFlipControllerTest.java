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
        List<HtcM10SceneAssetLoader.Control> controls=new ArrayList<>();
        LinkedHashMap<String,HtcM10SceneAssetLoader.Control> byName=new LinkedHashMap<>();
        HtcM10SceneAssetLoader.Control root=control("0x10",null,"timeline.flip_minu","FxTimelineControl");
        controls.add(root); byName.put(root.name,root);
        String[] layers={"bottom_0","bottom_1","top_0","top_1"};
        for(int i=0;i<layers.length;i++) {
            long base=0x20+i*0x10;
            HtcM10SceneAssetLoader.Control layer=control("0x"+Long.toHexString(base),null,
                    "timeline."+layers[i]+"_minu","FxTimelineControl");
            controls.add(layer); byName.putIfAbsent(layer.name,layer);
            controls.add(control("0x"+Long.toHexString(base+1),null,"timeline.fir","FxTimelineControl"));
            controls.add(control("0x"+Long.toHexString(base+2),null,"timeline.seco","FxTimelineControl"));
        }
        return new HtcM10SceneAssetLoader.Scene("clock_weather_half.m10",controls,byName);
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
                executor.manualFrames().get("0x21"));
        assertEquals(Boolean.FALSE,
                executor.visibilityAtOffset("0x21"));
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
