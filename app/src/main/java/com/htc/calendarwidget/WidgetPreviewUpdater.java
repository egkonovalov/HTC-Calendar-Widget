package com.htc.calendarwidget;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.os.Build;
import android.widget.RemoteViews;

/**
 * Publishes live, date-aware previews to Android 15+ widget pickers.
 * This is called from EventPermissionActivity while the app is foregrounded.
 */
public final class WidgetPreviewUpdater {
    private WidgetPreviewUpdater() { }

    public static void update(Context context) {
        if (Build.VERSION.SDK_INT < 35) return;
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        publish(manager, new ComponentName(context, ClassicCalendarWidgetProvider.class),
                new ClassicCalendarWidgetProvider().createPickerPreview(context));
        publish(manager, new ComponentName(context, CalendarWidgetProvider.class),
                new CalendarWidgetProvider().createPickerPreview(context));
        publish(manager, new ComponentName(context, TodayEventsWidgetProvider.class),
                new TodayEventsWidgetProvider().createPickerPreview(context));
    }

    private static void publish(AppWidgetManager manager, ComponentName provider, RemoteViews preview) {
        try {
            manager.setWidgetPreview(provider,
                    AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN, preview);
        } catch (IllegalStateException | SecurityException ignored) {
            // The system may reject preview updates when the app is not foregrounded
            // or when the platform's preview update rate limit has been reached.
        }
    }
}
