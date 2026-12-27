# Original HTC Calendar — verified DEX/smali behavior

Source: `original/htccalendarwidgets3d.apk`
Package: `com.htc.htccalendarwidgets`
Version: `3.0.2118332464.140764`
Extraction: apktool `d -r` (resource decoding disabled because the APK references the HTC vendor framework; DEX/smali and manifest are still decoded).
CI artifact: `original-htc-calendar-decoded-code`, workflow run 52107599018.

## Original classes recovered

The source APK decodes to 91 smali classes in the original package, including the actual implementations (not launcher previews):
- `MonthViewWidget` and its 13 nested/helper classes.
- `AgendaListWidget` and its handlers/adapters.
- `AgendaWidget` and its handlers.
- `EventLoader`, `Event`, `AgendaEvent`, `EventGeometry`.
- `FxAgendaAdapter`, `FxAgendaByDayAdapter`, `FxTodayAdapter`.
- `CalendarConstants`, `LunarUtils`, calendar-selection UI/adapters.

## Month widget behavior confirmed from original bytecode

1. `MonthViewWidget.createMonth()` constructs exactly 42 cells in six rows and seven columns using HTC's hidden `android.util.DayOfMonthCursor`.
2. It supplies `mStartDay` to that cursor. `mStartDay` is read from `Settings.System["calendar_start_weekday"]`; the original default is `-1` (not a hard-coded Sunday or Monday).
3. Each cell stores a `GridItemClickListener` with its original cell index, day number, and current-month flag.
4. Date selection is calculated against the centre entry of a three-month list: `monthDay = row * 7 + column - offset + 1`. The selected date therefore follows the displayed month window rather than the device's current month.
5. Month navigation is a three-slot Fusion list with separate portrait/landscape collections and list-view callbacks. A simple month title change is not the original interaction.
6. The month scene uses asynchronous event-day loading through `EventLoader`; the original marker model is a day-level boolean array.

The compatibility port already has the 42-cell grid, system setting lookup, centre-month selection, independent date hit targets, and a three-slot month transition. It uses public `java.time`/Calendar APIs in place of the hidden DayOfMonthCursor and proprietary Fusion host.

## Agenda list behavior confirmed

1. `AgendaListWidget.renewCursor()` starts at the current local Julian day and queries a 60-day window through legacy `Calendar.Instances.CONTENT_BY_DAY_URI`.
2. It applies the selected-calendar filter (one calendar ID, all selected calendars, or `selected=1`) and sorts by `startDay ASC, begin ASC, title ASC`.
3. Its event projection includes title, location, all-day flag, event color, recurrence rule, begin/end timestamps, event ID, start/end Julian days, start/end minute, and HTC/Facebook source/avatar metadata.
4. The row builder keeps event identity and change detection, not just a title/time pair.
5. Date formatting honors the user's 12/24-hour setting. All-day events display the localized all-day label. Multi-day events use a date-range label unless the event is a regular recurring meeting.

The current compatibility agenda uses modern `CalendarContract.Instances.CONTENT_URI`, which is the correct public-API replacement, but it currently omits original selected-calendar filtering, event identity/change tracking, recurrence-aware multi-day formatting, and source/avatar metadata. These are concrete remaining port tasks, not unknowns.

## Compact agenda behavior confirmed

The original `AgendaWidget` is a separate 4×1 scene with its own date/countdown formatting and UI reset logic. It must not be treated as merely a smaller rendering of the 4×4 agenda list. The compatibility provider exists, but exact original countdown/date wording and the original scene's layout states still need porting.

## Calendar provider compatibility boundary

The original manifest declares READ_CALENDAR and WRITE_CALENDAR and uses the legacy HTC Rosie/Fusion widget receiver/host. The modern app must request runtime READ_CALENDAR permission and use `CalendarContract`; it must not attempt to register or invoke missing Rosie/Fusion classes on Android 9–16.

## Immediate implementation order

1. Preserve and test the verified month-grid date math and week-start behavior.
2. Add original calendar-selection persistence/filtering to the two agenda widgets.
3. Expand event records to retain calendar ID, event ID, start/end Julian days, all-day, recurrence, and event color; apply original multi-day and 12/24-hour formatting.
4. Bring the compact 4×1 date/countdown behavior into parity with `AgendaWidget`.
5. Continue replacing Fusion presentation with RemoteViews while using only verified original artwork and M10/R10 properties. Do not call the compatibility port a completed pixel-identical Sense port until the missing external HTC framework textures/runtime effects are resolved.
