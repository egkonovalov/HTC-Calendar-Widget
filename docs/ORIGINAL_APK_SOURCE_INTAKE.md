# Original HTC Calendar APK — source intake

- Original file: `htccalendarwidgets3d.apk`
- Package: `com.htc.htccalendarwidgets`
- Version: `3.0.2118332464.140764`
- Size: `1,521,627` bytes
- SHA-256: `788cccd95c11cef530cf895e8ef147f11391761f4baca2d400d2f51ffe66311c`
- Android manifest minSdk/targetSdk: 10 / 10

## Original widget providers

The binary resource `res/xml/widget.xml` declares three HTC Rosie widgets:
- `monthview` → `.MonthViewWidget`
- `agendalist` → `.AgendaListWidget`
- `agendaview` → `.AgendaWidget`

## Original scene files

The APK contains HTC Fusion scene resources under `assets/scenes/qhd/`, including:
- `port/Calendar_4x4_ListView.m10`
- `port/Calendar_4x4_ListItem.m10`
- `port/Calendar_Grid_ListItem.m10`
- `port/Calendar_4x1.m10`
- `port/Agenda_ListView.m10`
- `Agenda_Header_ListItem.m10`
- `Agenda_ListItem.m10`

The matching R10 files are XML string/resource sidecars. For example, the 4x4 list-view sidecar contains the original sample labels JAN, 24, Jan 2011 and weekday strings SAT, FRI, THU, WED, TUE, MON, SUN. The 4x4 list-item sidecar has 126 numeric string entries repeating the sequence 26, 26, 16; their semantics are not yet established.

## Compatibility findings

The original APK depends on HTC-only runtime classes and permissions/features, including Rosie widgets and Fusion FX scene classes. A plain rebuild against modern Android SDKs cannot load those scenes without replacing or porting that runtime. The APK's own provider declarations and visual assets are the source of truth; generic replacement layouts are not an acceptable final port.

## Intake status

The source APK has been inspected in the working environment. Its SHA-256 is recorded above for verification. This repository currently contains the Android port scaffold and this analysis record; the binary APK and proprietary M10 scene payloads still need to be added as binary repository assets before GitHub Actions can build a faithful resource-backed port.
