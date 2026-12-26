# HTC Calendar Widget — Android 9–16 port

A standalone Android widget port based on the original HTC Calendar / Sense package.

## Build and compatibility

- Minimum Android: 9 (API 28); compile/target SDK: 36 (Android 16).
- Release APK is built unsigned so the device owner can sign it.
- Calendar data is read through Android's public Calendar Provider after calendar permission is granted.
- CI builds the APK, runs JVM regression tests, and installs/launches the widget in Android emulator smoke tests.

## Three original widget modes

The original package exposes three widgets and all three providers are registered:

1. **Month view** — original provider MonthViewWidget, 4×4: portable 42-cell month renderer, original M10-derived geometry and date-control placement, HTC artwork for today/event markers and tear-off page, Russian weekday labels, month navigation and date-specific calendar intents.
2. **Agenda list** — original provider AgendaListWidget, 4×4: reads upcoming events from Calendar Provider and groups them by day.
3. **Compact agenda** — original provider AgendaWidget, 4×1: displays the next event.

The agenda widgets are functional Android compatibility renderers; their current layouts are not yet pixel-identical reproductions of the original Fusion scenes.

## Original HTC scene research and implementation status

The original M10 scene containers, control hierarchy, month-grid geometry, image references, and sampled transform keyframes have been decoded and checked against the original DEX behavior. The month widget uses those recovered 7×6 coordinates and the original three-month navigation model. Date clicks preserve the selected local date when opening the Calendar app.

The proprietary HTC Rosie/Fusion runtime is not part of Android 9–16. Its native libraries depend on old private Android interfaces, so the project uses a portable RemoteViews/bitmap host rather than claiming to run the original Fusion engine.

**Remaining fidelity work:** several M10-referenced textures are supplied by HTC framework/Rosie packages rather than the calendar APK and are still unresolved; the month renderer recreates some panel/divider surfaces. The exact original per-day flip interaction is not fully reproduced. The month widget has a working portable month-slide animation based on recovered list-item position samples, but that is not a complete Fusion timeline implementation.

## Source records

- Original APK source intake: docs/ORIGINAL_APK_SOURCE_INTAKE.md
- Original APK asset inventory: docs/original-apk-inventory.json
- M10 decoder research: docs/M10_DECODER_RESEARCH.md
- CI artifacts include decoded scene hierarchy, transforms/keyframes, original visual previews, DEX traces, and resource cross-check reports.

## CI output

GitHub Actions builds the unsigned release APK at:
app/build/outputs/apk/release/app-release-unsigned.apk

Artifact name: HTC-Calendar-Widget-Android-9-16-unsigned.

A successful emulator smoke test confirms install/launch/render on that API level; it does not replace visual and interaction testing on the target RugOne Xever 7.
