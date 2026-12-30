package com.egkonovalov.htcsenseclock;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Matrix;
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
 * Draws original M10 textured quads using recovered vertex geometry and
 * inherited position, pivot, scale, quaternion rotation and opacity. Projection
 * is orthographic; Fusion FX camera perspective and depth sorting remain open.
 *
 * Native investigation (analysis/FUSION-CAMERA-CREATION-TRACE.md) confirms
 * that Timeline::BuildUpdateTree scans child nodes for the special "Camera"
 * reference and retains the result at +0x338. GetRenderCamera checks the
 * current Timeline, then ancestors only when they expose the "Timeline"
 * property, then the local +0x33c fallback. This ownership algorithm is
 * ported in HtcM10CameraBinding; the concrete host camera instance and
 * effective projection values are still unresolved.
 * Keep this renderer orthographic until the inherited camera configuration
 * is recovered. Do not infer the active projection from Camera constructor
 * defaults or from FxHost::ProjectToZDepth, whose known call site is drag
 * projection rather than the main render pass.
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

    public static SpriteBounds bounds(HtcM10SceneAssetLoader.Scene scene,
            HtcM10SceneAssetLoader.Control control,
            Map<String,HtcM10ControlFrame> frames) throws JSONException {
        if(scene==null||control==null) return null;
        HtcM10HierarchyTransform.World world=HtcM10HierarchyTransform.resolve(scene,control,frames);
        // Projection bounds are fixed from the base M10 pose; visibility and
        // animated opacity must not resize the widget while a tile flips.
        float[][] points=vertices(control);
        if(points==null) return null;
        float[] pivot=pivot(control);
        float minX=Float.POSITIVE_INFINITY,minY=Float.POSITIVE_INFINITY;
        float maxX=Float.NEGATIVE_INFINITY,maxY=Float.NEGATIVE_INFINITY;
        for(float[] vertex:points) {
            HtcM10HierarchyTransform.Point p=world.map(vertex[0],vertex[1],vertex[2]);
            float x=p.x,y=p.y;
            minX=Math.min(minX,x);maxX=Math.max(maxX,x);
            minY=Math.min(minY,y);maxY=Math.max(maxY,y);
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
        if(assets==null) throw new IllegalArgumentException("assets are required");
        draw(canvas,HtcM10TextureAssetLoader.open(assets),scene,style,frameByControl,visibilityOverrides);
    }

    public static void draw(Canvas canvas,HtcM10TextureAssetLoader textures,
            HtcM10SceneAssetLoader.Scene scene,HtcM10CanvasRenderer.Style style,
            Map<String,HtcM10ControlFrame> frameByControl,
            Map<String,Boolean> visibilityOverrides)
            throws IOException,JSONException {
        draw(canvas,textures,scene,style,frameByControl,visibilityOverrides,
                Integer.MIN_VALUE,Integer.MAX_VALUE);
    }

    /** Draw only parent-scene layers in the half-open [minLayer,maxLayer) range. */
    public static void draw(Canvas canvas,HtcM10TextureAssetLoader textures,
            HtcM10SceneAssetLoader.Scene scene,HtcM10CanvasRenderer.Style style,
            Map<String,HtcM10ControlFrame> frameByControl,
            Map<String,Boolean> visibilityOverrides,int minLayer,int maxLayer)
            throws IOException,JSONException {
        if (canvas == null || textures == null || scene == null || style == null)
            throw new IllegalArgumentException("canvas, texture loader, scene and style are required");
        List<Sprite> sprites = new ArrayList<>();
        for (int i=0;i<scene.controls.size();i++) {
            HtcM10SceneAssetLoader.Control control=scene.controls.get(i);
            if (textures.resolveKey(control.name) == null) continue;
            HtcM10ControlFrame frame = frameFor(control, frameByControl);
            HtcM10HierarchyTransform.World transform=
                    HtcM10HierarchyTransform.resolve(scene,control,frameByControl);
            if (!transform.visible || transform.opacity <= 0f
                    || transform.layer<minLayer || transform.layer>=maxLayer
                    || hasHiddenAncestor(scene, control, visibilityOverrides)) continue;
            float[][] vertices=vertices(control);
            if (vertices == null) continue;
            float[] pivot=pivot(control);
            Bitmap bitmap=textures.bitmapFor(control.name);
            if (bitmap == null) continue;
            sprites.add(new Sprite(control,bitmap,transform,vertices,
                    sourcePoints(control,bitmap.getWidth(),bitmap.getHeight()),i));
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
            // Respect the original M10 TextureUV mapping recovered for this quad.
            // Falling back to bitmap corners is already handled by sourcePoints().
            float[] source=sprite.source;
            float[] target=new float[8];
            for(int corner=0;corner<4;corner++) {
                float[] vertex=sprite.vertices[corner];
                HtcM10HierarchyTransform.Point point=sprite.transform.map(
                        vertex[0],vertex[1],vertex[2]);
                target[corner*2]=point.x;
                target[corner*2+1]=point.y;
            }
            Matrix textureToScene=new Matrix();
            if(!textureToScene.setPolyToPoly(source,0,target,0,4)) {
                canvas.restoreToCount(save);
                continue;
            }
            canvas.concat(textureToScene);
            paint.setAlpha(Math.round(sprite.transform.opacity*255f));
            canvas.drawBitmap(sprite.bitmap,0f,0f,paint);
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

    static float[] sourcePoints(HtcM10SceneAssetLoader.Control control,int width,int height)
            throws JSONException {
        float[] standard={0f,0f,width,0f,width,height,0f,height};
        HtcM10SceneAssetLoader.Property property=control.properties.get("TextureUV");
        if(property==null||!(property.value instanceof JSONArray))return standard;
        JSONArray uv=(JSONArray)property.value;
        if(uv.length()!=4)return standard;
        float[] source=new float[8];
        for(int i=0;i<4;i++) {
            Object rowValue=uv.opt(i);
            if(!(rowValue instanceof JSONArray))return standard;
            JSONArray row=(JSONArray)rowValue;
            if(row.length()!=2)return standard;
            double u=row.optDouble(0,Double.NaN),v=row.optDouble(1,Double.NaN);
            if(!Double.isFinite(u)||!Double.isFinite(v))return standard;
            source[i*2]=(float)(u*width);
            source[i*2+1]=(float)(v*height);
        }
        return source;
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
        final float[][] vertices;
        final float[] source;
        final int sourceOrder;
        Sprite(HtcM10SceneAssetLoader.Control control,Bitmap bitmap,
               HtcM10HierarchyTransform.World transform,float[][] vertices,
               float[] source,int sourceOrder) {
            this.control=control; this.bitmap=bitmap; this.transform=transform;
            this.vertices=vertices; this.source=source; this.sourceOrder=sourceOrder;
        }
    }
}
