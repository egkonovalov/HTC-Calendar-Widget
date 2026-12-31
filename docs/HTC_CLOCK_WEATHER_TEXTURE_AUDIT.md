# HTC Clock Weather Texture Audit

Date: 2026-12-31
Branch: `port/new-desire-clock-weather`

## Verified

- All 40 original clock weather scenes `s_XX.m10` are extracted and packaged as Android runtime JSON assets.
- The WMO-to-HTC scene mapping references 24 of those scenes.
- In the current debug APK, 34 of the 40 unique `FxDynamicImage` texture names used by those 24 scenes resolve to packaged original HTC textures.
- Numbered-name aliases `cloud_1`, `cloud_7`, and `sun 2` are now explicit and covered by unit tests. The aliases point to exact resources `cloud_01.png`, `cloud_07.png`, and `sun.png`; no fuzzy/nearest-image substitution is used.
- The full CI run #685 passed: scene extraction, texture extraction, Python regression tests, native runtime trace, JVM unit tests, and Android debug APK assembly.

## Remaining source assets

These six texture names are used by the WMO-reachable original scenes but have no exact source image in the audited original packages:

| Texture control | Scenes |
|---|---|
| `cloud_08` | `s_38`, `s_40` |
| `raindrop_roll` | `s_41`, `s_42` |
| `raindrop_roll_streak` | `s_41`, `s_42` |
| `showers_03` | `s_12`, `s_15`, `s_16`, `s_18`, `s_26`, `s_39`, `s_40`, `s_41`, `s_42` |
| `showers_05` | same scenes as `showers_03` |
| `showers_06` | same scenes as `showers_03` |

The audit included `HtcWeather3DWidget.apk`, `HtcClock3DWidget.apk`, `com.htc.resources.apk`, `NewDesireLauncher.apk`, `HtcWeatherWallpaper.apk`, `IdleScreen_Weather.apk`, `Weather.apk`, `WeatherLiveWallpaper.apk`, `WeatherProvider.apk`, `HtcWidget3DWeather.apk`, and every APK inside `Widgets-HTC.zip`.

No exact matches for these six names were found. They are deliberately not mapped to visually similar images. The renderer therefore omits only the unavailable layers while preserving other resolved layers in those scenes.

## Acceptance boundary

This is a successful source/build/test milestone, **not a completed or device-verified port**. Do not label the widget fully complete until the six original source textures are recovered (or the user explicitly accepts documented substitutes) and the assembled APK is tested on the target Android device. Sense4 Weather remains disconnected until the standalone New Desire implementation is complete.
