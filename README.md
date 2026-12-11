# HTC Calendar Widget — Android 9–16 port

Standalone Android widgets recreating the three main HTC calendar modes with standard Android AppWidget and Calendar Provider APIs.

## Compatibility
- Minimum Android: 9 (API 28).
- Compile SDK / target SDK: 36 (Android 16).
- Android Gradle Plugin: 8.10.1; Gradle: 8.11.1.
- Calendar content is read only after the user grants the Android calendar permission.

## Widget modes now implemented
1. **Month view** — Russian Monday-first month grid, month navigation, current-day highlight, event-day markers and HTC-inspired smoked-glass styling.
2. **Agenda list** — upcoming calendar events in a scrollable-height widget list, with title, date/time and location.
3. **Compact agenda** — nearest upcoming event in a narrow widget layout.

The three providers are independent launcher widgets. Add them from the launcher's widget picker. Tapping an agenda widget opens the permission flow if calendar access has not yet been granted.

## Important limitation
The original `htccalendarwidgets3d.apk` uses proprietary HTC Rosie and HTC Fusion scene components. This branch replaces those runtime dependencies with standard Android widgets; it does not execute the original proprietary 3D scene engine. The layouts are a functional port/recreation, not a byte-for-byte transplant of HTC's 3D rendering.

## Build
GitHub Actions workflow: `.github/workflows/android.yml`.
Successful runs publish the debug APK artifact named `HTC-Calendar-Widget-Android-9-16`.
