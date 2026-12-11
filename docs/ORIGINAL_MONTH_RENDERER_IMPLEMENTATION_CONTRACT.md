# Original HTC month renderer: implementation contract

Date: 2026-12-11

## Source of truth

This contract is derived from the CI artifact `original-htc-month-scene-model.json`, exported from the seven M10 scenes embedded in the supplied original HTC Calendar APK. It is not a visual reconstruction guessed from screenshots.

The model currently reports:

```
renderer_status = portable_42_cell_bitmap_renderer_implemented_full_m10_scene_pending
```

The Android app now has a portable Canvas bitmap renderer for the 42-cell month grid. It uses the recovered geometry constants, original APK day/today/event artwork, and 42 transparent date hit targets. It does not yet parse this JSON at runtime, render the full header/agenda scenes, reproduce all timeline keyframes, or resolve all external Sense textures.

## Month scene geometry

The original month grid is 7 columns by 6 rows (42 independent date cells).

- Cell center X coordinates: 36.5, 109.5, 182.5, 255.5, 328.5, 401.5, 474.5.
- Cell center Y coordinates: 52, 156, 260, 364, 468, 572.
- Horizontal pitch: 73 scene units.
- Vertical pitch: 104 scene units.
- Every cell has a stable scene identity `Calendar_Item_01` through `Calendar_Item_42`.

The template cell contains separate controls for the normal date, lunar date, event indicator, today plate, and date button. The renderer must preserve these as distinct visual/control layers; they are not a single text label painted into a generic grid cell.

## Recovered scene inventory

| M10 scene | Controls | Image references | Timeline controls |
|---|---:|---:|---:|
| Agenda_Header_ListItem.m10 | 4 | 1 | 1 |
| Agenda_ListItem.m10 | 7 | 1 | 4 |
| Agenda_ListView.m10 | 12 | 10 | 4 |
| Calendar_4x1.m10 | 12 | 3 | 4 |
| Calendar_4x4_ListItem.m10 | 380 | 96 | 169 |
| Calendar_4x4_ListView.m10 | 16 | 8 | 3 |
| Calendar_Grid_ListItem.m10 | 7 | 2 | 4 |

## Header and interaction details

The 4x4 month scene header includes:

- `timeline.tiltanim` with marker `tilt`.
- Header icon month and date labels.
- `textlabel.common_header_left` with the month/year label.
- `button.common_header` and its hitbox.
- `timeline.main_page`, with `empty_page` and `main_page` markers.
- Seven weekday labels, ordered Sunday through Saturday in the recovered source scene.

The date template's `textlabel.calendar_day` timeline has two named states: `day` and `day_lunar`. The date button has `up_to_down` and `down_to_up` states. The event indicator and today image are separate `FxDynamicImage` controls.

## Texture-resolution findings

The original month scene references these exact external resource names:

- `calendar_btn_focus.png`
- `calendar_btn_press.png`
- `common_divider_double.9.png`
- `common_header_btn_focus.png`
- `common_header_btn_press.png`
- `common_header_btn_rest.png`
- `calender_header2.png`
- `calendar_calendar_icon.png`
- `common_header.png`
- `common_footer.png`
- `common_panel_gradient.png`

Other scene files add `calendar_4x1_icon.png`, `common_panel.9.png`, `common_widget_btn_4x1_rest.png`, and `scrollbar_handle_vertical.9.png`.

The source APK's `calendar_day_focus.png` and `calendar_day_press.png` are high-confidence functional aliases for the two 42-cell date-button states, based on their owning `FxButton` control role and matching 69x102 dimensions. They are not byte-identical matches by filename. The resource loader must use an explicit alias table and retain the original M10 resource name for diagnostics; it must not silently treat all similarly named assets as equivalent.

## Why the stock native libraries are not a safe Android 9-16 renderer dependency

Static analysis of the reference HTC Sense libraries established:

- `libmode10.so` and `libmode10fx.so` are 32-bit ARM ELF shared libraries.
- `libmode10.so` depends on legacy platform libraries including `libutils.so`, `libcutils.so`, `libbinder.so`, `libandroid_runtime.so`, `libEGL.so`, `libGLESv1_CM.so`, `libskia.so`, `liblz.so`, and ICU libraries.
- `libmode10fx.so` additionally depends on `libmode10.so` and the same legacy Android/HTC runtime family.
- The libraries are a reference-ROM static-analysis input only. They are not copied into the app and are not a supported modern Android runtime.

Consequently, merely packaging these binaries is not a valid compatibility strategy. A native reuse experiment would require the complete matching ROM runtime, 32-bit ABI availability, JNI wrappers, and device/API validation. The portable implementation path is a renderer that reads the recovered scene/control model and paints its geometry, text, image layers, and hit targets with Android-supported APIs.

## Renderer acceptance gates

1. Parse the normalized scene model at runtime or generate a typed asset from the same source.
2. Apply one deterministic scene-to-view transform so the 505x624-ish recovered scene coordinates retain their proportions on different widget sizes.
3. Render each cell as layered controls (button state, date/lunar text, event marker, today plate), not as a monolithic cell.
4. Resolve image references through an explicit exact-name/alias map and report every unresolved name.
5. Route date-cell hit testing back to the matching `Calendar_Item_nn` identity and open the selected date in Calendar.
6. Implement named timeline states for header navigation and date-button press/release; static appearance must be verified before animation.
7. Keep the existing RemoteViews host only as a compatibility fallback until the scene renderer passes visual and interaction tests.

## Current status

A first portable bitmap renderer is implemented for the 7×6 month grid. It draws the 42 dates at the recovered scene coordinates, uses the original APK's today/event artwork, and leaves 42 individual RemoteViews hit targets over the bitmap. The bitmap is downscaled to 360×445 to remain below the Binder transaction limit. The header is still hosted by RemoteViews, and the full M10 scene graph, lunar-date state, agenda scenes, and timeline animations are not yet rendered. Eleven external Sense texture names remain unresolved; therefore this is a renderer milestone, not a completed HTC port.
