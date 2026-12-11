package com.htc.calendarwidget;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.content.pm.PackageManager;

public class EventPermissionActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (checkSelfPermission(android.Manifest.permission.READ_CALENDAR)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.READ_CALENDAR}, 41);
        } else {
            refreshAllWidgets();
            openCalendar();
            finish();
        }
    }

    @Override public void onRequestPermissionsResult(
            int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 41 && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            refreshAllWidgets();
            openCalendar();
        }
        finish();
    }

    private void openCalendar() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("content://com.android.calendar/time/" + System.currentTimeMillis())));
        } catch (Exception ignored) {
            try {
                startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR));
            } catch (Exception ignoredAgain) {
                // A calendar app is not installed; the widget remains usable.
            }
        }
    }

    private void refreshAllWidgets() {
        AppWidgetManager manager = AppWidgetManager.getInstance(this);
        int[] monthIds = manager.getAppWidgetIds(
                new ComponentName(this, CalendarWidgetProvider.class));
        new CalendarWidgetProvider().onUpdate(this, manager, monthIds);

        int[] agendaIds = manager.getAppWidgetIds(
                new ComponentName(this, AgendaListWidgetProvider.class));
        new AgendaListWidgetProvider().onUpdate(this, manager, agendaIds);

        int[] compactIds = manager.getAppWidgetIds(
                new ComponentName(this, AgendaWidgetProvider.class));
        new AgendaWidgetProvider().onUpdate(this, manager, compactIds);
    }
}
