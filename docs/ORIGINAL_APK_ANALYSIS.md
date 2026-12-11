# Original HTC Calendar APK — reverse-engineering notes

Source APK: `htccalendarwidgets3d.apk`  
SHA-256: `788cccd95c11cef530cf895e8ef147f11391761f4baca2d400d2f51ffe66311c`  
Package: `com.htc.htccalendarwidgets`  
Version: `3.0.2118332464.140764`

## Confirmed from the original DEX

- Main month widget: `MonthViewWidget`.
- Month model: `MonthViewWidget$MonthData`; row/cell rendering: `MonthViewWidget$MonthListItem`.
- Date taps: `MonthViewWidget$GridItemClickListener`.
- The month model allocates 42 cell listeners (6 rows × 7 columns) and a separate 31-day event flag array.
- `createMonth()` constructs `android.util.DayOfMonthCursor(year, month, day, mStartDay)`, then fills the grid using `getDayAt(row, column)` and `isWithinCurrentMonth(row, column)`.
- `mStartDay` is read from `Settings.System["calendar_start_weekday"]`; weekday labels begin at that setting.
- Tapping a cell resolves the selected date and launches an `Intent.ACTION_VIEW` URI for the day-event list.
- Original event markers are loaded through deprecated `android.provider.Calendar$EventDays.query(...)`, using `startDay` and `endDay` Julian-day columns.
- The scene runtime depends on HTC Rosie/Fusion classes: `Widget`, `FxScene`, `FxListView`, `FxTextLabel`, etc. The original manifest also declares HTC Fusion and Rosie widget metadata.

## Original visual resources

Verified and extracted from the source APK, unchanged (the six PNGs are currently in the analysis workspace; their commit into Android resources is a later port step):
- `icon.png` (72×72) — HTC calendar/tear-off icon.
- `calendar_day_focus.png` (69×102).
- `calendar_day_press.png` (69×102).
- `calendar_today.png` (69×102).
- `calendar_green_indicator.png` (20×20).
- `calendar_grey_indicator.png` (20×20).

The original `preview_calendar_4x4.png` confirms seven weekday columns and six visible date rows. `Calendar_4x4_ListView.r10` contains sample strings (month and weekday labels), not a complete scene description.

## Agenda widgets recovered from the original DEX

- `AgendaListWidget` is the 4×4 agenda list. Its `renewCursor()` builds a URI from `android.provider.Calendar$Instances.CONTENT_BY_DAY_URI` and a Julian-day value, then applies the selected-calendar filter (`calendar_id=...`). `extractEvent()` maps cursor columns into the original `AgendaEvent` model: event ID, calendar color, begin/end timestamps, start/end Julian days, all-day flag, title, and additional source/contact fields.
- The modern equivalent is `CalendarContract.Instances.CONTENT_BY_DAY_URI`, which preserves the Julian-day query model and avoids rebuilding an ordinary date-range query unnecessarily.
- `AgendaWidget` is the compact 4×1 agenda/countdown widget. The original code formats time ranges using the device `DateFormat`, calculates countdown information, and updates its display through the HTC Fusion scene controls.
- Both agenda widgets still depend on HTC Rosie/Fusion scene controls; their data/query logic can be ported separately from their original visual scene.

## Reproducible extraction

The repository now contains `tools/extract_original_htc_assets.py`. Run it from the repository root with the original APK path to copy the six original PNGs byte-for-byte into Android drawable resources and copy the month, compact, agenda list, agenda header, and agenda row scene binaries plus their sidecar resources into `docs/original-scenes/extracted/`. It intentionally preserves M10 binaries without pretending to decode them.

## Additional scene-resource inspection (verified from this APK)

- All four calendar scene binaries begin with the four-byte signature `21 30 31 6d` (ASCII `!01m`), followed by a little-endian version value `02 00 00 00`. This identifies the observed header, but does not by itself decode the remaining container.
- The original `.r10` sidecar files are ordinary UTF-8 XML resources. Exact text tables have been preserved in `docs/original-scenes/`:
  - `Calendar_4x4_ListView.r10`: sample month `JAN`, day `24`, title `Jan 2011`, weekday labels in order `SAT, FRI, THU, WED, TUE, MON, SUN`.
  - `Agenda_ListView.r10`: sample `24`, `JAN`, `Agenda`, `empty page`.
  - `Calendar_4x1.r10`: sample `24`, `JAN`.
  - `Calendar_4x4_ListItem.r10`: 42 repeated triples `26`, `26`, `16`; the file comments mark them as button strings with a five-character limit. These are sample resource values, not confirmed font sizes.
- The six original raster assets were rechecked directly in the APK: `icon.png` 72×72 RGBA; `calendar_day_focus.png` and `calendar_day_press.png` 69×102 RGBA; `calendar_today.png` 69×102 indexed PNG; green and grey event indicators 20×20 indexed PNG. They remain original assets and have not been redrawn.
- The inspected M10 files contain no directly recognizable PNG/JPEG/DDS/BMP signatures in a raw signature scan. This is not proof that the scenes contain no images; the payload may use HTC-specific texture encoding or compression. The M10 outer record tree, 438 property bags, control type GUIDs, and core node transforms are now partially decoded. Full animation timelines, proprietary texture payloads, and exact scene rendering are still **not yet decoded**.

