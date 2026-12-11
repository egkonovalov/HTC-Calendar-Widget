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

- GitHub Actions run: [#331](https://github.com/egkonovalov/HTC-Calendar-Widget/actions/runs/48779025822)
- Commit: `d35e78744ed05abb9975dd09e8a07b421e1991fe`
- Result: all 14 build, analysis, test, verification, and upload steps completed successfully.
- Unsigned prototype artifact: [HTC-Calendar-Android-9-16-prototype-not-final](https://github.com/egkonovalov/HTC-Calendar-Widget/actions/runs/48779025822/artifacts/16519119562)
- SHA-256 of the uploaded artifact archive: `462e022260c18377b64d8c335107416d7276ad8aaf8f8aaca0d90eea29faf11b`
- SHA-256 recorded for the APK itself: `92ccf170b9f8ce3011c2e3347f51fe8afca528193f986b44065e867afa098f8c`
- The artifact name explicitly says `prototype-not-final`; this is not the faithful HTC port and has not been device-runtime tested.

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
