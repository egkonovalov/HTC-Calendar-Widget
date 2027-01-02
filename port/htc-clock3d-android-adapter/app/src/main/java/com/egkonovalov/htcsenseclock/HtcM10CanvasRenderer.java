package com.egkonovalov.htcsenseclock;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Matrix;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Android Canvas bridge for recovered M10 text controls.
 *
 * Text labels inherit the full M10 hierarchy, camera perspective, homogeneous
 * frustum clipping, authored FontID family/size/weight, inherited opacity,
 * and layer-level interleaving with textured sprites. Native font metrics,
 * rich layout, shadows, and same-layer text/sprite depth sorting remain open.
 */
public final class HtcM10CanvasRenderer {
    private HtcM10CanvasRenderer() {}

    public static final class Style {
        public final float pixelsPerM10Unit;
        public final float originX, originY, textSizePx;
        public final int color;
        public final Typeface typeface;

        public Style(float pixelsPerM10Unit, float originX, float originY,
                     float textSizePx, int color, Typeface typeface) {
            if (!Float.isFinite(pixelsPerM10Unit) || pixelsPerM10Unit <= 0f)
                throw new IllegalArgumentException("pixelsPerM10Unit must be positive and finite");
            if (!Float.isFinite(originX) || !Float.isFinite(originY)
                    || !Float.isFinite(textSizePx) || textSizePx <= 0f)
                throw new IllegalArgumentException("invalid Canvas style geometry");
            this.pixelsPerM10Unit=pixelsPerM10Unit; this.originX=originX; this.originY=originY;
            this.textSizePx=textSizePx; this.color=color;
            this.typeface=typeface == null ? Typeface.DEFAULT : typeface;
        }
    }

    public static Bitmap renderTextLabels(HtcM10SceneAssetLoader.Scene scene,
            int width, int height, Style style, Map<String,String> textByControl,
            Map<String,HtcM10ControlFrame> frameByControl) {
        if (scene == null || style == null || textByControl == null)
            throw new IllegalArgumentException("scene, style and text map are required");
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("invalid bitmap size");
        Bitmap bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bitmap);
        canvas.save();
        canvas.clipRect(0,0,width,height);
        canvas.scale(style.pixelsPerM10Unit,style.pixelsPerM10Unit);
        canvas.translate(style.originX/style.pixelsPerM10Unit,
                style.originY/style.pixelsPerM10Unit);

