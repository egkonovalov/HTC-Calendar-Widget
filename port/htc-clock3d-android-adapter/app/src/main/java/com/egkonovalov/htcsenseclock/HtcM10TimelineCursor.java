package com.egkonovalov.htcsenseclock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Dispatches named M10 timeline markers crossed by an externally supplied
 * playback clock. It deliberately does not guess Fusion FX playback modes,
 * frame rate, easing, or automatic child-timeline invocation.
 */
public final class HtcM10TimelineCursor {
    public interface Listener {
        void onMarker(HtcM10SceneAssetLoader.Control timeline,
                      HtcM10SceneAssetLoader.Marker marker);
    }

    private final HtcM10SceneAssetLoader.Control timeline;
    private final List<HtcM10SceneAssetLoader.Marker> ordered;
    private float lastFrame;
    private boolean initialized;

    public HtcM10TimelineCursor(HtcM10SceneAssetLoader.Control timeline) {
        if (timeline == null || !timeline.isTimeline())
            throw new IllegalArgumentException("an FxTimelineControl is required");
        this.timeline = timeline;
        List<HtcM10SceneAssetLoader.Marker> copy = new ArrayList<>(timeline.markers);
        Collections.sort(copy, Comparator.comparingInt(m -> m.frame));
        this.ordered = Collections.unmodifiableList(copy);
    }

    /** First call establishes a position without firing earlier markers. */
    public void reset(float frame) {
        if (!Float.isFinite(frame)) throw new IllegalArgumentException("frame must be finite");
        lastFrame = frame;
        initialized = true;
    }

    /** Dispatches markers in (previousFrame, frame], in stable frame order. */
    public void advanceTo(float frame, Listener listener) {
        if (!Float.isFinite(frame)) throw new IllegalArgumentException("frame must be finite");
        if (listener == null) throw new IllegalArgumentException("listener is required");
        if (!initialized) {
            reset(frame);
            return;
        }
        if (frame < lastFrame) {
            // Reverse playback is intentionally not guessed; caller must reset after a seek.
            lastFrame = frame;
            return;
        }
        for (HtcM10SceneAssetLoader.Marker marker : ordered) {
            if (!marker.truncated && marker.frame > lastFrame && marker.frame <= frame)
                listener.onMarker(timeline, marker);
        }
        lastFrame = frame;
    }

    public float lastFrame() { return lastFrame; }
    public List<HtcM10SceneAssetLoader.Marker> markers() { return ordered; }
}
