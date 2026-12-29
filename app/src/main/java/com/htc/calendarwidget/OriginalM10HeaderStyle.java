package com.htc.calendarwidget;

import android.content.Context;
import android.graphics.Color;
import android.util.TypedValue;
import android.widget.RemoteViews;

/** Applies typography from the typed original M10 header control. */
final class OriginalM10HeaderStyle {
    private static final String CONTROL = "textlabel.common_header_left";
    private static final float DEFAULT_SIZE_SP = 18f;
    private static final int DEFAULT_COLOR = Color.WHITE;

    private OriginalM10HeaderStyle() {}

    static void apply(Context context, RemoteViews views, int viewId) {
        float sizeSp = DEFAULT_SIZE_SP;
        int color = DEFAULT_COLOR;
        OriginalM10SceneModel model = OriginalM10SceneModel.load(context);
        if (model != null) {
            for (OriginalM10SceneModel.SceneControl control : model.getHeaderControls()) {
                if (!CONTROL.equals(control.name)) continue;
                // M10 font sizes are expressed in the 513px source scene.
                // The widget host renders that scene at roughly 360dp wide.
                sizeSp = control.fontSize >= 8 && control.fontSize <= 48
                        ? control.fontSize * (360f / 513f) : DEFAULT_SIZE_SP;
                color = model.headerTextColor(CONTROL, DEFAULT_COLOR);
                break;
            }
        }
        views.setTextViewTextSize(viewId, TypedValue.COMPLEX_UNIT_SP, sizeSp);
        views.setTextColor(viewId, color);
    }
}
