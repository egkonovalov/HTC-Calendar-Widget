package com.egkonovalov.htcsenseclock;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * First Android Canvas bridge for recovered M10 text controls.
 *
 * Projection scale, origin, text size, and color are caller-owned because the
 * original M10 viewport and HTC font/material pipeline have not yet been
 * conclusively recovered. It deliberately renders no guessed textures,
 * rotations, perspective, or native Fusion FX effects.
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
            HtcM10ControlFrame frame=frameByControl == null ? null : frameByControl.get(control.name);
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
