# Supplemental HTC Calendar resource APK (v4.1.2220413258)

## Source examined

User-supplied file: `com.htc.calendar-v417372374.apk`

Manifest metadata:
- Package: `com.htc.calendar`
- Version code: `417372374`
- Version name: `4.1.2220413258.487267.464590`
- APK size: approximately 1.1 MB
- Archive contents: 163 entries

## What is useful for the port

This APK contains a second set of HTC Calendar Android resources that can be used as a supporting reference for widget structure and event presentation:

- `res/layout/appwidget.xml`: agenda-style widget root; vertical layout with day-of-week and date text views and an event `ListView`.
- `res/layout/appwidget_day.xml`: individual day header/row layout.
- `res/xml/appwidget_info.xml`: widget provider sizing, resize mode, initial layout and preview declarations.
- `res/layout/widget_item.xml`: event row with an image/indicator and up to three text lines.
- `res/layout/widget_all_day_item.xml`: all-day event row.
- `res/layout/month_activity.xml`: month view activity structure; includes `title_21`, HTC `WeekBar.MonthWeekBar`, and a `ViewSwitcher`.
- `res/layout/month_bubble.xml`: month-view event bubble with table rows and text fields.
- `res/drawable-hdpi/calendar_daybase_today.jpg` (72x64): current-day background asset.
- `res/drawable-hdpi/calendar_indicator_gray.png` and `calendar_indicator_today.png` (18x18): calendar indicators.
- `res/drawable-hdpi/icon_tab_month.png` (42x42): month-tab icon.
- `res/drawable-hdpi/google_calendar_widget_preview.png` (128x262): preview image; this is a Google Calendar preview, not an HTC month-widget skin.

## Extracted visual candidate bundle

The following image resources were extracted byte-for-byte into `research/v417-calendar-resource-candidates.zip` on branch `feature/true-htc-original-port`. The ZIP contains a `MANIFEST.json` with APK paths, dimensions, byte sizes and SHA-256 hashes.

- `calendar_daybase_today.jpg` (72x64)
- `calendar_event_color_cover.r.9.png` (14x13)
- `calendar_indicator_gray.png` (18x18)
- `calendar_indicator_today.png` (18x18)
- `calendar_meeting_conflict.r.9.png` (58x44)
- `icon_indicator_birthday_light.png` (28x28)
- `icon_indicator_reminder.png` (28x28)
- `icon_indicator_tentative.png` (28x28)
- `icon_indicator_marked_items.png` (28x28)
- `icon_launcher_calendar.png` (72x72)
- `icon_tab_month.png` (42x42)

These are candidate visual assets for current-day, event and calendar UI roles. Their inclusion in the bundle does **not** establish that they are byte-identical to, or semantically interchangeable with, the missing M10 textures. In particular, the launcher icon is not confirmed as the original tear-off calendar badge.

## Important limitations

The supplied APK has no `classes.dex`, no `lib/` native libraries and no `assets/` directory. It therefore contributes resource/layout evidence, but not executable HTC Calendar or Fusion implementation code.

The `appwidget.xml` layout is an agenda/list widget, not the original 3D/Fusion month widget being ported. The month activity and bubble layouts are useful supporting references, but they do not replace the original M10/R10 scene renderer or the missing Sense/Fusion textures.

No assets from this APK should be substituted blindly for unresolved M10 texture references. Each candidate must be matched by resource identity and visual role first.

## Porting decision

Keep this APK as a secondary resource reference. Use its event-row, day-header, month-view hierarchy and current-day indicator as corroborating evidence when implementing compatibility behavior. Continue treating the original `htccalendarwidgets3d.apk` M10/R10 scenes and Fusion runtime as the source of truth for the original month widget.
