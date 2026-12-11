# Port status — honest build gate

This branch contains two different things that must not be confused:

1. **Original HTC source package** — `original/htccalendarwidgets3d.apk`, including the proprietary Rosie/Fusion bytecode and original M10 scene files.
2. **Android 9–16 compatibility prototype** — a standard `AppWidgetProvider` implementation using `RemoteViews`. It preserves the 42-cell month model, calendar data access, date taps, agenda queries, and original extracted raster assets, but it does not render the decoded M10 scene graph through HTC Fusion. The agenda views are also newly implemented Android widgets.

The prototype is useful for testing calendar data access, widget lifecycle, month navigation, and Android 9–16 packaging. It is **not** a faithful port of the original HTC widget and must not be represented as one.

## Verified current project configuration

- `minSdk = 28` (Android 9)
- `targetSdk = 36`
- Release build is intentionally unsigned.
- CI verifies Java unit tests, M10 container and property decoders, all seven original scene files, native control GUID mapping, local transform extraction, and that an unsigned APK can be produced. It does not test installation or runtime behavior on Android 9–16 devices.
- CI decodes the M10 outer tree, control property bags, core property hashes, text/style metadata, timeline markers and repeated month-cell geometry. It does not yet render the M10 scenes or decode proprietary texture payloads and full animation keyframe curves.

## Latest verified CI run

- GitHub Actions run: [#521](https://github.com/egkonovalov/HTC-Calendar-Widget/actions/runs/48815728460)
- Commit: `8b6f0dfe935ee14b86e5bcdac6812853fa6018f0` (`Document external HTC scene texture dependencies`)
- Result: all 37 build and analysis steps succeeded, including original-asset extraction, M10 tree/property/transform decoding, native runtime static inspection, original DEX analysis, JVM tests, and unsigned APK packaging.
- The run's APK artifact is named `HTC-Calendar-Android-9-16-prototype-not-final`. It remains a compatibility prototype, not a faithful port.
- The original texture-reference inventory was refreshed. It confirms 15 referenced image names absent from the source APK. An additional exact-basename candidate, `common_widget_btn_4x1_rest.png`, was located in a public HTC resource repository; its ROM provenance and byte identity are unverified, so it has not been integrated. See [original texture dependencies](ORIGINAL_TEXTURE_DEPENDENCIES.md).
- Scene comparison: four of 14 external scene/sidecar files match byte-for-byte; the other ten differ. `Calendar_4x4_ListItem.m10` is an exact 853,920-byte match, but its R10 sidecar differs. The public reference APK is version 3.8.2213362932.352617, while the user's original is 3.0.2118332464.140764.
- Date taps use the Android CalendarContract `content://com.android.calendar/time/{millis}` URI first. If no activity resolves for that standard URI, the code falls back to the exact legacy HTC `content://com.android.calendar/day-events-list/{millis}/` URI. Both URI builders have JVM regression tests; Android 11+ package visibility is declared in the manifest.
- Event-day lookup covers all 42 visible dates and treats both event startDay and endDay as inclusive, matching the original loader's range fill behavior.
- CI validates packaging and JVM tests only; it does not verify runtime on physical Android 9–16 devices.

## Acceptance gates for a faithful port

A release may be called a faithful HTC port only after all of these are true:

- The original `Calendar_4x4_ListItem.m10`, `Calendar_4x4_ListView.m10`, `Calendar_Grid_ListItem.m10` and `Calendar_4x1.m10` scene data has been decoded or reconstructed from verified source assets.
- The decoded scene hierarchy, object bounds, transforms, text styles and image-stub references are documented and mapped to Android views/drawables; proprietary texture payloads, full animation keyframes and all runtime bindings must still be resolved.
- The month view no longer uses the hand-drawn placeholder Canvas renderer as a substitute for the original HTC scene.
- Original month selection, today highlight, event markers, month navigation, and date tap behavior are tested against reference captures.
- The APK installs and the widget is exercised on Android 9, 11, 13, 14, 15 and 16 (or representative emulators), including permission denial/grant and calendar provider edge cases.

## Current blocker

The M10 outer record tree, 438 property bags across all seven original scenes, native control GUIDs, named-control hierarchy, core transform/property IDs and timeline marker records are decoded and covered by CI tests. The 4×4 month item scene contains 42 date-cell timelines and 380 controls; the recovered grid uses 73-unit horizontal and 104-unit vertical cell spacing, with separate normal-date, lunar-date, today-image, event-indicator, and tap-target controls. The 4×4 list-view scene contains the header, seven weekday labels, month list, and hitbox.

The remaining blockers are the proprietary embedded texture/image payloads, actual timeline keyframe curves/interpolation and full scene-to-Android rendering/runtime binding. The HTC resource cross-check has now found three exact-basename candidates among the 15 missing texture names, but none is yet verified as byte-identical to the user's original Sense ROM. Historical M10Tools/Virtuous Ten Studio references confirm that old experimental tools existed, but do not provide a verified source parser that can be built in this repository. See [M10 decoder research](M10_DECODER_RESEARCH.md), [tree format](M10_TREE_FORMAT.md), and [binary inspection](M10_BINARY_INSPECTION.md).

Until a valid decoder or a verified scene reconstruction is available, changes to the Canvas drawing code can improve a modern replacement widget but cannot turn it into the original HTC port.
