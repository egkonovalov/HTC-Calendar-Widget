# Port status — honest build gate

This branch contains two different things that must not be confused:

1. **Original HTC source package** — `original/htccalendarwidgets3d.apk`, including the proprietary Rosie/Fusion bytecode and original M10 scene files.
2. **Android 9–16 compatibility prototype** — a standard `AppWidgetProvider` implementation using `RemoteViews`. It preserves the 42-cell month model, calendar data access, date taps, agenda queries, and original extracted raster assets, but it does not render the decoded M10 scene graph through HTC Fusion. The agenda views are also newly implemented Android widgets.

The current branch now includes a portable Canvas bitmap renderer for the original 7×6 month-grid geometry, original APK today/event artwork, 42 independent date hit targets, and original HTC lunar labels in every date cell. The header remains a RemoteViews layout; full M10 timelines and missing Sense textures are not yet implemented. It is **not** a faithful completed port of the original HTC widget.

## Original widget implementation recovered from the supplied APK (2026-12-27)

- A framework-independent apktool extraction completed successfully. It produced 91 smali classes from the actual `com.htc.htccalendarwidgets` package, including the original `MonthViewWidget`, `AgendaListWidget`, `AgendaWidget`, `EventLoader`, adapters and calendar-selection classes. The artifact is `original-htc-calendar-decoded-code`, workflow run [#52107599018](https://github.com/egkonovalov/HTC-Calendar-Widget/actions/runs/52107599018).
- Verified original month-cell date arithmetic and the three-slot list model. The compatibility implementation already mirrors the 42-cell grid and selected-date calculation.
- Verified that the original agenda list filters selected calendars, queries a 60-day Julian-day range, sorts by start day/begin/title, retains event identity and recurrence metadata, and formats long multi-day events differently from ordinary timed events.
- The compatibility agenda query has now been extended to retain event/calendar IDs and inclusive start/end Julian days, use original sort order, and format multi-day events with localized date/time range and the user's 12/24-hour preference.
- Calendar-selection UI/persistence is now implemented across all three widgets. Agenda queries retain event/calendar IDs, Julian-day boundaries and color, and use the recovered sort/time rules. Remaining agenda work is device verification of recurrence/provider behavior, full HTC/Facebook metadata and change tracking, and matching the compact widget's selected-calendar lookup and empty states. Compact countdown/date formatting has been ported; Fusion scene rendering remains outstanding. Details are in `docs/ORIGINAL_SMALI_PORT_FINDINGS.md`.
- The Android build workflow includes `port/original-new-desire-calendar` in its push branch list. Run [#52109929657](https://github.com/egkonovalov/HTC-Calendar-Widget/actions/runs/52109929657) rebuilt the branch at commit `0dfaa14b5442f82df5fa9019c8ed0e23fb766af1`: original-asset/M10 extraction, native inspection, DEX tracing, JVM regression tests and unsigned release packaging all completed successfully. Android API 28–36 runtime-smoke jobs are running/queued; no matrix-wide pass is claimed yet.

## Lunar calendar extraction and validation (2026-12-13)

- The original `com.htc.htccalendarwidgets.LunarUtils` DEX class has been traced.
- CI extracts the exact 200 packed lunar-year codes and 201 cumulative offsets from the supplied original APK into `original-lunar-calendar.json`; the same generated fixture is used by JVM tests.
- `HtcLunarCalendar` ports the solar-to-lunar conversion using those source tables and restricts conversion to the original 1900–2099 range.
- CI now extracts all 11 original resource arrays from the APK resource table, preserving both the default and `zh-rCN` locale variants: month names, 30/29-day labels, cyclical symbols, zodiac labels, 24 solar terms, and solar/lunar holiday tables.
- `HtcLunarSymbols` ports the original `LunarUtils.getLunarDate()` label precedence, including lunar holidays, New Year's Eve, solar terms, month-first-day labels and leap-month prefix. Solar-term date calculation includes the two original 2011/2015 correction entries.
- The original DEX visibility gate is now recovered: `CalendarConstants.isSupportLunarCalendar()` checks for Chinese locale language `zh`; `getLunarCalendarSetting()` reads `Settings.System["calendar_show_lunar"]` and enables only when its value is `"1"`. The renderer follows this gate, so Russian/English locales do not show Chinese lunar labels by default. The converter and original arrays remain available for supported Chinese-locale devices with the setting enabled.
- Regression tests cover the 1900 base date, lunar New Year dates in 2023–2026, a leap-month date, both conversion range boundaries, lunar holiday/Year's Eve labels, solar terms and the 2011/2015 corrections.
- The next build adds an emulator-side render smoke receiver and PNG capture, so asset loading and Canvas rendering are exercised rather than only app startup. The prior run [#49122020396](https://github.com/egkonovalov/HTC-Calendar-Widget/actions/runs/49122020396) passed AAPT extraction and Python tests but stopped before Gradle because the optional v417 candidate ZIP was malformed; the extraction step is being removed from the critical build path.

## Verified current project configuration

- `minSdk = 28` (Android 9)
- `targetSdk = 36`
- Release build is intentionally unsigned for the device owner to sign.
- JVM regression tests pass.
- The build workflow now produces both the unsigned release APK and a signed debug APK for Android emulator smoke tests.
- A nine-version emulator matrix is configured for Android API 28–36. The build stage and JVM tests passed in run #49119264059; emulator jobs are queued/in progress and are not yet counted as runtime passes.
- The smoke test currently verifies install, runtime calendar permission grant, launcher activity startup and package registration. It does not yet verify visual widget-host rendering on a home screen.

## Latest verified CI results

- Latest build/analysis run: [#52109929657](https://github.com/egkonovalov/HTC-Calendar-Widget/actions/runs/52109929657), commit `0dfaa14b5442f82df5fa9019c8ed0e23fb766af1`. Original scene extraction, M10 structural analysis, transform/geometry decoding, animated-keyframe extraction, native Fusion static inspection, original DEX tracing, JVM regression tests and unsigned APK packaging all succeeded. The nine Android API 28–36 smoke jobs are still running/queued; API 28 had reached install/launch validation at the latest check.
- The build produced an unsigned APK artifact (`HTC-Calendar-Android-9-16-renderer-candidate`, 2,061,711 bytes). Its SHA-256 is `e42014c8165097acafd332f6951351d1b6bf8283c68947760f9c33e449869880`. It remains a compatibility prototype, not a faithful completed HTC port.
- The unsigned artifact is named `HTC-Calendar-Android-9-16-renderer-candidate`. It is still a partial compatibility build, not a faithful completed HTC port.
- The source APK contains six original raster assets and seven M10 scenes. Exact-name texture scanning found 15 M10 image references absent from the source APK.
- A pinned scan of 19 HTC framework, Fusion, launcher, calendar and widget packages from a public Sense ROM found four exact-basename candidates and left 11 names unresolved. The candidates have not been integrated because the public reference Calendar package is version 3.8.2213362932.352617, while the supplied original is version 3.0.2118332464.140764.
- Scene-level mapping shows the critical month grid references `calendar_btn_focus.png` and `calendar_btn_press.png` 42 times each. The source APK does contain `calendar_day_focus.png` and `calendar_day_press.png` (69×102) and the compatibility widget already uses them through a state selector. They are plausible semantic aliases for the M10 names, but that mapping is not yet proven against the original Fusion resource loader.
- Scene comparison: four of 14 external scene/sidecar files match byte-for-byte; the other ten differ. `Calendar_4x4_ListItem.m10` is an exact 853,920-byte match, but its R10 sidecar differs.
- Native disassembly now confirms that Fusion's compact texture path calls `DataCompressor::Decompress`, which directly invokes `fastlz_decompress`. The native format lookup has 23 enum entries; compressed flags are set for indices 8, 9, 13, 14 and 17–21. Enum names, record-to-payload mapping and texture output validation remain unresolved.
- Native timeline analysis confirms that Fusion can load timeline assets by path through Android `AssetManager`; the exact scene-to-timeline asset mapping and keyframe curves/interpolation remain unresolved.
- Date taps use the Android CalendarContract `content://com.android.calendar/time/{millis}` URI first. If no activity resolves for that standard URI, the code falls back to the exact legacy HTC `content://com.android.calendar/day-events-list/{millis}/` URI. Both URI builders have JVM regression tests; Android 11+ package visibility is declared in the manifest.
- Event-day lookup covers all 42 visible dates and treats both event startDay and endDay as inclusive, matching the original loader's range fill behavior.

## Acceptance gates for a faithful port

A release may be called a faithful HTC port only after all of these are true:

- The original `Calendar_4x4_ListItem.m10`, `Calendar_4x4_ListView.m10`, `Calendar_Grid_ListItem.m10` and `Calendar_4x1.m10` scene data has been decoded or reconstructed from verified source assets.
- The decoded scene hierarchy, object bounds, transforms, text styles and image-stub references are mapped to Android views/drawables; texture payloads, all timeline keyframes and runtime bindings are resolved.
- The month view no longer uses the hand-drawn placeholder Canvas renderer as a substitute for the original HTC scene.
- Original month selection, today highlight, event markers, month navigation and date-tap behavior are tested against reference captures.
- The APK installs and the widget is exercised on Android 9, 11, 13, 14, 15 and 16 (or representative emulators), including permission denial/grant and calendar-provider edge cases.

## Current blocker

The M10 outer record tree, 438 property bags across all seven original scenes, native control GUIDs, named-control hierarchy, core transform/property IDs and timeline marker records are decoded and covered by CI tests. The 4×4 month item scene contains 42 date-cell timelines and 380 controls; the recovered grid uses 73-unit horizontal and 104-unit vertical cell spacing, with separate normal-date, lunar-date, today-image, event-indicator and tap-target controls. The 4×4 list-view scene contains the header, seven weekday labels, month list and hitbox.

The remaining blockers are the 11 unresolved original image names, proving the day-state alias mapping through the original Fusion loader, correlating texture records with compact FastLZ payload ranges, interpreting the extracted animated-property/keyframe payloads into verified runtime curves and interpolation, and replacing the current 42-cell bitmap renderer with a complete M10 scene-graph renderer and live bindings. The latest run exported the normalized month scene model, all seven byte-preserved M10 scene binaries, the named-control hierarchy, transform/geometry properties, animated transform keyframes and native Fusion runtime reports as separate artifacts. A matching Sense ROM resource package for the exact original build would resolve the largest remaining artwork gap. See [original texture dependencies](ORIGINAL_TEXTURE_DEPENDENCIES.md), [M10 decoder research](M10_DECODER_RESEARCH.md), [M10 tree format](M10_TREE_FORMAT.md), and [binary inspection](M10_BINARY_INSPECTION.md).

Until those blockers are resolved, the branch must remain labelled as a compatibility prototype rather than a completed HTC port.

### Header geometry and date labels

The original M10 preview confirms a compact 4x4 scene: a 72dp header with the tear-off badge at left, a 28dp weekday strip, and the 505x624 month grid below. The compatibility layout now uses the original proportions, a 60dp right navigation area, and the original app icon as the dynamic badge base. Weekday names use Android's medium day-name formatter as the original DEX does; the month title uses the abbreviated month plus year. The badge itself also acts as the previous-month touch target, avoiding an extra visible left arrow not present in the recovered scene preview.


## Multi-calendar selection port (2026-12-27)

- Added `ManageCalendarsActivity`, a native Android multi-choice calendar selector backed by `CalendarContract.Calendars`.
- Selection is persisted in the app's `calendar` preferences and can be reset to all visible calendars.
- AgendaList and compact Agenda queries now apply the selected calendar IDs to `CalendarContract.Instances`.
- Month-grid event-day markers use the same selection, keeping the three widget variants consistent.
- Agenda title / compact day label open the selector; the rest of each widget retains its existing calendar-opening behavior.
- Empty selection is represented explicitly so it does not accidentally revert to showing every calendar.
- This is a compatibility implementation of the original HTC multi-calendar behavior; it still needs device verification and CI compilation.


## Compact Agenda countdown and date handling (2026-12-27)

- Recovered the original `AgendaWidget.getCountDownInfo(long)` implementation from the decoded HTC APK. It rounds remaining time upward to whole minutes, splits the result into hours and minutes, uses singular/plural labels, and shows the localized “now” label once the event begins.
- Ported that behavior into the compact 4x1 widget with Russian hour/minute plural forms and a countdown beside the relative event day.
- Kept the existing event time range visible; the countdown supplements rather than replaces it.
- Recovered the original `drawDate()` behavior: the compact scene's tear-off date is today's uppercase month abbreviation and numeric day.
- Corrected all-day event date conversion to UTC before deriving the displayed calendar date. CalendarContract stores all-day instance boundaries in UTC; converting them through the device timezone can shift the visible date to the previous day.
- The short-date pattern and Today prefix have since been ported. Remaining work is the original Fusion scene typography/layout, selected-event state parity, and compile/device validation.


## Compact Agenda scene refinement (2026-12-27)

- Inspected the original `AgendaWidget$UIHandler`: it updates a dedicated countdown label for timed appointments and uses a separate date label for other event categories. The countdown is not part of the date string.
- Added a dedicated `compact_countdown` line to the 4x1 compatibility layout. Timed events show the rounded-up hours/minutes countdown; all-day events leave this line empty.
- Countdown formatting follows the recovered HTC method's minute-ceiling behavior, with Russian grammatical plural forms and the localized “Сейчас:” label when the event has begun.
- The compact event date now follows the system `date_format_short` setting and prefixes “Сегодня” only when the event falls on the current local calendar day, matching the original `getDateString()` decision.
- The date is no longer replaced by the countdown; both fields remain distinct as in the original scene.
- Calendar-selection dialog now strips its internal empty-selection sentinel when reopened, so a user can select calendars again after previously choosing none.
- Exact Fusion label styling and original scene layout are still not fully reproduced; CI/device validation remains pending.

- For all-day events, the UTC instance timestamp is first converted to a `LocalDate`, then reconstructed at local midnight for the visible date label. This avoids a one-day shift in positive UTC offsets while preserving the date selected by the calendar provider.


## AgendaList query and time semantics (2026-12-27)

- Compared `AgendaListWidget.renewCursor()` and `getEventDayInfo()` in the extracted original HTC smali.
- The original list query begins at the current local day boundary and covers 60 Julian days. The compatibility implementation now uses local midnight and a calendar-day addition of 60 days rather than querying from the current minute for 90 fixed 24-hour periods.
- Timed event labels now use Android's `DateFormat.getTimeFormat(context)`, which follows the device's actual 12/24-hour preference. Equal begin/end timestamps render a single time; otherwise the original hyphen-separated time range is used. The multi-day branch uses the same whole-24-hour duration test as HTC and only switches to a date range when `CalendarConstants.isRegularMeeting()` is false. For timed events that check uses the current Julian day in the device's local timezone; the original UTC branch applies only to all-day events, which are handled separately.
- All-day events continue to display the localized all-day label. Multi-day timed events retain the date-range branch, while ongoing regular multi-day meetings retain their time-range branch.
- The Android `CalendarContract.Instances` provider expands recurring instances; this is the modern replacement for the original HTC legacy `Calendar.Instances.CONTENT_BY_DAY_URI` query. Recurrence behavior still needs device-level verification.

- Fixed the month-grid event-marker query for an explicitly empty calendar selection. The internal `__none__` sentinel now becomes SQL `1=0`, matching the AgendaList query, instead of being passed as a calendar ID.

- Month-grid event-marker cache keys now include a deterministic hash of the selected-calendar set. This prevents an asynchronous refresh started under a previous selection from repopulating a cache entry that the newly selected calendars would read.