## M10 decoder lead (historical toolchain)

- The Virtuous Ten Studio (VTS) release 1.7.24.5563 explicitly lists **experimental M10 support for Sense 3.0, 3.5, 3.6 and 4.0**. This is a materially better lead for these Sense-era scenes than attempting to infer the complete binary format from the header alone.
- The original release note is preserved at https://www.virtuousrom.com/2012/07/virtuous-ten-studio-17245563.html. Its download is a historical Windows executable; it has not been downloaded or executed in this project. Any use should be isolated and checked before running.
- This does not establish that VTS 1.7.24.5563 can fully decode every texture in this particular APK. The scene decode remains an open task until the original .m10 files are successfully opened and exported, with output compared against the source previews.

## Porting implications

- `android.util.DayOfMonthCursor` is a hidden framework API (`@hide`). A third-party app targeting Android 9–16 should not depend on it. `OriginalMonthGrid` reproduces the relevant 42-cell date-window model using public `java.time` APIs.
- The old `Calendar.EventDays` query must be replaced with `CalendarContract.Instances` range queries and mapped back to local dates.
- M10 files are proprietary HTC binary scene resources. The outer tree, control GUIDs, property bags, and local transforms have been recovered, but a raw signature scan found no directly recognizable PNG/JPEG/DDS/BMP payloads. Historical M10Tools notes describe a dedicated parser and special embedded image formats: https://www.virtuousrom.com/2011/12/m10-tools-is-going-open-source-help.html
- This commit is a verified extraction/model milestone, **not a finished APK port**. The older branch's manually drawn renderer is not being represented as the original HTC 3D scene port.

## Next stages

1. Complete the M10 scene semantic decode: remaining property/value types, parent-transform composition, animation timelines, and texture/image payloads.
2. Port the original state transitions and date/event logic to public Android APIs.
3. Wire the original extracted images into the standard widget renderer without redrawing their appearance.
4. Build and validate on API 28 and API 36. Device validation remains necessary.


## Decoded month-scene geometry and runtime state (2026-12-11)

The M10 property decoder now validates and extracts all 438 property bags in the seven supplied qHD scenes. All property IDs encountered in those scenes map to the known HTC property names; the transform report has no unmapped property IDs.

For the original 4×4 month widget:

- `Calendar_4x4_ListView.m10` defines the month header, calendar tear-off labels, header button/hitbox, seven weekday labels, month list and list-view hitbox.
- `Calendar_4x4_ListItem.m10` contains 42 independent date-cell timelines and 380 named controls in total.
- Date cells are spaced 73 units horizontally and 104 units vertically. The recovered cell hierarchy includes a normal date label, an alternate small date label used with lunar mode, a lunar label, a per-day button/hitbox, a today image and an event indicator image.
- The normal date text uses the `Droid Sans24A` scene font identifier. The alternate date label uses `Droid Sans22A`; the lunar label uses `Droid Sans16A`.
- The original DEX confirms that lunar mode changes each cell timeline to frame 10 and displays the alternate date and lunar text; non-lunar mode returns the timeline to frame 0 and displays the normal date label.
- The original DEX separately controls the today image and event indicator. Today and event-day states are not the same: event markers use separate busy-today and busy-other-day drawables.

The modern month layout has now been adjusted toward the decoded qHD geometry: a 34dp header, 16dp weekday strip, 12sp month/day typography, and 10dp event markers. The extracted original PNG assets remain unchanged. This is a measured layout reconstruction using decoded geometry, not execution of the original proprietary Fusion scene engine.

Remaining work: decode the embedded image/texture resources and animation timelines, reproduce the original state transitions in the modern widget host, and validate the resulting widgets on Android 9–16 devices or emulators.


## Original M10 timeline markers (2026-12-11)

The transform decoder now parses the length-prefixed UTF-16 marker records in the M10 `Markers` property. This exposes named animation/state transitions and their frame positions, while leaving keyframe curves and interpolation data untouched.

Confirmed marker examples across the seven scenes:

- The month date-label timeline has `day` at frame 0 and `day_lunar` at frame 9. This matches the original DEX behavior: normal date text at frame 0; alternate date/lunar text when the timeline is moved to frame 10.
- The per-cell date button has `up_to_down` and `down_to_up` markers at frames 10 and 20.
- The month today/event image timelines use the states `unloaded_intro`, `unloaded_to_loading`, `loading_loop`, `loading_to_loaded`, `loading_to_failed`, and `failed_to_loading` at frames 0–50.
- The month list-view header has `intro_to_up`, `up_to_down` and `down_to_up` markers; its page timeline distinguishes `empty_page` from `main_page`.
- List-item animation markers include `intro_animation`, `outro_animation`, `idle_state`, `refresh_in`, `refresh_out`, `highlight_in` and `highlight_out`.

These are confirmed marker labels and frame indices from the original M10 property payloads. They do not reveal the complete keyframe curves, easing/interpolation, texture sequences, or how Fusion drives those timelines at runtime.
