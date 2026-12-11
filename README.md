# HTC Calendar Widget — Android 9–16 port

Standalone Android widget project targeting Android 9–16, based on analysis of the original HTC Calendar package.

## Compatibility target
- Minimum Android: 9 (API 28).
- Compile SDK / target SDK: 36 (Android 16).
- Calendar data is read through the public Android Calendar Provider after the user grants calendar permission.
- Release output is intentionally unsigned so the device owner can sign it.

## Original HTC widget modes identified
1. Month view — original provider `.MonthViewWidget`, 4×4.
2. Agenda list — original provider `.AgendaListWidget`, 4×4.
3. Compact agenda — original provider `.AgendaWidget`, 4×1.

## Important status: original scene port is not complete

The source APK uses HTC Rosie and HTC Fusion FX runtime components. Those classes are not part of modern Android. The current Android implementation is a compatibility scaffold using standard AppWidget and Calendar Provider APIs; it is **not yet a faithful port of the original HTC 3D scenes**.

The original scene payloads are proprietary `.m10` binaries. Their outer header has been inspected, but the scene graph, transforms, materials and embedded texture payloads have not yet been decoded. No generic layout should be described as the completed original widget.

The original APK's SHA-256, package metadata, scene inventory and extraction procedure are recorded in:
- [Original APK source intake](docs/ORIGINAL_APK_SOURCE_INTAKE.md)
- [Original APK asset inventory](docs/original-apk-inventory.json)
- [M10 decoder research](docs/M10_DECODER_RESEARCH.md)

The source binary itself must be present locally as `htccalendarwidgets3d.apk` before running:
```bash
python3 tools/extract_original_htc_assets.py htccalendarwidgets3d.apk
```
This copies the original PNG assets and M10/R10 scene files byte-for-byte into the working tree. It does not decode M10.

## CI build

GitHub Actions runs JVM regression tests and builds:
`app/build/outputs/apk/release/app-release-unsigned.apk`

The artifact is named `HTC-Calendar-Widget-Android-9-16-unsigned`. A successful CI build confirms that the current scaffold compiles; it does **not** mean the original HTC scene engine has been ported.
