# Original HTC calendar preview reference

The CI artifact `HTC-Calendar-original-visual-reference-previews` from run #335 contains three PNG files extracted byte-for-byte from the supplied APK. They are original preview captures, not decoded M10 scenes.

## Files and dimensions

| Original APK resource | PNG dimensions | What it depicts |
|---|---:|---|
| `res/drawable-port-hdpi/preview_calendar_4x4.png` | 513 × 761 | Full month grid |
| `res/drawable-port-hdpi/preview_calendar_agenda.png` | 513 × 761 | Agenda list |
| `res/drawable-port-hdpi/preview_calendar.png` | 519 × 135 | Compact tomorrow/event strip |

## Visible structure in the 4×4 month preview

The 513 × 761 image shows a vertically stacked widget with these distinct regions:

1. A dark rounded outer frame with a metallic lower rim.
2. A glossy title bar. The tear-off calendar badge overlaps its upper-left corner; the month/year title sits to its right; a narrow vertical separator and right-pointing navigation arrow occupy the upper-right.
3. A separate seven-column weekday strip directly below the title bar. Weekend labels are muted relative to weekdays.
4. A six-row, seven-column date grid with thin grey dividers and a dark charcoal-to-black vertical gradient.
5. Dates outside the displayed month are dimmed. Event days use small folded-corner markers. The selected/current date uses a raised rounded tile with a green folded corner.
6. The widget ends with a curved, metallic-looking bottom rim.

These are visual observations from the supplied preview bitmap. They do not reveal the M10 object tree, exact layout constraints, animation timeline, or runtime state bindings.

## Visible structure in the agenda preview

The agenda preview uses the same rounded dark frame, top-left tear-off badge, glossy title bar and upper-right navigation arrow. It then shows date-group headers with weekday/date text, followed by event rows. Each event row has a narrow colored stripe at the left, a prominent event title, and a smaller time range. The sample includes blue, red and green event stripes.

## Compact preview

The 519 × 135 compact preview shows a calendar-page icon at left and a black rounded information panel at right. The panel labels the next day, then shows the event title/location and a separate time range.

## Comparison with the current Android prototype

The current prototype's `CalendarWidgetProvider.draw(...)` also creates a 513 × 761 bitmap, but matching the canvas size does not mean matching the original layout. In the current Java implementation, the title/weekday band is drawn down to y=128 and the six grid rows use a fixed 97.5 px height. The original preview visibly places the weekday strip and date grid higher and allocates more vertical space to each date row. The prototype also draws its own tear-off badge with vector paths rather than rendering a decoded HTC scene.

This comparison is useful for measuring a replacement prototype, but it does not solve the original port. The acceptance gate remains unchanged: decode or reconstruct the original M10 scene hierarchy and its assets/state behavior before claiming visual or functional fidelity.
