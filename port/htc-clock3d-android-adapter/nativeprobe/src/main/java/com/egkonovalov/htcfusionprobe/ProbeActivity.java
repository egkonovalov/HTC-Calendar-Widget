package com.egkonovalov.htcfusionprobe;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.widget.ScrollView;
import android.widget.TextView;

public class ProbeActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        TextView view = new TextView(this);
        view.setTextSize(15);
        view.setPadding(24, 24, 24, 24);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(view);
        setContentView(scroll);

        StringBuilder out = new StringBuilder();
        out.append("HTC Fusion FX native compatibility probe\n\n");
        out.append("Android: ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        out.append("64-bit process: ").append(Process.is64Bit()).append("\n");
        out.append("Supported ABIs: ");
        for (String abi : Build.SUPPORTED_ABIS) out.append(abi).append(" ");
        out.append("\n\nLoading original HTC libmode10fx.so...\n");
        try {
            System.loadLibrary("mode10fx");
            out.append("RESULT: LOAD SUCCESS\n");
            out.append("The main Fusion FX library and its dynamic dependencies loaded.");
        } catch (Throwable error) {
            out.append("RESULT: LOAD FAILED\n");
            out.append(error.getClass().getName()).append(": ").append(error.getMessage()).append("\n\n");
            for (StackTraceElement line : error.getStackTrace()) out.append(line).append("\n");
        }
        view.setText(out.toString());
    }
}
