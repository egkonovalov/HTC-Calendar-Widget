package com.egkonovalov.htcsenseclock;

import java.util.Map;

/**
 * Connects native mask hit testing to the recovered parent transform chain.
 * Input coordinates are scene-space coordinates before camera projection;
 * screen coordinates must first be unprojected by the active camera.
 */
public final class HtcM10SceneHitTester {
    private HtcM10SceneHitTester() {}

    /**
     * Tests a top-left-origin device pixel by unprojecting its camera ray,
     * intersecting the mask parent's transformed local-Z plane, and applying
     * the native Type-2 triangle mesh test in parent-local XY coordinates.
     */
    public static boolean containsScreenPoint(HtcM10SceneAssetLoader.Scene scene,
            HtcM10SceneAssetLoader.Control mask, Map<String,HtcM10ControlFrame> frames,
            float frame, HtcM10CameraMatrices camera, float pixelX, float pixelY) {
        if (scene == null || mask == null || camera == null || !mask.isMask()) return false;
        HtcM10HierarchyTransform.World world = parentWorld(scene, mask, frames);
        if (world == null) return false;
        HtcM10HierarchyTransform.Point planeOrigin = world.map(0f, 0f, 0f);
        HtcM10HierarchyTransform.Point basisX = world.map(1f, 0f, 0f);
        HtcM10HierarchyTransform.Point basisY = world.map(0f, 1f, 0f);
        float ux = basisX.x - planeOrigin.x, uy = basisX.y - planeOrigin.y,
                uz = basisX.z - planeOrigin.z;
        float vx = basisY.x - planeOrigin.x, vy = basisY.y - planeOrigin.y,
                vz = basisY.z - planeOrigin.z;
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        float[] ray = camera.rayDirectionForPixel(pixelX, pixelY);
        float[] eye = camera.cameraPosition();
        float denominator = nx * ray[0] + ny * ray[1] + nz * ray[2];
        if (!Float.isFinite(denominator) || Math.abs(denominator) < 1.0e-8f) return false;
        float distance = (nx * (planeOrigin.x - eye[0])
                + ny * (planeOrigin.y - eye[1])
                + nz * (planeOrigin.z - eye[2])) / denominator;
        if (!Float.isFinite(distance) || distance <= 0f) return false;
        float sceneX = eye[0] + distance * ray[0];
        float sceneY = eye[1] + distance * ray[1];
        float sceneZ = eye[2] + distance * ray[2];
        try {
            HtcM10HierarchyTransform.Point local = world.unmap(sceneX, sceneY, sceneZ);
            return HtcM10MaskHitTester.containsLocalPoint(mask, frame, local.x, local.y);
        } catch (IllegalStateException singularTransform) {
            return false;
        }
    }

    private static HtcM10HierarchyTransform.World parentWorld(
            HtcM10SceneAssetLoader.Scene scene, HtcM10SceneAssetLoader.Control mask,
            Map<String,HtcM10ControlFrame> frames) {
        HtcM10SceneAssetLoader.Control parent = mask.parentOffset == null
                ? mask : scene.controlAtOffset(mask.parentOffset);
        if (parent == null) return null;
        return HtcM10HierarchyTransform.resolve(scene, parent, frames);
    }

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
                mask, frame, local.x, local.y);
    }
}
