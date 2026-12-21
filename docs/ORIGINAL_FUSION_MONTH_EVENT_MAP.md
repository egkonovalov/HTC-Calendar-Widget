# Original HTC Fusion month-list event map

Source: bytecode trace generated from `original/htccalendarwidgets3d.apk` by
`tools/trace_month_widget.py` in workflow run
[50809044444](https://github.com/egkonovalov/HTC-Calendar-Widget/actions/runs/50809044444).
The trace is preserved as the workflow artifact
`HTC-Calendar-original-month-widget-instruction-trace`.

This document separates facts visible in the original DEX from the native
Fusion behavior that still requires a compatible runtime implementation.

## 1. Month list callbacks

### `MonthViewWidget$3.onMessageReceived(FxListViewEvent)`

Observed branches:

- `eventType == 3`: returns immediately; this callback does not change month data.
- `eventType == 4`: continues through the selected-index handling path.
- `eventType == 30`: enters the selected-index handling path after checking the
  distance between the event's `selectedIndex` and the widget's current index.
- The selected-index path copies the selected `MonthData.time_` into the widget's
  selected time, updates the header label from the corresponding month title,
  and invokes `reloadEvents(I)`.
- The callback also updates two internal boolean state flags through synthetic
  accessors. Their exact user-visible meaning is not established by this callback
  alone.

The Java callback consumes list-view events. It does not itself contain the
per-frame page-flip animation.

### `MonthViewWidget$6.onMessageReceived(FxListViewEvent)`

- `eventType == 1` calls `access$3100(widget, true)`.
- `eventType == 2` calls `access$3200(widget, false)`.

These are separate state transitions. Do not collapse them into a generic
"animation started/finished" event until the target accessors and native event
contract are independently verified.

## 2. Month cell lifecycle

### `MonthViewWidget$4.onMessageReceived(FxListItemEvent)`

The callback first computes a three-slot month-data index from the list item's
index and the widget's current index. It then handles these event types:

- `eventType == 0`: finds or creates a cached `MonthListItem` wrapper for the
  Fusion `FxListItem`, then calls `setGridItem(item, slot, cellIndex)` for
  all 42 cells. This is the initial/bind population path.
- `eventType == 1`: returns without repopulating cells.
- `eventType == 22`: finds or creates the wrapper, calls
  `refreshGridItem(item, slot, cellIndex)` for all 42 cells, and refreshes the
  month/year header from the middle `MonthData` entry.
- `eventType == 23`: branches back to the event-type checks, but does not
  enter either the `eventType == 0` bind path or the `eventType == 22` refresh
  path. It therefore performs no cell update in this callback.

The callback does not reveal native event dispatch timing or frame curves. Its
numeric event IDs are local to this Fusion callback; they are not M10 marker
frame numbers.

## 3. Cell content state

The original `refreshGridItem` bytecode sets each day's timeline frame
according to lunar-calendar mode, updates date/lunar labels, controls the
today/selected-day images, and sets the event indicator image and visibility.
This is content refresh, not the page's scrolling animation.

M10 exposes these cell timeline markers in
`Calendar_4x4_ListItem.m10`:

| Frame | Marker | Meaning established by M10 name |
|---:|---|---|
| 0 | `intro_animation` | Cell intro |
| 10 | `outro_animation` | Cell outro |
| 20 | `idle_state` | Idle cell |
| 30 | `refresh_in` | Refresh transition in |
| 40 | `refresh_out` | Refresh transition out |
| 50 | `highlight_in` | Highlight transition in |
| 60 | `highlight_out` | Highlight transition out |

The date text timeline has `day` and `day_lunar` markers. The day button has
`up_to_down` and `down_to_up` markers. These names are preserved as source
metadata; the DEX callback does not prove that event types 0/22/23 map one-to-one
to these markers.

## 4. Agenda adapter is a separate list

`MonthViewWidget.setAdapter(ArrayList)` switches the main-page timeline to
`main_page`, constructs/binds `FxTodayAdapter` to `mAgendaListView`, and
updates the adapter's agenda event list. This path renders agenda rows, not the
42-cell month grid.

`FxTodayAdapter.setFxListItemData` reads the original Fusion descendants:

- `textlabel.primary`
- `textlabel.secondary`
- `dynamicimage.calendar_label`

It fills title/date strings and the event bitmap. This is useful for restoring
the agenda subview but is not the missing month-page flip implementation.

## 5. What remains unavailable

The original Java layer delegates list movement and list-item animation to
Fusion controls, notably `FxListView`, `FxTimeBasedListView`, and native
list-item animation support. The extracted M10 files provide control hierarchy,
dimensions, transforms, and named markers, but the current extraction has not
found explicit per-frame keyframe curves for the month page flip.

Therefore a Canvas/RemoteViews renderer that redraws dates and markers is not
equivalent to the original Fusion widget. A faithful port still needs either:

1. a compatible implementation of the required Fusion list/timeline runtime and
   its marker playback semantics; or
2. a verified reimplementation of those native transitions using the original
   M10 control geometry and animation behavior.

Do not label a bitmap renderer as a complete original Fusion port. Do not infer
event semantics from numeric event IDs beyond the DEX branches documented above.
