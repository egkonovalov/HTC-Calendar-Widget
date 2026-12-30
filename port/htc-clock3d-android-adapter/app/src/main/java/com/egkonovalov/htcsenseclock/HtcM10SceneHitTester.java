package com.egkonovalov.htcsenseclock;

import java.util.Map;

/**
 * Connects native mask hit testing to the recovered parent transform chain.
 * Input coordinates are scene-space coordinates before camera projection;
 * screen coordinates must first be unprojected by the active camera.
 */
public final class HtcM10SceneHitTester {
    private HtcM10SceneHitTester() {}

    public static final class Bounds {
        public final float left,top,right,bottom;
        private Bounds(float left,float top,float right,float bottom) {
            this.left=left;this.top=top;this.right=right;this.bottom=bottom;
        }
        public float width(){return right-left;}
        public float height(){return bottom-top;}
    }

    /** Projects the union of decoded Type-2 mask vertices across keyframes into a conservative screen rectangle. */
    public static Bounds screenBoundsForMask(HtcM10SceneAssetLoader.Scene scene,
            HtcM10SceneAssetLoader.Control mask,Map<String,HtcM10ControlFrame> frames,
            HtcM10CameraMatrices camera,float pixelsPerM10Unit,
            float originX,float originY) {
        if(scene==null||mask==null||camera==null||!mask.isMask()
                ||mask.maskRuntimeType()!=2||!Float.isFinite(pixelsPerM10Unit)
                ||pixelsPerM10Unit<=0f) return null;
        HtcM10HierarchyTransform.World world=parentWorld(scene,mask,frames);
        if(world==null||!world.visible||world.opacity<=0f) return null;
        java.util.List<float[][]> vertexFrames=mask.maskVertexFrames();
        if(vertexFrames.isEmpty()) return null;
        float minX=Float.POSITIVE_INFINITY,minY=Float.POSITIVE_INFINITY;
        float maxX=Float.NEGATIVE_INFINITY,maxY=Float.NEGATIVE_INFINITY;
        // The native 16-byte keyframe entries are list descriptors; the serialized
        // vertex pool is 12-byte XYZ data whose split across keyframes is not yet known.
        // Unioning every decoded set is conservative and does not guess that partition.
        for(float[][] vertexSet:vertexFrames) for(float[] vertex:vertexSet) {
            HtcM10HierarchyTransform.Point point=world.map(vertex[0],vertex[1],vertex[2]);
            HtcM10CameraMatrices.ProjectedPoint projected=camera.project(
                    point.x*pixelsPerM10Unit+originX,
                    point.y*pixelsPerM10Unit+originY,
                    point.z*pixelsPerM10Unit);
            if(projected.clipW<=0f||!Float.isFinite(projected.x)||!Float.isFinite(projected.y)) continue;
            minX=Math.min(minX,projected.x);minY=Math.min(minY,projected.y);
            maxX=Math.max(maxX,projected.x);maxY=Math.max(maxY,projected.y);
        }
        if(!Float.isFinite(minX)||!Float.isFinite(minY)) return null;
        minX=Math.max(0f,Math.min(camera.widthPixels(),minX));
        maxX=Math.max(0f,Math.min(camera.widthPixels(),maxX));
        minY=Math.max(0f,Math.min(camera.heightPixels(),minY));
        maxY=Math.max(0f,Math.min(camera.heightPixels(),maxY));
        if(maxX<=minX||maxY<=minY) return null;
        return new Bounds(minX,minY,maxX,maxY);
    }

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
