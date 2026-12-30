# New Desire Launcher — HTC calendar code inventory

- Source APK: New Desire Launcher 0.1.23 RU, decoded by apktool.
- Decoded DEX: 1 smali root, 4,615 smali files.
- Calendar evidence: 22 classes contain relevant identifiers/API references after scanning bytecode text, not class names.
- APK is R8-obfuscated; original descriptive class names do not survive.
- This is launcher-side calendar integration and widget catalogue evidence. It is not proof that the launcher embeds the original HTC widget APK providers.

## Confirmed widget catalogue

Class `Lq23;` constructs three `Lye2;` metadata entries for package `htccalendarwidgets3d`:

| Widget identifier | Launcher label | Span |
|---|---|---:|
| `monthview` | Calendar | 4×4 |
| `agendalist` | Calendar | 4×4 |
| `agendaview` | Calendar | 4×1 |

These correspond exactly to the three requested HTC calendar widget variants.

## Relevant launcher-side code

- `Lq23;` — widget catalogue construction; contains the package and three widget identifiers above.
- `Lye2;` — metadata model storing package, widget identifier, label and layout/preview resource identifiers.
- `Lur;` — calendar-provider access, permission checks and CalendarContract query helpers.
- `Lrf;` — event-instance query/parsing helpers, including date/time boundaries and event fields.
- `Lyr;` — reads available calendars from `CalendarContract.Calendars`, including account/display-name/color metadata.
- `Lxp2;` and `Ldn2;` — load original `s3cal_*` drawable assets by resource name for the launcher-side calendar artwork.
- `Lye2;` / `Lq23;` catalogue metadata identifies the actual widget package as external: `htccalendarwidgets3d`.

## Porting conclusion

The launcher APK is a host/catalogue and source of additional artwork/metadata; it does not expose original HTC widget provider class names in its DEX. The actual original widget implementation must therefore be taken from the separate original package `original/htccalendarwidgets3d.apk` already present in this repository, not reconstructed from launcher preview code.

Use the launcher's confirmed widget identifiers and layout spans as a compatibility cross-check. Port the original APK's month-grid and agenda behavior into the Android 9–16 host while reusing the launcher/original HTC artwork. Do not treat launcher-side Compose preview rendering as the original widget implementation.
