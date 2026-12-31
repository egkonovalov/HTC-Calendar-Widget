package com.egkonovalov.htcsenseclock;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;

public final class HtcSenseClockWidgetProvider extends AppWidgetProvider {
    private static boolean tickRegistered;
    private static final BroadcastReceiver TICK_RECEIVER=new BroadcastReceiver() {
        @Override public void onReceive(Context context,Intent intent) {
            if (Intent.ACTION_TIME_TICK.equals(intent.getAction()))
                WidgetRenderer.onTimeTick(context.getApplicationContext());
        }
    };

    private static synchronized void ensureTickReceiver(Context context) {
        if (tickRegistered) return;
        IntentFilter filter=new IntentFilter(Intent.ACTION_TIME_TICK);
        context.getApplicationContext().registerReceiver(TICK_RECEIVER,filter,
                Context.RECEIVER_NOT_EXPORTED);
        tickRegistered=true;
    }

    /** Called by the original Sense4 app whenever its shared forecast cache changes. */
    public static void refreshFromSense4(Context context) {
        Context app=context.getApplicationContext();
        AppWidgetManager manager=AppWidgetManager.getInstance(app);
        int[] ids=manager.getAppWidgetIds(new android.content.ComponentName(app,HtcSenseClockWidgetProvider.class));
        if(ids.length==0)return;
        ensureTickReceiver(app);
        HtcClockTickReceiver.schedule(app);
        WidgetRenderer.updateAll(app,manager,ids);
    }

    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        ensureTickReceiver(context);
        HtcClockTickReceiver.schedule(context.getApplicationContext());
        WidgetRenderer.updateAll(context, manager, ids);
    }

    @Override public void onReceive(Context context,Intent intent) {
        super.onReceive(context,intent);
        String action=intent==null?null:intent.getAction();
        if (Intent.ACTION_DATE_CHANGED.equals(action)) {
            ensureTickReceiver(context);
            WidgetRenderer.onDateChanged(context.getApplicationContext());
        } else if (Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) {
            int[] ids=AppWidgetManager.getInstance(context).getAppWidgetIds(
                    new android.content.ComponentName(context,HtcSenseClockWidgetProvider.class));
            ensureTickReceiver(context);
            WidgetRenderer.updateAll(context,AppWidgetManager.getInstance(context),ids);
        }
    }

    @Override public void onDeleted(Context context,int[] appWidgetIds) {
        super.onDeleted(context,appWidgetIds);
        if(appWidgetIds!=null) for(int id:appWidgetIds) WidgetRenderer.remove(id);
    }

    @Override public void onDisabled(Context context) {
        super.onDisabled(context);
        WidgetRenderer.removeAll();
        HtcClockTickReceiver.cancel(context.getApplicationContext());
        synchronized (HtcSenseClockWidgetProvider.class) {
            if (tickRegistered) {
                try { context.getApplicationContext().unregisterReceiver(TICK_RECEIVER); }
                catch (IllegalArgumentException ignored) {}
                tickRegistered=false;
            }
        }
    }
}
