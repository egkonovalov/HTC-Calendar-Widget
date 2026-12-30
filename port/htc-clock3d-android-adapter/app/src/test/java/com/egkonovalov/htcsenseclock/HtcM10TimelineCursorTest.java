package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class HtcM10TimelineCursorTest {
    private HtcM10SceneAssetLoader.Control timeline() {
        List<HtcM10SceneAssetLoader.Marker> markers = Arrays.asList(
                new HtcM10SceneAssetLoader.Marker(30, 11, "Idle", false),
                new HtcM10SceneAssetLoader.Marker(0, 31, "Build", false),
                new HtcM10SceneAssetLoader.Marker(40, 21, "Exit", false),
                new HtcM10SceneAssetLoader.Marker(50, 11, "Flip", true));
        return new HtcM10SceneAssetLoader.Control("0x01", null, Collections.emptyList(),
                "forecast_01_fir", "FxTimelineControl", "guid", "uuid", false,
                new org.json.JSONObject(), new org.json.JSONObject(), markers,
                Collections.emptyMap());
    }

    @Test public void dispatchesOnlyMarkersCrossedInFrameOrder() {
        HtcM10TimelineCursor cursor = new HtcM10TimelineCursor(timeline());
        List<String> fired = new ArrayList<>();
        cursor.reset(0);
        cursor.advanceTo(35, (control, marker) -> fired.add(marker.name));
        assertEquals(Collections.singletonList("Idle"), fired);
        cursor.advanceTo(45, (control, marker) -> fired.add(marker.name));
        assertEquals(Arrays.asList("Idle", "Exit"), fired);
    }

    @Test public void skipsTruncatedMarkers() {
        HtcM10TimelineCursor cursor = new HtcM10TimelineCursor(timeline());
        List<String> fired = new ArrayList<>();
        cursor.reset(0);
        cursor.advanceTo(60, (control, marker) -> fired.add(marker.name));
        assertFalse(fired.contains("Flip"));
    }

    @Test public void backwardSeekDoesNotInventReverseEvents() {
        HtcM10TimelineCursor cursor = new HtcM10TimelineCursor(timeline());
        List<String> fired = new ArrayList<>();
        cursor.reset(35);
        cursor.advanceTo(10, (control, marker) -> fired.add(marker.name));
        assertTrue(fired.isEmpty());
        cursor.advanceTo(31, (control, marker) -> fired.add(marker.name));
        assertEquals(Collections.singletonList("Idle"), fired);
    }
}
