package com.egkonovalov.htcsenseclock;

import java.util.Map;

/**
 * Connects native mask hit testing to the recovered parent transform chain.
 * Input coordinates are scene-space coordinates before camera projection;
 * screen coordinates must first be unprojected by the active camera.
 */
public final class HtcM10SceneHitTester {
    private HtcM10SceneHitTester() {}

    public static boolean containsScenePoint(HtcM10SceneAssetLoader.Scene scene,
            HtcM10SceneAssetLoader.Control mask, Map<String,HtcM10ControlFrame> frames,
            float frame, float sceneX, float sceneY, float sceneZ) {
        if (scene == null || mask == null || !mask.isMask()) return false;
        HtcM10HierarchyTransform.Point local;
        if (mask.parentOffset == null) {
            local = new HtcM10HierarchyTransform.Point(sceneX, sceneY, sceneZ);
        } else {
            HtcM10SceneAssetLoader.Control parent = scene.controlAtOffset(mask.parentOffset);
            if (parent == null) return false;
            HtcM10HierarchyTransform.World world =
                    HtcM10HierarchyTransform.resolve(scene, parent, frames);
            try {
                local = world.unmap(sceneX, sceneY, sceneZ);
            } catch (IllegalStateException singularTransform) {
                return false;
            }
        }
        return HtcM10MaskHitTester.containsLocalPoint(
                mask, frame, local.x, local.y, local.z);
    }
}
