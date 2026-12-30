package com.htc.calendarwidget;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.database.Cursor;
import android.os.Bundle;
import android.provider.CalendarContract;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Native calendar chooser replacing the original HTC multi-calendar selector. */
public final class ManageCalendarsActivity extends Activity {
    private final List<Long> ids = new ArrayList<>();
    private final List<String> labels = new ArrayList<>();
    private final Set<String> selected = new HashSet<>();
    private boolean selectionWasConfigured;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (checkSelfPermission(android.Manifest.permission.READ_CALENDAR)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.READ_CALENDAR}, 71);
            return;
        }
        showCalendars();
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                                       int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 71 && grantResults.length > 0
                && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            showCalendars();
        } else {
            finish();
        }
    }

    private void showCalendars() {
        Set<String> stored = getSharedPreferences(AgendaWidgetRenderer.PREFS, MODE_PRIVATE)
                .getStringSet(AgendaWidgetRenderer.SELECTED_CALENDARS, null);
        selectionWasConfigured = stored != null;
        if (stored != null) {
            selected.addAll(stored);
            selected.remove("__none__");
        }

        String[] projection = {
                CalendarContract.Calendars._ID,
                CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
                CalendarContract.Calendars.ACCOUNT_NAME,
                CalendarContract.Calendars.VISIBLE
        };
        try (Cursor cursor = getContentResolver().query(
                CalendarContract.Calendars.CONTENT_URI, projection,
                CalendarContract.Calendars.VISIBLE + "=1", null,
                CalendarContract.Calendars.CALENDAR_DISPLAY_NAME + " ASC")) {
            if (cursor != null) {
                while (cursor.moveToNext()) {
                    long id = cursor.getLong(0);
                    String name = cursor.getString(1);
                    String account = cursor.getString(2);
                    ids.add(id);
                    labels.add((name == null || name.trim().isEmpty() ? "Календарь" : name)
                            + (account == null || account.trim().isEmpty() ? "" : " · " + account));
                    if (!selectionWasConfigured) selected.add(Long.toString(id));
                }
            }
        } catch (RuntimeException error) {
            Toast.makeText(this, "Не удалось прочитать список календарей", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        if (ids.isEmpty()) {
            Toast.makeText(this, "Нет доступных календарей", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        boolean[] checked = new boolean[ids.size()];
        for (int i = 0; i < ids.size(); i++) checked[i] = selected.contains(Long.toString(ids.get(i)));
        new AlertDialog.Builder(this)
                .setTitle("Показывать календари")
                .setMultiChoiceItems(labels.toArray(new String[0]), checked,
                        (dialog, which, isChecked) -> {
                            String id = Long.toString(ids.get(which));
                            if (isChecked) selected.add(id); else selected.remove(id);
                        })
                .setNeutralButton("Все", (dialog, which) -> {
                    getSharedPreferences(AgendaWidgetRenderer.PREFS, MODE_PRIVATE).edit()
                            .remove(AgendaWidgetRenderer.SELECTED_CALENDARS).apply();
                    clearEventDayCache();
                    refreshWidgets();
                    finish();
                })
                .setNegativeButton("Отмена", (dialog, which) -> finish())
                .setPositiveButton("Готово", (dialog, which) -> {
                    Set<String> saved = new HashSet<>(selected);
                    if (saved.size() == ids.size()) {
                        getSharedPreferences(AgendaWidgetRenderer.PREFS, MODE_PRIVATE).edit()
                                .remove(AgendaWidgetRenderer.SELECTED_CALENDARS).apply();
                    } else {
                        if (saved.isEmpty()) saved.add("__none__");
                        getSharedPreferences(AgendaWidgetRenderer.PREFS, MODE_PRIVATE).edit()
                                .putStringSet(AgendaWidgetRenderer.SELECTED_CALENDARS, saved).apply();
                    }
                    clearEventDayCache();
                    refreshWidgets();
                    finish();
                })
                .setOnCancelListener(dialog -> finish())
                .show();
    }


    private void clearEventDayCache() {
        android.content.SharedPreferences prefs =
                getSharedPreferences(AgendaWidgetRenderer.PREFS, MODE_PRIVATE);
        android.content.SharedPreferences.Editor editor = prefs.edit();
        for (String key : prefs.getAll().keySet()) {
            if (key.startsWith("event_days_")) editor.remove(key);
        }
        editor.apply();
    }

    private void refreshWidgets() {
        AppWidgetManager manager = AppWidgetManager.getInstance(this);
        refresh(manager, CalendarWidgetProvider.class);
        refresh(manager, AgendaListWidgetProvider.class);
        refresh(manager, AgendaWidgetProvider.class);
    }

    private void refresh(AppWidgetManager manager, Class<?> provider) {
        int[] widgetIds = manager.getAppWidgetIds(new ComponentName(this, provider));
        if (provider == CalendarWidgetProvider.class) {
            new CalendarWidgetProvider().onUpdate(this, manager, widgetIds);
        } else if (provider == AgendaListWidgetProvider.class) {
            new AgendaListWidgetProvider().onUpdate(this, manager, widgetIds);
        } else {
            new AgendaWidgetProvider().onUpdate(this, manager, widgetIds);
        }
    }
}
