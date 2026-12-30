package com.egkonovalov.htcsenseclock;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/** Main-looper scheduler for M10 frame playback while the widget host process is alive. */
public final class AndroidHandlerScheduler implements HtcM10TimelineExecutor.Scheduler {
    private final Handler handler;
    public AndroidHandlerScheduler() { this(new Handler(Looper.getMainLooper())); }
    AndroidHandlerScheduler(Handler handler) {
        if (handler == null) throw new IllegalArgumentException("handler is required");
        this.handler=handler;
    }
    @Override public long nowMillis() { return SystemClock.uptimeMillis(); }
    @Override public void postDelayed(Runnable task,long delayMillis) {
        handler.postDelayed(task,Math.max(0L,delayMillis));
    }
    @Override public void remove(Runnable task) { handler.removeCallbacks(task); }
}
