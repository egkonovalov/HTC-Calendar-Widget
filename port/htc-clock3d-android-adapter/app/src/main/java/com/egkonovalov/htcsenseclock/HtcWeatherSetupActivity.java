package com.egkonovalov.htcsenseclock;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Bundle;

/** One-time location permission entry point for the New Desire weather data source. */
public final class HtcWeatherSetupActivity extends Activity {
    private static final int REQUEST_LOCATION=71;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if(checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED
                ||checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED) {
            finish(); return;
        }
        requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_FINE_LOCATION},REQUEST_LOCATION);
    }
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(requestCode,permissions,results);
        finish();
    }
}
