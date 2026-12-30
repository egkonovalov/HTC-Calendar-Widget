package com.egkonovalov.htcsenseclock;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import org.json.JSONArray;
import org.json.JSONException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws original M10 textured quads using recovered vertex geometry, pivot,
 * position, scale and opacity. It intentionally does not fake Fusion FX
 * perspective or quaternion rotation; those remain a separate 3D renderer task.
 */
public final class HtcM10TextureRenderer {
    private HtcM10TextureRenderer() {}

    public static final class SpriteBounds {
        public final float left, top, right, bottom;
        private SpriteBounds(float left, float top, float right, float bottom) {
            this.left=left; this.top=top; this.right=right; this.bottom=bottom;
        }
    }

    public static SpriteBounds bounds(HtcM10SceneAssetLoader.Control control,
                                      HtcM10ControlFrame frame) throws JSONException {
        if (control == null) return null;
        HtcM10RenderTransform transform = HtcM10RenderTransform.resolve(control, frame);
        if (!transform.visible || transform.opacity <= 0f) return null;
        float[][] vertices = vertices(control);
        if (vertices == null) return null;
        float[] pivot = pivot(control);
        float minX=Float.POSITIVE_INFINITY, minY=Float.POSITIVE_INFINITY;
        float maxX=Float.NEGATIVE_INFINITY, maxY=Float.NEGATIVE_INFINITY;
        for (float[] vertex : vertices) {
            float x = transform.x + pivot[0] + vertex[0] * transform.scaleX;
            float y = transform.y + pivot[1] + vertex[1] * transform.scaleY;
            minX=Math.min(minX,x); maxX=Math.max(maxX,x);
            minY=Math.min(minY,y); maxY=Math.max(maxY,y);
        }
        return new SpriteBounds(minX,minY,maxX,maxY);
    }

    public static void draw(Canvas canvas, AssetManager assets,
            HtcM10SceneAssetLoader.Scene scene, HtcM10CanvasRenderer.Style style,
            Map<String,HtcM10ControlFrame> frameByControl)
            throws IOException, JSONException {
        draw(canvas, assets, scene, style, frameByControl, null);
    }

    public static void draw(Canvas canvas, AssetManager assets,
            HtcM10SceneAssetLoader.Scene scene, HtcM10CanvasRenderer.Style style,
            Map<String,HtcM10ControlFrame> frameByControl,
            Map<String,Boolean> visibilityOverrides)
            throws IOException, JSONException {
        if (canvas == null || assets == null || scene == null || style == null)
            throw new IllegalArgumentException("canvas, assets, scene and style are required");
        HtcM10TextureAssetLoader textures = HtcM10TextureAssetLoader.open(assets);
        List<Sprite> sprites = new ArrayList<>();
        for (int i=0;i<scene.controls.size();i++) {
            HtcM10SceneAssetLoader.Control control=scene.controls.get(i);
            if (textures.resolveKey(control.name) == null) continue;
            HtcM10ControlFrame frame = frameFor(control, frameByControl);
            HtcM10HierarchyTransform.World transform=
                    HtcM10HierarchyTransform.resolve(scene,control,frameByControl);
            if (!transform.visible || transform.opacity <= 0f
                    || hasHiddenAncestor(scene, control, visibilityOverrides)) continue;
            float[][] vertices=vertices(control);
            if (vertices == null) continue;
            float[] pivot=pivot(control);
            float minX=Float.POSITIVE_INFINITY, minY=Float.POSITIVE_INFINITY;
            float maxX=Float.NEGATIVE_INFINITY, maxY=Float.NEGATIVE_INFINITY;
            for (float[] vertex:vertices) {
                minX=Math.min(minX,vertex[0]); maxX=Math.max(maxX,vertex[0]);
                minY=Math.min(minY,vertex[1]); maxY=Math.max(maxY,vertex[1]);
            }
            if (!(maxX>minX) || !(maxY>minY)) continue;
            Bitmap bitmap=textures.bitmapFor(control.name);
            if (bitmap == null) continue;
            sprites.add(new Sprite(control,bitmap,transform,pivot,
                    new RectF(minX,minY,maxX,maxY),i));
        }
        Collections.sort(sprites, Comparator
                .comparingInt((Sprite item)->item.transform.layer)
                .thenComparingInt(item->item.sourceOrder));

        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        for (Sprite sprite:sprites) {
            int save=canvas.save();
            canvas.scale(style.pixelsPerM10Unit,style.pixelsPerM10Unit);
            canvas.translate(style.originX/style.pixelsPerM10Unit,
                    style.originY/style.pixelsPerM10Unit);
            canvas.translate(sprite.transform.x + sprite.pivot[0],
                    sprite.transform.y + sprite.pivot[1]);
            canvas.scale(sprite.transform.scaleX,sprite.transform.scaleY);
            float[] q=sprite.transform.rotation;
            if (Math.abs(q[0])<1e-5f && Math.abs(q[1])<1e-5f)
                canvas.rotate((float)Math.toDegrees(2.0*Math.atan2(q[2],q[3])));
            paint.setAlpha(Math.round(sprite.transform.opacity*255f));
            canvas.drawBitmap(sprite.bitmap,null,sprite.destination,paint);
            canvas.restoreToCount(save);
        }
    }

