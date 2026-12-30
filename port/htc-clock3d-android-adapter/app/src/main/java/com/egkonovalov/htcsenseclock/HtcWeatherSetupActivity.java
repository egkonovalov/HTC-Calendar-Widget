package com.egkonovalov.htcsenseclock;

import android.Manifest;
import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;

/** One-time location permission entry point for the New Desire weather data source. */
public final class HtcWeatherSetupActivity extends Activity {
    private static final int REQUEST_LOCATION=71;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if(checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED
                ||checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED) {
            refreshWidgets(); finish(); return;
        }
        requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_FINE_LOCATION},REQUEST_LOCATION);
    }
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(requestCode,permissions,results);
        refreshWidgets();
        finish();
    }
    private void refreshWidgets() {
        int[] ids=AppWidgetManager.getInstance(this).getAppWidgetIds(
                new ComponentName(this,HtcSenseClockWidgetProvider.class));
        Intent update=new Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
        update.setComponent(new ComponentName(this,HtcSenseClockWidgetProvider.class));
        update.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS,ids);
        sendBroadcast(update);
    }
}
