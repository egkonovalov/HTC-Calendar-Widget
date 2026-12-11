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

## Porting implications

- `android.util.DayOfMonthCursor` is a hidden framework API (`@hide`). A third-party app targeting Android 9–16 should not depend on it. `OriginalMonthGrid` reproduces the relevant 42-cell date-window model using public `java.time` APIs.
- The old `Calendar.EventDays` query must be replaced with `CalendarContract.Instances` range queries and mapped back to local dates.
- M10 files are proprietary HTC binary scene resources. A signature scan of the QHD month-list scene found no embedded PNG/JPEG/DDS/BMP payloads. Historical M10Tools notes describe a dedicated parser and special embedded image formats: https://www.virtuousrom.com/2011/12/m10-tools-is-going-open-source-help.html
- This commit is a verified extraction/model milestone, **not a finished APK port**. The older branch's manually drawn renderer is not being represented as the original HTC 3D scene port.

## Next stages

1. Decode the M10 scene hierarchy and its textures, or identify unrecoverable scene elements.
2. Port the original state transitions and date/event logic to public Android APIs.
3. Wire the original extracted images into the standard widget renderer without redrawing their appearance.
4. Build and validate on API 28 and API 36. Device validation remains necessary.
