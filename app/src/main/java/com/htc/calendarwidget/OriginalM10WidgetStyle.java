package com.htc.calendarwidget;

import android.content.Context;
import android.graphics.Color;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.RemoteViews;

/** Applies decoded original M10 text-control geometry and typography to widget text views. */
final class OriginalM10WidgetStyle {
    private static final float TARGET_SCENE_WIDTH_DP = 360f;
    private static volatile OriginalM10SceneModel cachedModel;

    private OriginalM10WidgetStyle() { }

    static void apply(Context context, RemoteViews views, String scene, String controlName,
                      int viewId, float sourceSceneWidth, float fallbackSizeSp,
                      int fallbackColor) {
        OriginalM10SceneModel model = model(context);
        if (model == null) {
            views.setTextViewTextSize(viewId, TypedValue.COMPLEX_UNIT_SP, fallbackSizeSp);
            views.setTextColor(viewId, fallbackColor);
            return;
        }
        OriginalM10SceneModel.SceneControl control =
                model.findSceneControl(scene, controlName);
        if (control == null) {
            views.setTextViewTextSize(viewId, TypedValue.COMPLEX_UNIT_SP, fallbackSizeSp);
            views.setTextColor(viewId, fallbackColor);
            return;
        }

        float scale = TARGET_SCENE_WIDTH_DP / sourceSceneWidth;
        float textSize = control.fontSize > 0
                ? control.fontSize * scale : fallbackSizeSp;
        views.setTextViewTextSize(viewId, TypedValue.COMPLEX_UNIT_SP, textSize);

        int color = control.fontColor == null ? fallbackColor : toColor(control.fontColor);
        if (control.opacity < 1f) {
            int alpha = Math.max(0, Math.min(255,
                    Math.round(Color.alpha(color) * control.opacity)));
            color = (color & 0x00FFFFFF) | (alpha << 24);
        }
        views.setTextColor(viewId, color);
        if (!control.visible || control.opacity <= 0f) {
            views.setViewVisibility(viewId, View.GONE);
            return;
        }
        views.setViewVisibility(viewId, View.VISIBLE);

        if ("center".equalsIgnoreCase(control.horizontalAlignment)) {
            views.setInt(viewId, "setGravity", Gravity.CENTER_HORIZONTAL);
        } else if ("right".equalsIgnoreCase(control.horizontalAlignment)) {
            views.setInt(viewId, "setGravity", Gravity.RIGHT);
        } else if ("left".equalsIgnoreCase(control.horizontalAlignment)) {
            views.setInt(viewId, "setGravity", Gravity.LEFT);
        }
    }

    private static OriginalM10SceneModel model(Context context) {
        OriginalM10SceneModel value = cachedModel;
        if (value != null) return value;
        synchronized (OriginalM10WidgetStyle.class) {
            value = cachedModel;
            if (value == null) {
                value = OriginalM10SceneModel.load(context.getApplicationContext());
                cachedModel = value;
            }
        }
        return value;
    }

    private static int toColor(float[] rgba) {
        int red = channel(rgba[0]);
        int green = channel(rgba[1]);
        int blue = channel(rgba[2]);
        int alpha = channel(rgba[3]);
        return Color.argb(alpha, red, green, blue);
    }

    private static int channel(float value) {
        float normalized = value > 1f ? value / 255f : value;
        return Math.max(0, Math.min(255, Math.round(normalized * 255f)));
    }
}
