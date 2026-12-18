package com.htc.calendarwidget;

import android.app.Activity;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;

/** Foreground CI harness for rendering the real widget RemoteViews tree. */
public final class WidgetRenderSmokeActivity extends Activity {
    private static final String TAG = "HtcRenderSmoke";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        TextView status = new TextView(this);
        status.setText("Rendering HTC calendar widget smoke preview…");
        setContentView(status);

        Thread worker = new Thread(() -> {
            try {
                WidgetRenderSmokeReceiver.renderSmoke(getApplicationContext());
                runOnUiThread(this::finish);
            } catch (Throwable error) {
                Log.e(TAG, "RENDER_SMOKE_FAILED", error);
                try {
                    WidgetRenderSmokeReceiver.writeStatus(getApplicationContext(),
                            "ERROR: " + error.getClass().getName() + ": " + error.getMessage());
                } catch (Throwable ignored) {
                    Log.e(TAG, "Unable to persist smoke failure", ignored);
                }
                runOnUiThread(() -> {
                    status.setText("Smoke failed: " + error);
                    status.postDelayed(this::finish, 5000);
                });
            }
        }, "htc-widget-render-smoke");
        worker.start();
    }
}
