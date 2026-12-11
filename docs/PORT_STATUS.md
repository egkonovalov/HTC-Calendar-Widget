# Port status — honest build gate

This branch contains two different things that must not be confused:

1. **Original HTC source package** — `original/htccalendarwidgets3d.apk`, including the proprietary Rosie/Fusion bytecode and original M10 scene files.
2. **Android 9–16 prototype** — a new standard `AppWidgetProvider` implementation. The current month view is drawn by a custom Android `Canvas` renderer (`CalendarWidgetProvider.draw(...)`); it is not the original HTC Fusion scene renderer. The agenda views are also newly implemented Android widgets.

The prototype is useful for testing calendar data access, widget lifecycle, month navigation, and Android 9–16 packaging. It is **not** a faithful port of the original HTC widget and must not be represented as one.

## Verified current project configuration

- `minSdk = 28` (Android 9)
- `targetSdk = 36`
- Release build is intentionally unsigned.
- CI currently verifies Java unit tests and that an unsigned APK can be produced. It does not test installation or runtime behavior on Android 9–16 devices.
- CI does not decode or render the M10 scenes.

## Latest verified CI run

- GitHub Actions run: [#335](https://github.com/egkonovalov/HTC-Calendar-Widget/actions/runs/48779444834)
- Commit: `a6f36d5c3ac26eacb5bfb48c2fdffdf273b160af`
- Result: all 18 job steps completed successfully, including original asset/scene extraction, preview artifact upload, DEX analysis, JVM tests, unsigned APK build, and artifact upload.
- Original visual reference previews: [HTC-Calendar-original-visual-reference-previews](https://github.com/egkonovalov/HTC-Calendar-Widget/actions/runs/48779444834/artifacts/16518629398)
- Unsigned prototype APK artifact: [HTC-Calendar-Android-9-16-prototype-not-final](https://github.com/egkonovalov/HTC-Calendar-Widget/actions/runs/48779444834)
- Preview archive SHA-256: `e115eda4e43c5bc1f5375a4d118a5f03c1dbe269dcae1170e4a8536b92025b24`
- The prototype APK remains explicitly labelled `prototype-not-final`; it is not the faithful HTC port and has not been device-runtime tested.
- The preview observations and a comparison against the prototype's canvas geometry are recorded in [ORIGINAL_PREVIEW_REFERENCE.md](ORIGINAL_PREVIEW_REFERENCE.md).

## Acceptance gates for a faithful port

A release may be called a faithful HTC port only after all of these are true:

- The original `Calendar_4x4_ListItem.m10`, `Calendar_4x4_ListView.m10`, `Calendar_Grid_ListItem.m10` and `Calendar_4x1.m10` scene data has been decoded or reconstructed from verified source assets.
- The decoded scene hierarchy, object bounds, transforms, textures, fonts, and state changes are documented and mapped to Android views/drawables.
- The month view no longer uses the hand-drawn placeholder Canvas renderer as a substitute for the original HTC scene.
- Original month selection, today highlight, event markers, month navigation, and date tap behavior are tested against reference captures.
- The APK installs and the widget is exercised on Android 9, 11, 13, 14, 15 and 16 (or representative emulators), including permission denial/grant and calendar provider edge cases.

## Current blocker

The M10 outer header is understood, but the scene body and embedded texture codecs are not decoded. Historical M10Tools/Virtuous Ten Studio references confirm that old experimental tools existed; they do not provide a verified source parser that can be built in this repository. See [M10 decoder research](M10_DECODER_RESEARCH.md) and [binary inspection](M10_BINARY_INSPECTION.md).

Until a valid decoder or a verified scene reconstruction is available, changes to the Canvas drawing code can improve a modern replacement widget but cannot turn it into the original HTC port.
