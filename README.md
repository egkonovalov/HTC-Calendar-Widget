# HTC Calendar Widget — Android 9–16 port

This branch is the compatibility/build baseline for the standalone HTC-style calendar widget.

## Android compatibility
- Minimum Android version: Android 9 (API 28).
- Compile SDK: 35.
- Target SDK: 35, for modern Android behavior while retaining compatibility with Android 9–16.
- Calendar data is read through Android Calendar Provider after the user grants calendar permission.

## Current implementation status
The inherited project currently contains the standalone month-grid widget. The original HTC 3D APK depends on proprietary Rosie and HTC Fusion runtime components, so its three original widget modes are **not yet fully ported** in this branch. The next implementation stage is to recreate the month, agenda-list, and agenda-view modes using standard Android AppWidget APIs and the original APK's visual resources.

## Build
GitHub Actions workflow: `.github/workflows/android.yml`.
A successful workflow publishes the debug APK as the `HTC-Calendar-Widget` artifact.
