package com.htc.calendarwidget;
import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.content.pm.PackageManager;
public class EventPermissionActivity extends Activity {
 public static final String EXTRA_DATE_MILLIS="selected_date_millis";
 @Override protected void onCreate(Bundle state){super.onCreate(state);if(checkSelfPermission(android.Manifest.permission.READ_CALENDAR)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.READ_CALENDAR},41);}else{refresh();openCalendar();finish();}}
 @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults){super.onRequestPermissionsResult(requestCode,permissions,grantResults);if(requestCode==41&&grantResults.length>0&&grantResults[0]==PackageManager.PERMISSION_GRANTED){refresh();openCalendar();}finish();}
 private void openCalendar(){try{long selected=getIntent().getLongExtra(EXTRA_DATE_MILLIS,System.currentTimeMillis());startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("content://com.android.calendar/time/"+selected)));}catch(Exception ignored){}}
 private void refresh(){WidgetPreviewUpdater.update(this);AppWidgetManager m=AppWidgetManager.getInstance(this);int[] ids=m.getAppWidgetIds(new ComponentName(this,CalendarWidgetProvider.class));new CalendarWidgetProvider().onUpdate(this,m,ids);int[] classic=m.getAppWidgetIds(new ComponentName(this,ClassicCalendarWidgetProvider.class));new ClassicCalendarWidgetProvider().onUpdate(this,m,classic);int[] today=m.getAppWidgetIds(new ComponentName(this,TodayEventsWidgetProvider.class));new TodayEventsWidgetProvider().onUpdate(this,m,today);}
}