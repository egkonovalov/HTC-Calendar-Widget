# Original HTC Calendar APK — source intake

- Original file: `original/htccalendarwidgets3d.apk`
- Repository branch: `feature/true-htc-original-port`
- Package: `com.htc.htccalendarwidgets`
- Version: `3.0.2118332464.140764`
- Size: `1,521,627` bytes
- SHA-256: `788cccd95c11cef530cf895e8ef147f11391761f4baca2d400d2f51ffe66311c`
- Android manifest minSdk/targetSdk: 10 / 10
- Git blob SHA: `dcc88a67eadec3dbc66f8022a16a6d9ba89903b0`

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

**The original binary is present in this repository** at `original/htccalendarwidgets3d.apk`; it is not necessary to upload it again. Its recorded size, package version, SHA-256 and Git blob SHA identify the exact source. The GitHub Actions workflow extracts its original PNG artwork, preview references, and M10/R10 scene files byte-for-byte.

The remaining blocker is not source intake: the HTC Rosie/Fusion runtime is absent from the APK and the proprietary M10 scene payload has not been decoded. The current Android project is therefore a compatibility prototype, not a faithful original-scene port. Do not label its APK as a completed port until the scene reconstruction and Android runtime validation gates in `PORT_STATUS.md` pass.
