package com.htc.calendarwidget;
import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.os.Bundle;
import android.content.pm.PackageManager;
public class EventPermissionActivity extends Activity {
 @Override protected void onCreate(Bundle state){super.onCreate(state);if(checkSelfPermission(android.Manifest.permission.READ_CALENDAR)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.READ_CALENDAR},41);}else{refresh();finish();}}
 @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults){super.onRequestPermissionsResult(requestCode,permissions,grantResults);if(requestCode==41&&grantResults.length>0&&grantResults[0]==PackageManager.PERMISSION_GRANTED)refresh();finish();}
 private void refresh(){AppWidgetManager m=AppWidgetManager.getInstance(this);int[] ids=m.getAppWidgetIds(new ComponentName(this,CalendarWidgetProvider.class));new CalendarWidgetProvider().onUpdate(this,m,ids);}
}