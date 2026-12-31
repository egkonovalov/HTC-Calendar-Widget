# HTC Clock Weather Texture Audit

Date: 2026-12-31
Branch: `port/new-desire-clock-weather`

## Verified

- All 40 original clock weather scenes `s_XX.m10` are extracted and packaged as Android runtime JSON assets.
- The WMO-to-HTC scene mapping references 24 of those scenes.
- In the source-only build, 34 of the 40 unique `FxDynamicImage` texture names used by those 24 scenes resolve to packaged original HTC textures. The six missing layers are now deterministically reconstructed as transparent PNG substitutes for the build.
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

No exact matches for these six names were found in the audited original packages. Per the user's instruction to recreate missing artwork if no source can be found, the build now generates six deterministic transparent PNG substitutes with the original control keys. The generated files are explicitly marked `RECONSTRUCTED` in `texture-map.json`, carry SHA-256 hashes, and are not represented as original HTC artwork. The substitutes use a soft cloud silhouette, translucent falling-drop streaks, and three distinct shower particle patterns. This restores texture resolution for all six control names, but their appearance is an approximation, not a bit-faithful recovery of HTC's artwork.

## Acceptance boundary

This is a successful source/build/test milestone, **not a completed or device-verified port**. Do not label the widget fully complete until the six original source textures are recovered (or the user explicitly accepts documented substitutes) and the assembled APK is tested on the target Android device. Sense4 Weather remains disconnected until the standalone New Desire implementation is complete.
