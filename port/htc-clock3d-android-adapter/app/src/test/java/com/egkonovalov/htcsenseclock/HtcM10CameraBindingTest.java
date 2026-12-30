package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

public class HtcM10CameraBindingTest {
    @Test public void resolverUsesRecoveredNativePropertyIds() {
        assertEquals(HtcM10ClassId.CAMERA, HtcM10CameraBinding.CAMERA_PROPERTY_ID);
        assertEquals(HtcM10ClassId.TIMELINE, HtcM10CameraBinding.TIMELINE_PROPERTY_ID);
    }

    private static final class CameraRef implements HtcM10CameraBinding.Camera {
        final String name;
        CameraRef(String name) { this.name = name; }
    }

    private static class Node implements HtcM10CameraBinding.Node {
        Node parent;
        HtcM10CameraBinding.Camera camera;
        HtcM10CameraBinding.Camera fallback;
        HtcM10CameraBinding.Camera cameraProperty;
        boolean timelineProperty;

        @Override public Node parent() { return parent; }
        @Override public HtcM10CameraBinding.Camera cameraReference() { return camera; }
        @Override public HtcM10CameraBinding.Camera fallbackCamera() { return fallback; }
        @Override public HtcM10CameraBinding.Camera cameraProperty() { return cameraProperty; }
        @Override public boolean hasTimelineProperty() { return timelineProperty; }
    }

    @Test public void updateTreeSelectsFirstChildWithCameraProperty() {
        Node first = new Node();
        Node second = new Node();
        CameraRef camera = new CameraRef("camera-child");
        second.cameraProperty = camera;
        assertSame(camera, HtcM10CameraBinding.findChildCamera(
                Arrays.asList(first, second, new Node())));
    }

    @Test public void updateTreeReturnsNullWhenNoChildHasCameraProperty() {
        assertNull(HtcM10CameraBinding.findChildCamera(
                Arrays.asList(new Node(), new Node())));
        assertNull(HtcM10CameraBinding.findChildCamera(Collections.emptyList()));
    }

    @Test public void currentTimelineCameraWins() {
        Node timeline = new Node();
        CameraRef local = new CameraRef("local");
        CameraRef fallback = new CameraRef("fallback");
        timeline.camera = local;
        timeline.fallback = fallback;
        assertSame(local, HtcM10CameraBinding.resolveRenderCamera(timeline));
    }

    @Test public void ancestorCameraIsInheritedOnlyThroughTimelineNode() {
        Node timelineProperty = new Node();
        timelineProperty.timelineProperty = true;
        CameraRef inherited = new CameraRef("inherited");
        timelineProperty.camera = inherited;
        Node ordinaryParent = new Node();
        ordinaryParent.parent = timelineProperty;
        Node timeline = new Node();
        timeline.parent = ordinaryParent;
        assertSame(inherited, HtcM10CameraBinding.resolveRenderCamera(timeline));
    }

    @Test public void ancestorWithoutTimelinePropertyIsSkipped() {
        Node ancestor = new Node();
        ancestor.camera = new CameraRef("must-not-inherit");
        Node timeline = new Node();
        timeline.parent = ancestor;
        CameraRef fallback = new CameraRef("fallback");
        timeline.fallback = fallback;
        assertSame(fallback, HtcM10CameraBinding.resolveRenderCamera(timeline));
    }

    @Test public void localFallbackIsUsedAfterAncestorSearch() {
        Node timelineProperty = new Node();
        timelineProperty.timelineProperty = true;
        Node timeline = new Node();
        timeline.parent = timelineProperty;
        CameraRef fallback = new CameraRef("fallback");
        timeline.fallback = fallback;
        assertSame(fallback, HtcM10CameraBinding.resolveRenderCamera(timeline));
    }

    @Test public void missingCameraReturnsNull() {
        assertNull(HtcM10CameraBinding.resolveRenderCamera(new Node()));
    }

    @Test(expected = IllegalArgumentException.class)
    public void cyclicParentChainIsRejected() {
        Node a = new Node();
        Node b = new Node();
        a.parent = b;
        b.parent = a;
        HtcM10CameraBinding.resolveRenderCamera(new Node() {
            @Override public Node parent() { return a; }
        });
    }
}
