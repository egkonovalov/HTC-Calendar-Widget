package com.htc.calendarwidget;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.content.pm.PackageManager;
import android.content.ContentUris;
import android.provider.CalendarContract;

/** Permission gate and event deep-link handler for agenda rows. */
public class EventPermissionActivity extends Activity {
    public static final String EXTRA_EVENT_ID = "com.htc.calendarwidget.EVENT_ID";
    public static final String EXTRA_EVENT_BEGIN = "com.htc.calendarwidget.EVENT_BEGIN";
    public static final String EXTRA_CALENDAR_ID = "com.htc.calendarwidget.CALENDAR_ID";
    private static final int REQUEST_READ_CALENDAR = 41;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (checkSelfPermission(android.Manifest.permission.READ_CALENDAR)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.READ_CALENDAR},
                    REQUEST_READ_CALENDAR);
        } else {
            openRequestedDestination();
        }
    }

    @Override public void onRequestPermissionsResult(
            int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_READ_CALENDAR && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            openRequestedDestination();
        } else {
            finish();
        }
    }

    private void openRequestedDestination() {
        Intent request = getIntent();
        long eventId = request.getLongExtra(EXTRA_EVENT_ID, -1L);
        long beginMillis = request.getLongExtra(EXTRA_EVENT_BEGIN, System.currentTimeMillis());
        if (eventId >= 0L) {
            // Persist the exact instance identity so the compact 4x1 widget
            // follows the user's selection from the 4x4 agenda list.
            getSharedPreferences(AgendaWidgetRenderer.PREFS, MODE_PRIVATE).edit()
                    .putLong(AgendaWidgetRenderer.SELECTED_EVENT_ID, eventId)
                    .putLong(AgendaWidgetRenderer.SELECTED_EVENT_BEGIN, beginMillis)
                    .putLong(AgendaWidgetRenderer.SELECTED_EVENT_CALENDAR_ID,
                            request.getLongExtra(EXTRA_CALENDAR_ID, -1L))
                    .apply();
        }
        refreshAllWidgets();
        openCalendarDestination(eventId, beginMillis);
        finish();
    }

    private void openCalendarDestination(long eventId, long beginMillis) {
        if (eventId >= 0L) {
            try {
                Intent event = new Intent(Intent.ACTION_VIEW,
                        ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId));
                event.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(event);
                return;
            } catch (Exception ignored) {
                // Some OEM calendar apps do not expose the standard event URI.
            }
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse(CalendarDayUris.calendarTime(beginMillis))));
        } catch (Exception ignored) {
            try {
                startActivity(new Intent(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_APP_CALENDAR));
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
