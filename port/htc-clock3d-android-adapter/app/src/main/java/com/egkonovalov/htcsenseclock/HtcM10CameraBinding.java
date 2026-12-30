package com.egkonovalov.htcsenseclock;

import java.util.List;

/**
 * Reproduces the camera-reference selection recovered from the original
 * Fusion mode10 Timeline implementation.
 *
 * This class deliberately resolves ownership only. It does not invent camera
 * projection parameters or perform 3D projection.
 */
public final class HtcM10CameraBinding {
    public static final int CAMERA_PROPERTY_ID = HtcM10ClassId.CAMERA;
    public static final int TIMELINE_PROPERTY_ID = HtcM10ClassId.TIMELINE;

    private HtcM10CameraBinding() {}

    /**
     * Minimal view of the native Node/Timeline properties needed by the
     * recovered algorithm. cameraProperty() represents the special "Camera"
     * reference queried on a child; hasTimelineProperty() represents the
     * ancestor's "Timeline" property test.
     */
    public interface Node {
        Node parent();
        Camera cameraReference();
        Camera fallbackCamera();
        Camera cameraProperty();
        boolean hasTimelineProperty();
    }

    /** Opaque camera handle; projection data is intentionally not assumed. */
    public interface Camera {}

    /**
     * Mirrors Timeline::BuildUpdateTree(): inspect children in source order
     * and retain the first non-null result of the "Camera" property lookup.
     */
    public static Camera findChildCamera(List<? extends Node> children) {
        if (children == null || children.isEmpty()) return null;
        for (Node child : children) {
            if (child == null) continue;
            Camera camera = child.cameraProperty();
            if (camera != null) return camera;
        }
        return null;
    }

    /**
     * Mirrors Timeline::GetRenderCamera():
     * 1. current Timeline +0x338;
     * 2. ancestors that expose "Timeline", using their +0x338;
     * 3. current Timeline +0x33c fallback.
     */
    public static Camera resolveRenderCamera(Node timeline) {
        if (timeline == null) return null;
        Camera local = timeline.cameraReference();
        if (local != null) return local;

        Node ancestor = timeline.parent();
        int guard = 0;
        while (ancestor != null) {
            if (guard++ > 4096) {
                throw new IllegalArgumentException("cyclic Fusion parent chain");
            }
            if (ancestor.hasTimelineProperty()) {
                Camera inherited = ancestor.cameraReference();
                if (inherited != null) return inherited;
            }
            ancestor = ancestor.parent();
        }
        return timeline.fallbackCamera();
    }
}
