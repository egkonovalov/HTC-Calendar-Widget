package com.egkonovalov.htcsenseclock;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;

import java.io.IOException;
import java.util.Collections;
import java.util.Map;

import org.json.JSONException;

/** M10 v2 animated condition-scene renderer fitted to the recovered 480x480 v14 container. */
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
        Bitmap bitmap=Bitmap.createBitmap(SCENE_SIZE,SCENE_SIZE,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bitmap);
        HtcM10CanvasRenderer.Style sceneStyle=new HtcM10CanvasRenderer.Style(
                1f,0f,0f,12f,0xffffffff,android.graphics.Typeface.DEFAULT);
        HtcM10TextureRenderer.draw(canvas,textures,conditionScene,sceneStyle,
                conditionFrames==null?Collections.emptyMap():conditionFrames,null);
        return bitmap;
    }

    /**
     * Draws the original M10 v2 animated condition scene into the v14 FxSceneContainer quad.
     * The container's recovered Dimensions value is 480 scene units; its full
     * parent transform (position, pivot, scale and ancestors) is applied.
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
        float[] source={0,0,SCENE_SIZE,0,SCENE_SIZE,SCENE_SIZE,0,SCENE_SIZE};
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
            canvas.clipRect(0,0,SCENE_SIZE,SCENE_SIZE);
            int layer=world.opacity<0.999f
                    ?canvas.saveLayerAlpha(0,0,SCENE_SIZE,SCENE_SIZE,
                            Math.round(world.opacity*255f))
                    :canvas.save();
            try {
                HtcM10CanvasRenderer.Style childStyle=new HtcM10CanvasRenderer.Style(
                        1f,0f,0f,12f,0xffffffff,android.graphics.Typeface.DEFAULT);
                HtcM10TextureRenderer.draw(canvas,textures,conditionScene,childStyle,
                        conditionFrames==null?Collections.emptyMap():conditionFrames,null);
            } finally { canvas.restoreToCount(layer); }
        } finally { canvas.restoreToCount(save); }
    }
}
