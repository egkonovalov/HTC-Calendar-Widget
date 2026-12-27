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

The compatibility agenda now uses modern `CalendarContract.Instances.CONTENT_URI`, selected-calendar filtering, original sort order, and retains event ID, calendar ID, start/end Julian days, all-day state and color. The original HTC/Facebook source/avatar fields and full row change-tracking behavior are not yet represented. `CalendarContract.Instances` expands recurring instances; recurrence-aware display still needs device verification.

## Compact agenda behavior confirmed

The original `AgendaWidget` is a separate 4×1 scene with its own date/countdown formatting and UI reset logic. The compatibility implementation now ports the recovered short-date pattern, Today prefix, minute-ceiling countdown, Russian plural forms and localized “Сейчас:” label. The original handler first calls `HtcCalendar.queryEvent(context, mSelectedId)` and, if that returns null, calls `queryTodayOnly(context, mSelectedId)`; this is selected-event state, not simply the first row of the 4×4 agenda list. The compatibility widget now persists the event instance tapped in the 4×4 agenda list (event ID, calendar ID and begin timestamp). Agenda rows open the selected event through `CalendarContract.Events`; the 4×1 widget resolves that exact instance from the same selected-calendar-filtered 60-day Instances query and falls back to the first upcoming event when the selection is no longer present. This replaces the earlier always-first-row behavior. Exact Fusion layout and scene typography remain unported.

## Calendar provider compatibility boundary

The original manifest declares READ_CALENDAR and WRITE_CALENDAR and uses the legacy HTC Rosie/Fusion widget receiver/host. The modern app must request runtime READ_CALENDAR permission and use `CalendarContract`; it must not attempt to register or invoke missing Rosie/Fusion classes on Android 9–16.

## Immediate implementation order

1. Preserve and test the verified month-grid date math and week-start behavior.
2. Calendar selection and persistence are implemented across all three widgets; verify permission and empty-selection behavior on-device.
3. Event records retain calendar ID, event ID, start/end Julian days, all-day state and color; selected-calendar filtering, original sorting and the recovered multi-day/12/24-hour rules are implemented. Recurrence and OEM provider behavior still need device validation.
4. Compact 4×1 selected-event state is now linked to tapped 4×4 agenda rows; next verify provider-specific event deep links and stale/recurring instance fallback on-device.
5. Continue replacing compatibility presentation with the decoded Fusion/M10 scene graph and verified artwork. Do not call the compatibility port a completed pixel-identical Sense port until the scene, textures and runtime effects are resolved.