        List<DrawableLabel> labels=new ArrayList<>();
        for (int i=0;i<scene.controls.size();i++) {
            HtcM10SceneAssetLoader.Control control=scene.controls.get(i);
            if (!"FxTextLabel".equals(control.nativeClass)) continue;
            String text=textByControl.get(control.name);
            if (text == null || text.isEmpty()) continue;
            HtcM10ControlFrame frame=frameByControl == null ? null : frameByControl.get(control.offset);
            if (frame == null && frameByControl != null) frame=frameByControl.get(control.name);
            HtcM10RenderTransform transform;
            try { transform=HtcM10RenderTransform.resolve(control,frame); }
            catch (IllegalArgumentException missingFrame) { continue; }
            if (!transform.visible) continue;
            labels.add(new DrawableLabel(control,text,transform,i));
        }
        Collections.sort(labels, Comparator
                .comparingInt((DrawableLabel item)->item.transform.layer)
                .thenComparingInt(item->item.sourceOrder));

        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        paint.setColor(style.color);
        paint.setTextSize(style.textSizePx/style.pixelsPerM10Unit);
        paint.setTypeface(style.typeface);
        paint.setTextAlign(Paint.Align.LEFT);
        for (DrawableLabel item:labels) {
            int save=canvas.save();
            HtcM10RenderTransform t=item.transform;
            canvas.translate(t.x,t.y);
            canvas.scale(t.scaleX,t.scaleY);
            paint.setAlpha(Math.round(t.opacity*255f));
            canvas.drawText(item.text,0f,0f,paint);
            canvas.restoreToCount(save);
        }
        canvas.restore();
        return bitmap;
    }

    /**
     * Render one orientation's real M10 text controls into the widget-sized
     * transparent bitmap. The projection is fitted from the recovered label
     * anchor coordinates; it does not assume dp units or a fabricated scene
     * width/height. Frame zero is used only as the initial scene pose.
     */
    public static Bitmap renderClockWeatherLabels(HtcM10SceneAssetLoader.Scene scene,
            int widthPx, int heightPx, float density, boolean landscape,
            Map<String,String> textByControl) {
        return renderClockWeatherScene(null,scene,widthPx,heightPx,density,landscape,textByControl);
    }

    /** Render HTC image quads, then perspective-projected dynamic text labels. */
    public static Bitmap renderClockWeatherScene(android.content.res.AssetManager assets,
            HtcM10SceneAssetLoader.Scene scene, int widthPx, int heightPx,
            float density, boolean landscape, Map<String,String> textByControl) {
        return renderClockWeatherScene(assets, scene, widthPx, heightPx, density,
                landscape, textByControl, null, null);
    }

    /**
     * Render with the live DigitControl frame samples and inherited tile visibility.
     * Frame maps use stable M10 source offsets, never repeated display names.
     */
    public static Bitmap renderClockWeatherScene(android.content.res.AssetManager assets,
            HtcM10SceneAssetLoader.Scene scene, int widthPx, int heightPx,
            float density, boolean landscape, Map<String,String> textByControl,
            Map<String,HtcM10ControlFrame> frameOverrides,
            Map<String,Boolean> visibilityOverrides) {
        return renderClockWeatherScene(assets,scene,widthPx,heightPx,density,landscape,
                textByControl,frameOverrides,visibilityOverrides,null);
    }

    public static Bitmap renderClockWeatherScene(android.content.res.AssetManager assets,
            HtcM10SceneAssetLoader.Scene scene, int widthPx, int heightPx,
            float density, boolean landscape, Map<String,String> textByControl,
            Map<String,HtcM10ControlFrame> frameOverrides,
            Map<String,Boolean> visibilityOverrides,
            Map<String,Float> digitFrameOverrides) {
        return renderClockWeatherScene(assets,scene,widthPx,heightPx,density,landscape,
                textByControl,frameOverrides,visibilityOverrides,digitFrameOverrides,null);
    }

    /** Render the selected legacy HTC M10 v2 condition scene inside the v14 forecast container. */
    public static Bitmap renderClockWeatherScene(android.content.res.AssetManager assets,
            HtcM10SceneAssetLoader.Scene scene, int widthPx, int heightPx,
            float density, boolean landscape, Map<String,String> textByControl,
            Map<String,HtcM10ControlFrame> frameOverrides,
            Map<String,Boolean> visibilityOverrides,
            Map<String,Float> digitFrameOverrides,
            HtcM10SceneAssetLoader.Scene conditionScene) {
        return renderClockWeatherScene(assets,scene,widthPx,heightPx,density,landscape,
                textByControl,frameOverrides,visibilityOverrides,digitFrameOverrides,
                conditionScene,null);
    }

    /** Render the condition scene with its own sampled v2 animation frames. */
    public static Bitmap renderClockWeatherScene(android.content.res.AssetManager assets,
            HtcM10SceneAssetLoader.Scene scene, int widthPx, int heightPx,
            float density, boolean landscape, Map<String,String> textByControl,
            Map<String,HtcM10ControlFrame> frameOverrides,
            Map<String,Boolean> visibilityOverrides,
            Map<String,Float> digitFrameOverrides,
            HtcM10SceneAssetLoader.Scene conditionScene,
            Map<String,HtcM10ControlFrame> conditionFrames) {
        HtcM10TextureAssetLoader textures=null;
        if(assets!=null) {
            try { textures=HtcM10TextureAssetLoader.open(assets); }
            catch(java.io.IOException | org.json.JSONException unavailableTextures) { /* Keep text-only rendering available. */ }
        }
        return renderClockWeatherScene(assets,scene,widthPx,heightPx,density,landscape,
                textByControl,frameOverrides,visibilityOverrides,digitFrameOverrides,
                conditionScene,conditionFrames,textures);
    }

    /** Render using a caller-owned bitmap cache so 30 fps playback does not decode PNGs repeatedly. */
    public static Bitmap renderClockWeatherScene(android.content.res.AssetManager assets,
            HtcM10SceneAssetLoader.Scene scene, int widthPx, int heightPx,
            float density, boolean landscape, Map<String,String> textByControl,
            Map<String,HtcM10ControlFrame> frameOverrides,
            Map<String,Boolean> visibilityOverrides,
            Map<String,Float> digitFrameOverrides,
            HtcM10SceneAssetLoader.Scene conditionScene,
            Map<String,HtcM10ControlFrame> conditionFrames,
            HtcM10TextureAssetLoader textureLoader) {
        if (scene == null || textByControl == null)
            throw new IllegalArgumentException("scene and text map are required");
        if (widthPx <= 0 || heightPx <= 0 || !Float.isFinite(density) || density <= 0f)
            throw new IllegalArgumentException("invalid target viewport");
        HtcM10TextureRenderer.resetDiagnosticFrame();

        Map<String,HtcM10ControlFrame> frames=new java.util.LinkedHashMap<>();
        // TimelineExecutor supplies evaluated frames for every descendant,
        // including non-textured parent controls (til / tile_all_). Preserve
        // those samples so hierarchy transforms do not silently fall back
        // to frame zero when the textured child is drawn.
        mergeFrameOverrides(frames,frameOverrides);
        // DigitControl selects a frame on each nested first/second tile
        // timeline. Those timelines also own animated opacity/rotation on
        // their flattened sprite descendants, so sampling only the sprite
        // itself leaves its ancestors at frame zero (where most digit faces
        // are transparent). Seed the selected timeline poses into the same
        // hierarchy frame map before resolving any textured control.
        if(digitFrameOverrides!=null&&!digitFrameOverrides.isEmpty()) {
            for(HtcM10SceneAssetLoader.Control control:scene.controls) {
                Float selectedFrame=digitFrameOverrides.get(control.offset);
                if(selectedFrame==null) selectedFrame=digitFrameOverrides.get(control.name);
                if(selectedFrame==null) continue;
                Map<String,FusionFxTimeMapFunction> easing=new java.util.LinkedHashMap<>();
                for(Map.Entry<String,HtcM10SceneAssetLoader.Property> entry:control.properties.entrySet())
                    if(entry.getValue().isAnimated())
                        easing.put(entry.getKey(),FusionFxTimeMapFunction.LINEAR);
                try {
                    frames.put(control.offset,HtcM10ControlFrame.evaluate(
                            control,selectedFrame.floatValue(),easing));
                } catch(IllegalArgumentException malformedDigitTimeline) {
                    // An incomplete optional tile track must not abort other clock layers.
                }
            }
        }
        // DigitControl timelines are flattened into the exported M10 hierarchy:
        // the selected first/second tile frame also drives animated transforms on
        // intermediate layer and group controls, not only the final sprite quad.
        // Resolve the owning tile timeline for every descendant and sample the
        // descendant at that same frame before hierarchy transforms are composed.
        if(digitFrameOverrides!=null&&!digitFrameOverrides.isEmpty()) {
            for(HtcM10SceneAssetLoader.Control control:scene.controls) {
                Float selectedFrame=digitFrameForControl(scene,control,digitFrameOverrides);
                if(selectedFrame==null) continue;
                Map<String,FusionFxTimeMapFunction> easing=new java.util.LinkedHashMap<>();
                for(Map.Entry<String,HtcM10SceneAssetLoader.Property> entry:control.properties.entrySet())
                    if(entry.getValue().isAnimated())
                        easing.put(entry.getKey(),FusionFxTimeMapFunction.LINEAR);
                try {
                    frames.put(control.offset,HtcM10ControlFrame.evaluate(
                            control,selectedFrame.floatValue(),easing));
                } catch(IllegalArgumentException malformedDigitTrack) {
                    // Keep the last valid sampled pose for incomplete optional tracks.
                }
            }
        }
        Map<String,HtcM10ControlFrame> projectionFrames=new java.util.LinkedHashMap<>();
        for(HtcM10SceneAssetLoader.Control source:scene.controls) {
            Map<String,FusionFxTimeMapFunction> baseEasing=new java.util.LinkedHashMap<>();
            for(Map.Entry<String,HtcM10SceneAssetLoader.Property> entry:source.properties.entrySet())
                if(entry.getValue().isAnimated()) baseEasing.put(entry.getKey(),FusionFxTimeMapFunction.LINEAR);
            try {
                projectionFrames.put(source.offset,HtcM10ControlFrame.evaluate(source,0f,baseEasing));
            } catch(IllegalArgumentException malformedTrack) {
                // A malformed optional track must not change the scene's fixed projection bounds.
            }
        }
        Map<String,Boolean> expandedVisibility=new java.util.LinkedHashMap<>();
        if(visibilityOverrides!=null) expandedVisibility.putAll(visibilityOverrides);
        float minX=Float.POSITIVE_INFINITY, minY=Float.POSITIVE_INFINITY;
        float maxX=Float.NEGATIVE_INFINITY, maxY=Float.NEGATIVE_INFINITY;
        String suffix=landscape ? "_l" : "_p";
        for (HtcM10SceneAssetLoader.Control control:scene.controls) {
            if ("FxTextLabel".equals(control.nativeClass) && control.name.endsWith(suffix)) {
                Map<String,FusionFxTimeMapFunction> easing=new java.util.LinkedHashMap<>();
                for (Map.Entry<String,HtcM10SceneAssetLoader.Property> entry:control.properties.entrySet())
                    if (entry.getValue().isAnimated()) easing.put(entry.getKey(),FusionFxTimeMapFunction.LINEAR);
                Float digitFrame=digitFrameForControl(scene,control,digitFrameOverrides);
                HtcM10ControlFrame frame=digitFrame==null
                        ? frames.get(control.offset)
                        : HtcM10ControlFrame.evaluate(control,digitFrame,easing);
                // Keep the exact pose emitted by the owning HTC timeline.
                // Re-sampling every label at frame zero here silently erased
                // inherited weather/clock animation state before composition.
                if (frame == null) frame=HtcM10ControlFrame.evaluate(control,0f,easing);
                frames.put(control.offset,frame);
                String digitTimeline=digitTimelineForControl(scene,control,digitFrameOverrides);
                if(digitTimeline!=null&&visibilityOverrides!=null
                        &&visibilityOverrides.containsKey(digitTimeline))
                    expandedVisibility.put(control.offset,visibilityOverrides.get(digitTimeline));
                if (!frames.containsKey(control.name)) frames.put(control.name,frame);
                HtcM10ControlFrame projectionFrame=projectionFrames.get(control.offset);
                HtcM10RenderTransform transform=HtcM10RenderTransform.resolve(control,
                        projectionFrame==null?frame:projectionFrame);
                if (transform.hasPosition && transform.visible) {
                    minX=Math.min(minX,transform.x); maxX=Math.max(maxX,transform.x);
                    minY=Math.min(minY,transform.y); maxY=Math.max(maxY,transform.y);
                }
            } else if (HtcM10TextureNameResolver.looksLikeTextureControl(control.name)) {
                Map<String,FusionFxTimeMapFunction> easing=new java.util.LinkedHashMap<>();
                for (Map.Entry<String,HtcM10SceneAssetLoader.Property> entry:control.properties.entrySet())
                    if (entry.getValue().isAnimated()) easing.put(entry.getKey(),FusionFxTimeMapFunction.LINEAR);
                Float digitFrame=digitFrameForControl(scene,control,digitFrameOverrides);
                HtcM10ControlFrame frame=digitFrame==null
                        ? frames.get(control.offset)
                        : HtcM10ControlFrame.evaluate(control,digitFrame,easing);
                // Keep the exact pose emitted by the owning HTC timeline.
                // Re-sampling every label at frame zero here silently erased
                // inherited weather/clock animation state before composition.
                if (frame == null) frame=HtcM10ControlFrame.evaluate(control,0f,easing);
                frames.put(control.offset,frame);
                String digitTimeline=digitTimelineForControl(scene,control,digitFrameOverrides);
                if(digitTimeline!=null&&visibilityOverrides!=null
                        &&visibilityOverrides.containsKey(digitTimeline))
                    expandedVisibility.put(control.offset,visibilityOverrides.get(digitTimeline));
                try {
                    HtcM10TextureRenderer.SpriteBounds bounds=HtcM10TextureRenderer.bounds(
                            scene,control,projectionFrames);
                    if (bounds != null) {
                        minX=Math.min(minX,bounds.left); maxX=Math.max(maxX,bounds.right);
                        minY=Math.min(minY,bounds.top); maxY=Math.max(maxY,bounds.bottom);
                    }
                } catch (org.json.JSONException invalidGeometry) {
                    // Preserve the source record; a surface with incomplete geometry is skipped.
                }
            }
        }
        if (!Float.isFinite(minX) || !Float.isFinite(minY))
            return Bitmap.createBitmap(widthPx,heightPx,Bitmap.Config.ARGB_8888);
        // Rosie attaches the 4x2 clock/weather M10 inside its 4x2 SceneContainer.
        // The original root timeline Dimensions are the authored child viewport
        // (530x344), while the Rosie SceneContainer is 530x414. Do not fit to
        // visible child content or stretch it to the host container's extra 70 units.
        float[] authoredViewport=null;
        try {
            authoredViewport=rootSceneViewportBounds(scene,projectionFrames);
        } catch(org.json.JSONException | IllegalArgumentException malformedRootViewport) {
            // Retain the recovered visible-content bounds if root metadata is malformed.
        }
        if(authoredViewport!=null) {
            minX=authoredViewport[0]; minY=authoredViewport[1];
            maxX=authoredViewport[2]; maxY=authoredViewport[3];
        }
        float sourceWidth=Math.max(1f,maxX-minX), sourceHeight=Math.max(1f,maxY-minY);
        float margin=Math.max(4f,Math.min(widthPx,heightPx)*0.06f);
        float scale=Math.min((widthPx-2f*margin)/sourceWidth,
                (heightPx-2f*margin)/sourceHeight);
        if (!Float.isFinite(scale) || scale <= 0f)
            throw new IllegalArgumentException("M10 scene bounds do not fit target viewport");
        Style fitted=new Style(scale,margin-minX*scale,margin-minY*scale,
                13f*density,0xffffffff,Typeface.DEFAULT);

        Bitmap output=Bitmap.createBitmap(widthPx,heightPx,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(output);
        HtcM10CameraMatrices textCamera=new HtcM10CameraMatrices(
                HtcM10DeviceCameraSetup.create(widthPx,heightPx));
        if (textureLoader != null) {
            drawLayerInterleaved(canvas,textureLoader,scene,fitted,frames,
                    expandedVisibility,textByControl,textCamera,conditionScene,conditionFrames);
        } else {
            drawPerspectiveTextLabels(canvas,scene,fitted,textByControl,frames,
                    expandedVisibility,textCamera,Integer.MIN_VALUE,Integer.MAX_VALUE);
        }
        return output;
    }

    /** Recreates the renderer's fixed scene fit so interactive M10 hitboxes share its pixel coordinates. */
    static Style fittedStyleForScene(HtcM10SceneAssetLoader.Scene scene,int widthPx,int heightPx,
            float density,boolean landscape) {
        if(scene==null||widthPx<=0||heightPx<=0||!Float.isFinite(density)||density<=0f)return null;
        Map<String,HtcM10ControlFrame> projectionFrames=new java.util.LinkedHashMap<>();
        for(HtcM10SceneAssetLoader.Control control:scene.controls) {
            Map<String,FusionFxTimeMapFunction> easing=new java.util.LinkedHashMap<>();
            for(Map.Entry<String,HtcM10SceneAssetLoader.Property> entry:control.properties.entrySet())
                if(entry.getValue().isAnimated())easing.put(entry.getKey(),FusionFxTimeMapFunction.LINEAR);
            try { projectionFrames.put(control.offset,HtcM10ControlFrame.evaluate(control,0f,easing)); }
            catch(IllegalArgumentException malformedTrack) { /* optional track */ }
        }
        float minX=Float.POSITIVE_INFINITY,minY=Float.POSITIVE_INFINITY;
        float maxX=Float.NEGATIVE_INFINITY,maxY=Float.NEGATIVE_INFINITY;
        String suffix=landscape?"_l":"_p";
        for(HtcM10SceneAssetLoader.Control control:scene.controls) {
            if("FxTextLabel".equals(control.nativeClass)&&control.name.endsWith(suffix)) {
                HtcM10ControlFrame frame=projectionFrames.get(control.offset);
                if(frame==null)continue;
                try {
                    HtcM10RenderTransform transform=HtcM10RenderTransform.resolve(control,frame);
                    if(transform.hasPosition&&transform.visible) {
                        minX=Math.min(minX,transform.x);maxX=Math.max(maxX,transform.x);
                        minY=Math.min(minY,transform.y);maxY=Math.max(maxY,transform.y);
                    }
                } catch(IllegalArgumentException malformedLabelTransform) {
                    // A malformed optional text label must not abort the textured clock scene.
                }
            } else if(HtcM10TextureNameResolver.looksLikeTextureControl(control.name)) {
                try {
                    HtcM10TextureRenderer.SpriteBounds bounds=HtcM10TextureRenderer.bounds(scene,control,projectionFrames);
                    if(bounds!=null) {
                        minX=Math.min(minX,bounds.left);maxX=Math.max(maxX,bounds.right);
                        minY=Math.min(minY,bounds.top);maxY=Math.max(maxY,bounds.bottom);
                    }
                } catch(org.json.JSONException | IllegalArgumentException invalidGeometry) {
                    // One malformed optional sprite must not prevent the rest of the
                    // original clock scene, including its live digit animation, rendering.
                }
            }
        }
        if(!Float.isFinite(minX)||!Float.isFinite(minY))return null;
        try {
            float[] authored=rootSceneViewportBounds(scene,projectionFrames);
            if(authored!=null) {minX=authored[0];minY=authored[1];maxX=authored[2];maxY=authored[3];}
        } catch(org.json.JSONException | IllegalArgumentException malformedRoot) { /* retain visible-content bounds */ }
        float sourceWidth=Math.max(1f,maxX-minX),sourceHeight=Math.max(1f,maxY-minY);
        float margin=Math.max(4f,Math.min(widthPx,heightPx)*0.06f);
        float scale=Math.min((widthPx-2f*margin)/sourceWidth,(heightPx-2f*margin)/sourceHeight);
        if(!Float.isFinite(scale)||scale<=0f)return null;
        return new Style(scale,margin-minX*scale,margin-minY*scale,13f*density,0xffffffff,Typeface.DEFAULT);
    }
    static TreeSet<Integer> textLabelLayers(
            HtcM10SceneAssetLoader.Scene scene,Map<String,String> textByControl,
            Map<String,HtcM10ControlFrame> frames,Map<String,Boolean> visibilityOverrides) {
        TreeSet<Integer> layers=new TreeSet<>();
        for(HtcM10SceneAssetLoader.Control control:scene.controls) {
            if(!"FxTextLabel".equals(control.nativeClass)) continue;
            String text=textByControl.get(control.name);
            if(text==null||text.isEmpty()
                    ||HtcM10TextureRenderer.hasHiddenAncestor(scene,control,visibilityOverrides)) continue;
            try {
                HtcM10HierarchyTransform.World world=
                        HtcM10HierarchyTransform.resolve(scene,control,frames,visibilityOverrides);
                if(world.visible&&world.opacity>0f) layers.add(Math.round(world.layer));
            } catch(IllegalArgumentException malformedTransform) {
                // An incomplete optional label track must not abort the clock scene.
            }
        }
        return layers;
    }

    private static void drawLayerInterleaved(Canvas canvas,HtcM10TextureAssetLoader textures,
            HtcM10SceneAssetLoader.Scene scene,Style style,
            Map<String,HtcM10ControlFrame> frames,Map<String,Boolean> visibilityOverrides,
            Map<String,String> textByControl,HtcM10CameraMatrices camera,
            HtcM10SceneAssetLoader.Scene conditionScene,
            Map<String,HtcM10ControlFrame> conditionFrames) {
        TreeSet<Integer> layers=textLabelLayers(scene,textByControl,frames,visibilityOverrides);
        int nextLayer=Integer.MIN_VALUE;
        HtcM10SceneAssetLoader.Control container=conditionScene==null?null
                :scene.control("scenecontainer.forecast_weather_sta");
        int containerLayer=container==null?Integer.MAX_VALUE
                :Math.round(HtcM10HierarchyTransform.resolve(scene,container,frames).layer);
        if(conditionScene!=null&&containerLayer!=Integer.MAX_VALUE) {
            for(int layer:layers) {
                // The forecast scene container is composited at its own layer.
                // Weather text at that same layer belongs above the condition
                // artwork, not underneath it; stop before drawing that label layer.
                if(layer>=containerLayer) break;
                drawSpriteRange(canvas,textures,scene,style,frames,visibilityOverrides,
                        nextLayer,layer+1);
                drawTextRange(canvas,scene,style,textByControl,frames,visibilityOverrides,
                        camera,layer);
                nextLayer=layer+1;
            }
            drawSpriteRange(canvas,textures,scene,style,frames,visibilityOverrides,
                    nextLayer,containerLayer+1);
            try {
                HtcM10ConditionSceneRenderer.drawInto(canvas,textures,scene,
                        conditionScene,style,frames,conditionFrames);
            } catch(java.io.IOException | org.json.JSONException conditionUnavailable) {
                // Preserve the clock and text layers if an optional weather texture is absent.
            }
            // Native Sense draws the weather condition scene before its text
            // controls at the container's layer. Keep the labels above the icon.
            drawTextRange(canvas,scene,style,textByControl,frames,visibilityOverrides,
                    camera,containerLayer);
            nextLayer=containerLayer+1;
        }
        for(int layer:layers) {
            if(layer<nextLayer) continue;
            drawSpriteRange(canvas,textures,scene,style,frames,visibilityOverrides,
                    nextLayer,layer+1);
            drawTextRange(canvas,scene,style,textByControl,frames,visibilityOverrides,
                    camera,layer);
            nextLayer=layer+1;
        }
        drawSpriteRange(canvas,textures,scene,style,frames,visibilityOverrides,
                nextLayer,Integer.MAX_VALUE);
    }

    private static void drawSpriteRange(Canvas canvas,HtcM10TextureAssetLoader textures,
            HtcM10SceneAssetLoader.Scene scene,Style style,
            Map<String,HtcM10ControlFrame> frames,Map<String,Boolean> visibilityOverrides,
            int minLayer,int maxLayer) {
        if(minLayer>=maxLayer) return;
        try {
            HtcM10TextureRenderer.draw(canvas,textures,scene,style,frames,
                    visibilityOverrides,minLayer,maxLayer);
        } catch(java.io.IOException | org.json.JSONException textureUnavailable) {
            // Continue with later sprite and text layers if an optional texture is absent.
        }
    }

    private static void drawTextRange(Canvas canvas,HtcM10SceneAssetLoader.Scene scene,
            Style style,Map<String,String> textByControl,Map<String,HtcM10ControlFrame> frames,
            Map<String,Boolean> visibilityOverrides,HtcM10CameraMatrices camera,int layer) {
        drawPerspectiveTextLabels(canvas,scene,style,textByControl,frames,visibilityOverrides,
                camera,layer,layer+1);
    }

    /**
     * Draw native M10 text labels through the same hierarchy and camera as
     * textured sprites. The text quad is clipped in homogeneous clip space,
     * then a single projective homography preserves perspective across glyphs.
     */
    private static void drawPerspectiveTextLabels(Canvas canvas,
            HtcM10SceneAssetLoader.Scene scene,Style style,
            Map<String,String> textByControl,Map<String,HtcM10ControlFrame> frames,
            Map<String,Boolean> visibilityOverrides,HtcM10CameraMatrices camera,
            int minLayer,int maxLayer) {
        List<PerspectiveLabel> labels=new ArrayList<>();
        for(int i=0;i<scene.controls.size();i++) {
            HtcM10SceneAssetLoader.Control control=scene.controls.get(i);
            if(!"FxTextLabel".equals(control.nativeClass)) continue;
            String text=textByControl.get(control.name);
            if(text==null||text.isEmpty()
                    ||HtcM10TextureRenderer.hasHiddenAncestor(scene,control,visibilityOverrides)) continue;
            try {
                HtcM10HierarchyTransform.World world=
                        HtcM10HierarchyTransform.resolve(scene,control,frames,visibilityOverrides);
                if(!world.visible||world.opacity<=0f
                        ||world.layer<minLayer||world.layer>=maxLayer) continue;
                labels.add(new PerspectiveLabel(text,world,i,fontId(control),
                        verticalAlignmentFromControl(control),ellipsisModeFromControl(control),
                        propertyFloat(control,"FadingEdgeStrength",0f),
                        propertyInt(control,"LabelHeightMode",0),
                        lineHeightFromControl(control),
                        textAreaWidthFromControl(control),
                        propertyFloat(control,"Multiline",0f)>0f,
                        Math.max(1,propertyInt(control,"MaxLineCount",1)),
                        false, // Native font-correction state is not serialized/decoded yet.
                        fontSizeFromFontId(fontId(control),style.textSizePx/style.pixelsPerM10Unit)));
            } catch(IllegalArgumentException malformedTransform) {
                // An incomplete optional label track must not abort the clock scene.
            }
        }
        Collections.sort(labels,Comparator
                .comparingInt((PerspectiveLabel label)->label.world.layer)
                .thenComparingInt(label->label.sourceOrder));

        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
        paint.setColor(style.color);
        paint.setTextAlign(Paint.Align.LEFT);
        for(PerspectiveLabel label:labels) {
            String fontId=label.fontId;
            paint.setTypeface(Typeface.create(fontFamilyFromFontId(fontId),fontStyleFromFontId(fontId)));
            paint.setTextSize(fontSizeFromFontId(fontId,
                    style.textSizePx/style.pixelsPerM10Unit));
            Paint.FontMetrics metrics=paint.getFontMetrics();
            float textWidth=paint.measureText(label.text);
            if(!Float.isFinite(textWidth)||textWidth<=0f) continue;
            float areaWidth=label.areaWidth>0f?label.areaWidth:textWidth;
            String[] lines=layoutLines(label.text,paint,areaWidth,label.multiline,label.maxLineCount);
            if(lines.length==0) continue;
            float lineHeight=label.lineHeight>0f?label.lineHeight:
                    metrics.descent-metrics.ascent+metrics.leading;
            if(!Float.isFinite(lineHeight)||lineHeight<=0f) lineHeight=paint.getTextSize();
            float layoutHeight=lineHeight*lines.length;
            float baseline=nativeVerticalPositionAdjustment(metrics,label.verticalAlignment,
                    label.ellipsisMode,label.fontSize,label.fadingEdgeStrength,
                    label.labelHeightMode,label.fontCorrection,layoutHeight);
            float top=metrics.ascent+baseline,bottom=top+layoutHeight;
            float[] local={0f,top,areaWidth,top,areaWidth,bottom,0f,bottom};
            float[][] clipVertices=new float[4][6];
            float[] projected=new float[8];
            boolean valid=true;
            for(int corner=0;corner<4;corner++) {
                HtcM10HierarchyTransform.Point point=label.world.map(
                        local[corner*2],local[corner*2+1],0f);
                float[] clip=camera.clipCoordinates(
                        point.x*style.pixelsPerM10Unit+style.originX,
                        point.y*style.pixelsPerM10Unit+style.originY,
                        point.z*style.pixelsPerM10Unit);
                if(Math.abs(clip[3])<1e-6f) { valid=false; break; }
                projected[corner*2]=(clip[0]/clip[3]+1f)*0.5f*canvas.getWidth();
                projected[corner*2+1]=(1f-clip[1]/clip[3])*0.5f*canvas.getHeight();
                clipVertices[corner]=new float[]{
                        clip[0],clip[1],clip[2],clip[3],local[corner*2],local[corner*2+1]
                };
            }
            if(!valid) continue;
            List<float[]> polygon=HtcM10CameraClipper.clip(clipVertices);
            if(polygon.size()<3) continue;
            Path clipPath=new Path();
            for(int i=0;i<polygon.size();i++) {
                float[] v=polygon.get(i);
                if(v[3]<=0f) { valid=false; break; }
                float x=(v[0]/v[3]+1f)*0.5f*canvas.getWidth();
                float y=(1f-v[1]/v[3])*0.5f*canvas.getHeight();
                if(i==0) clipPath.moveTo(x,y); else clipPath.lineTo(x,y);
            }
            if(!valid) continue;
            clipPath.close();
            Matrix localToSurface=new Matrix();
            if(!localToSurface.setPolyToPoly(local,0,projected,0,4)) continue;
            paint.setAlpha(Math.round(label.world.opacity*255f));
            int save=canvas.save();
            canvas.clipPath(clipPath);
            canvas.concat(localToSurface);
            for(int line=0;line<lines.length;line++) canvas.drawText(lines[line],0f,baseline+line*lineHeight,paint);
            canvas.restoreToCount(save);
        }
    }

    private static int fontStyleSuffixStart(String fontId) {
        int end=fontId==null?0:fontId.length();
        while(end>0) {
            char suffix=fontId.charAt(end-1);
            if(suffix=='B'||suffix=='I') end--;
            else break;
        }
        return end;
    }

    static float fontSizeFromFontId(String fontId,float fallback) {
        if(fontId==null) return fallback;
        int end=fontStyleSuffixStart(fontId);
        int start=end;
        while(start>0 && (Character.isDigit(fontId.charAt(start-1))
                || fontId.charAt(start-1)=='.')) start--;
        if(start==end||start==0) return fallback;
        try {
            float size=Float.parseFloat(fontId.substring(start,end));
            return Float.isFinite(size)&&size>0f?size:fallback;
        } catch(NumberFormatException invalid) {
            return fallback;
        }
    }

    static String fontFamilyFromFontId(String fontId) {
        if(fontId==null||fontId.isEmpty()) return "sans-serif";
        int end=fontStyleSuffixStart(fontId);
        while(end>0 && (Character.isDigit(fontId.charAt(end-1))
                || fontId.charAt(end-1)=='.')) end--;
        String family=end>0?fontId.substring(0,end):"sans-serif";
        if ("Roboto".equalsIgnoreCase(family)) return "sans-serif";
        if ("HelveticaNeueLT Pro 35 Th".equalsIgnoreCase(family)) return "sans-serif-thin";
        return family;
    }

    static int fontStyleFromFontId(String fontId) {
        if(fontId==null) return Typeface.NORMAL;
        int end=fontStyleSuffixStart(fontId);
        String suffix=fontId.substring(end);
        boolean bold=suffix.indexOf('B')>=0;
        boolean italic=suffix.indexOf('I')>=0;
        if(bold&&italic) return Typeface.BOLD_ITALIC;
        if(bold) return Typeface.BOLD;
        if(italic) return Typeface.ITALIC;
        return Typeface.NORMAL;
    }

    /**
     * FxTextLabel.Size is serialized as a typed 8-byte value: a four-byte
     * type marker followed by a little-endian IEEE-754 horizontal extent.
     * The wrapper word is a separate field and is not the extent.
     */
    static float textAreaWidthFromControl(HtcM10SceneAssetLoader.Control control) {
        HtcM10SceneAssetLoader.Property property=control.property("Size");
        if(property==null||property.rawHex==null||property.rawHex.length()<16) return 0f;
        String hex=property.rawHex;
        int n=hex.length();
        try {
            long bits=Long.parseLong(hex.substring(n-8),16);
            float value=Float.intBitsToFloat(Integer.reverseBytes((int)bits));
            return Float.isFinite(value)&&value>0f?value:0f;
        } catch(NumberFormatException invalid) {
            return 0f;
        }
    }

    interface TextMetrics {
        int breakText(String text,float width);
        float measureText(String text);
    }

    /** Android-backed metrics adapter used by the production renderer. */
    static String[] layoutLines(String text,Paint paint,float width,boolean multiline,int maxLineCount) {
        return layoutLines(text,new TextMetrics() {
            @Override public int breakText(String value,float maxWidth) {
                return paint.breakText(value,true,maxWidth,null);
            }
            @Override public float measureText(String value) { return paint.measureText(value); }
        },width,multiline,maxLineCount);
    }

    /** Pure layout core, separated from Android Paint so its edge cases are JVM-testable. */
    static String[] layoutLines(String text,TextMetrics metrics,float width,
            boolean multiline,int maxLineCount) {
        if(text==null||text.isEmpty()) return new String[0];
        int limit=Math.max(1,maxLineCount);
        if(!multiline||limit==1||!Float.isFinite(width)||width<=0f) return new String[]{text};
        java.util.List<String> result=new java.util.ArrayList<>();
        boolean truncated=false;
        for(String paragraph:text.split("\\n",-1)) {
            String remaining=paragraph;
            if(remaining.isEmpty()) { if(result.size()<limit) result.add(""); else truncated=true; }
            while(!remaining.isEmpty()&&!truncated) {
                if(result.size()>=limit) { truncated=true; break; }
                int count=metrics.breakText(remaining,width);
                if(count<=0) count=Character.charCount(remaining.codePointAt(0));
                // Break counts are UTF-16 units; keep supplementary code points intact.
                if(count>0&&count<remaining.length()
                        &&Character.isHighSurrogate(remaining.charAt(count-1))
                        &&Character.isLowSurrogate(remaining.charAt(count)))
                    count=count==1?2:count-1;
                if(count<remaining.length()&&!Character.isWhitespace(remaining.charAt(count))) {
                    int boundary=remaining.lastIndexOf(' ',count-1);
                    if(boundary>0) count=boundary;
                }
                String line=remaining.substring(0,count).trim();
                if(line.isEmpty()) line=remaining.substring(0,count);
                result.add(line);
                remaining=remaining.substring(count).trim();
            }
            if(truncated) break;
        }
        if(result.isEmpty()) return new String[]{text};
        if(truncated) {
            int last=result.size()-1;
            result.set(last,ellipsizeEnd(result.get(last),metrics,width));
        }
        return result.toArray(new String[0]);
    }

    private static String ellipsizeEnd(String text,TextMetrics metrics,float width) {
        final String ellipsis="…";
        String value=text+ellipsis;
        while(!text.isEmpty()&&metrics.measureText(value)>width) {
            int end=text.offsetByCodePoints(text.length(),-1);
            text=text.substring(0,end);
            value=text+ellipsis;
        }
        return value;
    }

    /** LineHeight is an integer-valued M10 property (for example wrapper word 0x41 = 65). */
    static int lineHeightFromControl(HtcM10SceneAssetLoader.Control control) {
        return Math.max(0,propertyInt(control,"LineHeight",0));
    }

    static int verticalAlignmentFromControl(HtcM10SceneAssetLoader.Control control) {
        int value=propertyInt(control,"VertAlignment",0);
        return value>=0&&value<=2?value:0;
    }

    static int ellipsisModeFromControl(HtcM10SceneAssetLoader.Control control) {
        return Math.round(propertyFloat(control,"Ellipsis",0f));
    }

    static int propertyInt(HtcM10SceneAssetLoader.Control control,String name,int fallback) {
        HtcM10SceneAssetLoader.Property property=control.property(name);
        if(property==null) return fallback;
        if(property.value instanceof Number) return ((Number)property.value).intValue();
        float value=property.wrapperFloat();
        if(!Float.isNaN(value)&&!Float.isInfinite(value)&&value==Math.rint(value)) return (int)value;
        return property.wrapperInt();
    }

    static float propertyFloat(HtcM10SceneAssetLoader.Control control,String name,float fallback) {
        HtcM10SceneAssetLoader.Property property=control.property(name);
        if(property==null) return fallback;
        if(property.value instanceof Number) return ((Number)property.value).floatValue();
        float value=property.wrapperFloat();
        return !Float.isNaN(value)&&!Float.isInfinite(value)?value:fallback;
    }

    /** Mirrors Text::GetPositionAdjustment; font metrics/layout height are Android approximations. */
    static float nativeVerticalPositionAdjustment(Paint.FontMetrics metrics,int verticalAlignment,
            int ellipsisMode,float fontSize,float fadingEdgeStrength,int labelHeightMode,
            boolean fontCorrection,float layoutHeight) {
        float fontMetric=-metrics.ascent;
        float firstLineAdjustment;
        if(labelHeightMode==2) firstLineAdjustment=-fontMetric*fadingEdgeStrength;
        else if(labelHeightMode==1)
            firstLineAdjustment=-(fadingEdgeStrength==0f?fontMetric:fadingEdgeStrength);
        else firstLineAdjustment=-fadingEdgeStrength;
        float adjustedLayoutHeight=-layoutHeight;
        if(fontSize>0f&&fontCorrection)
            adjustedLayoutHeight+=fontSize+firstLineAdjustment;
        float factor=ellipsisMode==1?0.5f:ellipsisMode==2?1f:0f;
        return (float)Math.ceil(adjustedLayoutHeight*factor
                +firstLineAdjustment*(1f-factor));
    }

    private static String fontId(HtcM10SceneAssetLoader.Control control) {
        HtcM10SceneAssetLoader.Property property=control.property("FontID");
        return property!=null && property.value instanceof String
                ? (String)property.value : null;
    }

    private static final class PerspectiveLabel {
        final String text;
        final HtcM10HierarchyTransform.World world;
        final int sourceOrder;
        final String fontId;
        final int verticalAlignment,ellipsisMode,labelHeightMode,lineHeight;
        final float fontSize,fadingEdgeStrength,areaWidth;
        final boolean multiline,fontCorrection;
        final int maxLineCount;
        PerspectiveLabel(String text,HtcM10HierarchyTransform.World world,int sourceOrder,
                String fontId,int verticalAlignment,int ellipsisMode,float fadingEdgeStrength,
                int labelHeightMode,int lineHeight,float areaWidth,boolean multiline,int maxLineCount,
                boolean fontCorrection,float fontSize) {
            this.text=text; this.world=world; this.sourceOrder=sourceOrder;
            this.fontId=fontId; this.verticalAlignment=verticalAlignment;
            this.ellipsisMode=ellipsisMode; this.fadingEdgeStrength=fadingEdgeStrength;
            this.labelHeightMode=labelHeightMode; this.lineHeight=lineHeight; this.areaWidth=areaWidth;
            this.multiline=multiline; this.maxLineCount=maxLineCount;
            this.fontCorrection=fontCorrection; this.fontSize=fontSize;
        }
    }

    /** Returns the authored root-timeline viewport in world M10 coordinates, or null if absent. */
    static float[] rootSceneViewportBounds(HtcM10SceneAssetLoader.Scene scene,
            Map<String,HtcM10ControlFrame> frames) throws org.json.JSONException {
        if(scene==null) return null;
        for(HtcM10SceneAssetLoader.Control control:scene.controls) {
            // M10 v14 often omits parent_offset even when the owner lists
            // this control in child_offsets. Use the recovered hierarchy so
            // nested timelines cannot be mistaken for the scene root viewport.
            if(HtcM10HierarchyTransform.inferredParent(scene,control)!=null
                    || !control.isTimeline()) continue;
            HtcM10SceneAssetLoader.Property property=control.property("Dimensions");
            if(property==null || !(property.value instanceof org.json.JSONArray)) continue;
            org.json.JSONArray dimensions=(org.json.JSONArray)property.value;
            if(dimensions.length()<2) continue;
            double width=dimensions.optDouble(0,Double.NaN);
            double height=dimensions.optDouble(1,Double.NaN);
            if(!Double.isFinite(width)||!Double.isFinite(height)||width<=0d||height<=0d) continue;
            HtcM10HierarchyTransform.World world=HtcM10HierarchyTransform.resolve(scene,control,frames);
            HtcM10HierarchyTransform.Point a=world.map((float)-width/2f,(float)-height/2f,0f);
            HtcM10HierarchyTransform.Point b=world.map((float)width/2f,(float)-height/2f,0f);
            HtcM10HierarchyTransform.Point c=world.map((float)width/2f,(float)height/2f,0f);
            HtcM10HierarchyTransform.Point d=world.map((float)-width/2f,(float)height/2f,0f);
            return new float[]{
                    Math.min(Math.min(a.x,b.x),Math.min(c.x,d.x)),
                    Math.min(Math.min(a.y,b.y),Math.min(c.y,d.y)),
                    Math.max(Math.max(a.x,b.x),Math.max(c.x,d.x)),
                    Math.max(Math.max(a.y,b.y),Math.max(c.y,d.y))
            };
        }
        return null;
    }

    static void mergeFrameOverrides(Map<String,HtcM10ControlFrame> target,
            Map<String,HtcM10ControlFrame> overrides) {
        if(target==null) throw new IllegalArgumentException("target frame map is required");
        if(overrides!=null) target.putAll(overrides);
    }

    private static Float digitFrameForControl(HtcM10SceneAssetLoader.Scene scene,
            HtcM10SceneAssetLoader.Control control,Map<String,Float> frames) {
        String timeline=digitTimelineForControl(scene,control,frames);
        return timeline==null?null:frames.get(timeline);
    }

    /** Resolves a flattened sprite to its enclosing first/second tile timeline by source range. */
    static String digitTimelineForControl(HtcM10SceneAssetLoader.Scene scene,
            HtcM10SceneAssetLoader.Control control,Map<String,Float> frames) {
        if(frames==null||frames.isEmpty()) return null;
        // Use exactly the same ownership precedence as
        // HtcM10HierarchyTransform.recoveredChain(): in this export the
        // reverse child_offsets edge is authoritative, while parent_offset
        // can resolve to a stale container. If this walk follows the stale
        // pointer, the sprite misses its live DigitControl timeline and
        // inherits frame zero (whose opacity is commonly zero).
        // Weather nodes share broad source-offset ranges with flattened
        // digit sprites in the M10 export. Never let the range fallback below
        // reinterpret a weather label, panel, or weather-branch descendant as
        // a digit tile. Keep the check name/ancestry based so unrelated digit
        // controls later in the source stream still retain their fallback.
        if(control.name.startsWith("Clock_weather_type")
                ||control.name.startsWith("textlabel.weatherclock_")
                ||control.name.startsWith("clock_weather_panel")) return null;
        HtcM10SceneAssetLoader.Control ancestor=control;
        int guard=0;
        while(ancestor!=null&&guard++<=scene.controls.size()) {
            if(ancestor.name.startsWith("Clock_weather_type")) return null;
            HtcM10SceneAssetLoader.Control parent=
                    HtcM10HierarchyTransform.inferredParent(scene,ancestor);
            if(parent==null&&ancestor.parentOffset!=null)
                parent=scene.controlAtOffset(ancestor.parentOffset);
            if(parent==null) break;
            if(frames.containsKey(parent.offset)) return parent.offset;
            ancestor=parent;
        }
        long target=offset(control.offset), layerStart=-1L, groupEnd=Long.MAX_VALUE;
        for(HtcM10SceneAssetLoader.Control c:scene.controls) {
            if(c.name.startsWith("Clock_weather_type")&&offset(c.offset)>target)
                groupEnd=Math.min(groupEnd,offset(c.offset));
        }
        HtcM10SceneAssetLoader.Control minuteEnd=scene.timeline("timeline.flip_ho");
        if(minuteEnd!=null&&target<offset(minuteEnd.offset)) groupEnd=Math.min(groupEnd,offset(minuteEnd.offset));
        HtcM10SceneAssetLoader.Control hourRoot=scene.timeline("timeline.flip_ho");
        String expectedSuffix=hourRoot!=null&&target>=offset(hourRoot.offset)?"_ho":"_minu";
        for(HtcM10SceneAssetLoader.Control c:scene.controls) {
            String n=c.name;
            if(!n.matches("timeline\\.(bottom_[01]|top_[01])"+expectedSuffix)) continue;
            long at=offset(c.offset);
            if(at<=target&&at>layerStart){layerStart=at;}
        }
        if(layerStart<0||target>=groupEnd) return null;
        long nextLayer=Long.MAX_VALUE;
        for(HtcM10SceneAssetLoader.Control c:scene.controls) {
            String n=c.name;
            if(n.matches("timeline\\.(bottom_[01]|top_[01])"+expectedSuffix)) {
                long at=offset(c.offset); if(at>layerStart) nextLayer=Math.min(nextLayer,at);
            }
        }
        long end=Math.min(nextLayer,groupEnd);
        String best=null; long bestOffset=-1;
        for(String key:frames.keySet()) {
            long at=offset(key);
            if(at>layerStart&&at<=target&&at<end&&at>bestOffset){best=key;bestOffset=at;}
        }
        return best;
    }
    private static long offset(String value) {
        try{return Long.decode(value);}catch(Exception ignored){return Long.MAX_VALUE;}
    }

    private static final class DrawableLabel {
        final HtcM10SceneAssetLoader.Control control;
        final String text;
        final HtcM10RenderTransform transform;
        final int sourceOrder;
        DrawableLabel(HtcM10SceneAssetLoader.Control control,String text,
                      HtcM10RenderTransform transform,int sourceOrder) {
            this.control=control; this.text=text; this.transform=transform; this.sourceOrder=sourceOrder;
        }
    }
}
