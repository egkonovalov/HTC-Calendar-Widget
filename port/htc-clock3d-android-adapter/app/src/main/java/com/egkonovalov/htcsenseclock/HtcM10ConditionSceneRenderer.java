package com.egkonovalov.htcsenseclock;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;

import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.json.JSONException;

/** Same-release M10 v14 static weather icon renderer fitted to the clock's 480-unit container. */
public final class HtcM10ConditionSceneRenderer {
    private static final int SCENE_SIZE=480;
    private HtcM10ConditionSceneRenderer() {}

    public static Bitmap render(AssetManager assets,HtcM10SceneAssetLoader.Scene conditionScene)
            throws IOException,JSONException {
        return render(assets,conditionScene,Collections.emptyMap());
    }

    public static Bitmap render(AssetManager assets,HtcM10SceneAssetLoader.Scene conditionScene,
            Map<String,HtcM10ControlFrame> conditionFrames) throws IOException,JSONException {
        if(assets==null) throw new IllegalArgumentException("assets are required");
        return render(HtcM10TextureAssetLoader.open(assets),conditionScene,conditionFrames);
    }

    public static Bitmap render(HtcM10TextureAssetLoader textures,
            HtcM10SceneAssetLoader.Scene conditionScene,
            Map<String,HtcM10ControlFrame> conditionFrames) throws IOException,JSONException {
        if(textures==null||conditionScene==null)
            throw new IllegalArgumentException("texture loader and condition scene are required");
        int size=sceneSize(conditionScene);
        Bitmap bitmap=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bitmap);
        HtcM10CanvasRenderer.Style sceneStyle=new HtcM10CanvasRenderer.Style(
                1f,0f,0f,12f,0xffffffff,android.graphics.Typeface.DEFAULT);
        HtcM10TextureRenderer.draw(canvas,textures,conditionScene,sceneStyle,
                conditionFrames==null?staticFrameOverrides(conditionScene,30f):conditionFrames,null);
        return bitmap;
    }

    /** Evaluate all animated controls at a stable loaded-icon frame. */
    public static Map<String,HtcM10ControlFrame> staticFrameOverrides(
            HtcM10SceneAssetLoader.Scene scene,float frame) {
        Map<String,HtcM10ControlFrame> result=new LinkedHashMap<>();
        if(scene==null)return result;
        for(HtcM10SceneAssetLoader.Control control:scene.controls) {
            HtcM10ControlFrame sampled=frameForControl(control,frame);
            if(sampled!=null)result.put(control.offset,sampled);
        }
        return Collections.unmodifiableMap(result);
    }

    /** Evaluate one control without starting its timeline scheduler. */
    public static HtcM10ControlFrame frameForControl(
            HtcM10SceneAssetLoader.Scene scene,String controlName,float frame) {
        if(scene==null||controlName==null)return null;
        return frameForControl(scene.control(controlName),frame);
    }

    private static HtcM10ControlFrame frameForControl(
            HtcM10SceneAssetLoader.Control control,float frame) {
        if(control==null)return null;
        Map<String,FusionFxTimeMapFunction> easing=new LinkedHashMap<>();
        for(Map.Entry<String,HtcM10SceneAssetLoader.Property> entry:control.properties.entrySet())
            if(entry.getValue().isAnimated())
                easing.put(entry.getKey(),FusionFxTimeMapFunction.LINEAR);
        if(easing.isEmpty())return null;
        try { return HtcM10ControlFrame.evaluate(control,frame,easing); }
        catch(IllegalArgumentException incompleteTrack) { return null; }
    }

    /** Read the scene's little-endian Dimensions word; old 480-unit scenes use the fallback. */
    static int sceneSize(HtcM10SceneAssetLoader.Scene scene) {
        if(scene==null)return SCENE_SIZE;
        for(HtcM10SceneAssetLoader.Control control:scene.controls) {
            HtcM10SceneAssetLoader.Property dimension=control.properties.get("Dimensions");
            if(dimension==null||dimension.rawHex==null)continue;
            String raw=dimension.rawHex;
            if(raw.length()<16)continue;
            try {
                int encoded=(int)Long.parseLong(raw.substring(raw.length()-8),16);
                int value=Integer.reverseBytes(encoded);
                if(value>0&&value<=SCENE_SIZE)return value;
            } catch(NumberFormatException ignored) { }
        }
        return SCENE_SIZE;
    }

    /**
     * Draws a same-release weather icon scene into the original 480-unit FxSceneContainer.
     * Its source dimensions are read from the child M10 scene; the complete parent
     * transform (position, pivot, scale and ancestors) is applied to the 480-unit target.
     */
    public static void drawInto(Canvas canvas,AssetManager assets,
            HtcM10SceneAssetLoader.Scene parentScene,
            HtcM10SceneAssetLoader.Scene conditionScene,
            HtcM10CanvasRenderer.Style parentStyle,
            Map<String,HtcM10ControlFrame> parentFrames,
            Map<String,HtcM10ControlFrame> conditionFrames)
            throws IOException,JSONException {
        if(assets==null)return;
        drawInto(canvas,HtcM10TextureAssetLoader.open(assets),parentScene,conditionScene,
                parentStyle,parentFrames,conditionFrames);
    }

    public static void drawInto(Canvas canvas,HtcM10TextureAssetLoader textures,
            HtcM10SceneAssetLoader.Scene parentScene,
            HtcM10SceneAssetLoader.Scene conditionScene,
            HtcM10CanvasRenderer.Style parentStyle,
            Map<String,HtcM10ControlFrame> parentFrames,
            Map<String,HtcM10ControlFrame> conditionFrames)
            throws IOException,JSONException {
        if(canvas==null||textures==null||parentScene==null||conditionScene==null||parentStyle==null)
            return;
        HtcM10SceneAssetLoader.Control container=parentScene.control(
                "scenecontainer.forecast_weather_sta");
        if(container==null)return;
        HtcM10HierarchyTransform.World world=HtcM10HierarchyTransform.resolve(
                parentScene,container,parentFrames);
        if(!world.visible||world.opacity<=0f)return;
        int childSize=sceneSize(conditionScene);
        float[] source={0,0,childSize,0,childSize,childSize,0,childSize};
        float[] target=new float[8];
        float[][] corners={{0,0,0},{SCENE_SIZE,0,0},
                {SCENE_SIZE,SCENE_SIZE,0},{0,SCENE_SIZE,0}};
        for(int i=0;i<4;i++) {
            HtcM10HierarchyTransform.Point point=world.map(
                    corners[i][0],corners[i][1],corners[i][2]);
            target[i*2]=parentStyle.originX+point.x*parentStyle.pixelsPerM10Unit;
            target[i*2+1]=parentStyle.originY+point.y*parentStyle.pixelsPerM10Unit;
        }
        Matrix matrix=new Matrix();
        if(!matrix.setPolyToPoly(source,0,target,0,4))return;
        int save=canvas.save();
        try {
            canvas.concat(matrix);
            canvas.clipRect(0,0,childSize,childSize);
            int layer=world.opacity<0.999f
                    ?canvas.saveLayerAlpha(0,0,childSize,childSize,
                            Math.round(world.opacity*255f))
                    :canvas.save();
            try {
                HtcM10CanvasRenderer.Style childStyle=new HtcM10CanvasRenderer.Style(
                        1f,0f,0f,12f,0xffffffff,android.graphics.Typeface.DEFAULT);
                HtcM10TextureRenderer.draw(canvas,textures,conditionScene,childStyle,
                        conditionFrames==null?staticFrameOverrides(conditionScene,30f):conditionFrames,null);
            } finally { canvas.restoreToCount(layer); }
        } finally { canvas.restoreToCount(save); }
    }
}