    private static boolean hasHiddenAncestor(HtcM10SceneAssetLoader.Scene scene,
            HtcM10SceneAssetLoader.Control control, Map<String,Boolean> overrides) {
        if (overrides == null || overrides.isEmpty()) return false;
        HtcM10SceneAssetLoader.Control current = control;
        int guard = 0;
        while (current != null && guard++ <= scene.controls.size()) {
            Boolean visible = overrides.get(current.offset);
            if (Boolean.FALSE.equals(visible)) return true;
            current = current.parentOffset == null ? null
                    : scene.controlAtOffset(current.parentOffset);
        }
        return false;
    }

    private static HtcM10ControlFrame frameFor(HtcM10SceneAssetLoader.Control control,
            Map<String,HtcM10ControlFrame> frames) {
        if (frames != null) {
            HtcM10ControlFrame frame=frames.get(control.offset);
            if (frame == null) frame=frames.get(control.name);
            if (frame != null) return frame;
        }
        Map<String,FusionFxTimeMapFunction> easing=new LinkedHashMap<>();
        for (Map.Entry<String,HtcM10SceneAssetLoader.Property> entry:control.properties.entrySet())
            if (entry.getValue().isAnimated())
                easing.put(entry.getKey(),FusionFxTimeMapFunction.LINEAR);
        return HtcM10ControlFrame.evaluate(control,0f,easing);
    }

    private static float[][] vertices(HtcM10SceneAssetLoader.Control control)
            throws JSONException {
        HtcM10SceneAssetLoader.Property property=control.properties.get("Vertices");
        return property == null ? null : property.staticFloatMatrix(4,3);
    }

    private static float[] pivot(HtcM10SceneAssetLoader.Control control) {
        HtcM10SceneAssetLoader.Property property=control.properties.get("PivotPosition");
        if (property == null || !(property.value instanceof JSONArray)) return new float[]{0f,0f};
        JSONArray value=(JSONArray)property.value;
        if (value.length()!=2) return new float[]{0f,0f};
        float x=(float)value.optDouble(0,Double.NaN), y=(float)value.optDouble(1,Double.NaN);
        if (!Float.isFinite(x) || !Float.isFinite(y)) return new float[]{0f,0f};
        return new float[]{x,y};
    }

    private static final class Sprite {
        final HtcM10SceneAssetLoader.Control control;
        final Bitmap bitmap;
        final HtcM10HierarchyTransform.World transform;
        final float[] pivot;
        final RectF destination;
        final int sourceOrder;
        Sprite(HtcM10SceneAssetLoader.Control control,Bitmap bitmap,
               HtcM10HierarchyTransform.World transform,float[] pivot,RectF destination,int sourceOrder) {
            this.control=control; this.bitmap=bitmap; this.transform=transform;
            this.pivot=pivot; this.destination=destination; this.sourceOrder=sourceOrder;
        }
    }
}
