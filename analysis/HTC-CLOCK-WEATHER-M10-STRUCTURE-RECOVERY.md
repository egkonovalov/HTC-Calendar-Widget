# Original HTC 3D clock/weather scene recovery — 2026-12-30

## Source and validation

The analysis uses the original HTC `HtcClock3DWidget.apk` extracted from the successful GitHub Actions artifact `htc-clock3d-original-source` (run 52733736999, artifact 18232514781). The original scene files are retained byte-for-byte under `decoded/assets/Port/` in that artifact.

The repository's M10 record parser was applied directly to the two primary scenes:

| Scene | Bytes | Structural records | Property bags / named controls |
|---|---:|---:|---:|
| `clock_weather.m10` | 707,624 | 50,260 | 108 |
| `Clock_Weather_4x1.m10` | 800,308 | 52,357 | 105 |

Both parse successfully using the validated `!01m` v2 header, packed record sizes, four-byte alignment, and HTC property-bag format. This is a real structural decode, not just a header scan.

## Recovered object inventory

### Main `clock_weather.m10`

- 95 `FxTimelineControl` records.
- 10 `FxTextLabel` controls:
  - `textlabel.weatherclock_tempHi`
  - `textlabel.weatherclock_templow`
  - `textlabel.weatherclock_H`
  - `textlabel.weatherclock_L`
  - `textlabel.weatherclock_todaytemp`
  - `textlabel.weatherclock_date`
  - `textlabel.info`
  - `textlabel.weatherclock_cityname`
  - `textlabel.weatherclock_noweather`
  - `textlabel.weatherclock_weather`
- Two hitboxes: `button.clock.hitbox`, `button.weather.hitbox`.
- One scene container: `scenecontainer.forecast_weather_state` (its class GUID remains unresolved in this decoder).

The named timeline controls include `timeline.flip_minute`, `timeline.flip_hour`, `timeline.tile_flip_anim`, `timeline.tiltanim`, `timeline.weather_type`, and `timeline.info`. The digit assembly repeats top/bottom tiles with `timeline.center`, `timeline.first`, `timeline.second`, `timeline.am_pm`, and numbered top/bottom timelines.

### `Clock_Weather_4x1.m10`

- 95 `FxTimelineControl` records.
- Seven text labels: `textlabel.info`, `textlabel.weatherclock_noweather`, `textlabel.weatherclock_cityname`, `textlabel.weatherclock_weather`, `textlabel.temp_H`, `textlabel.weatherclock_todaytemp`, `textlabel.weatherclock_date`.
- The same clock and weather hitboxes.
- The same weather forecast scene container.

## Animation metadata recovered

The native transform/property records on the flip timelines expose:
- `TimelineDuration = 619` frames,
- `FramesPerSecond = 30`,
- `PlaybackMode = 1`,
- marker `tilt` at frame 10 (for the flip timelines).

The `weather_type` timeline has three markers named `position_1`, `position_2`, and `position_3`, each at frame 10. The `info` timeline has no markers in this scene. Raw keyframe payloads are still retained as binary; their interpolation/value encoding has not yet been decoded, so this does not yet reproduce the flip animation.

## Scene texture references

The M10 files contain UTF-16LE references to:
- `clock_weather_am.png`
- `clock_weather_pm.png`
- `clock_weather_tile_shodow.png`
- `fogLow.png`
- `fogHigh.png`
- `fall_snowflake.png`
- `weather_my_location.png`

These are references, not extracted images. The referenced assets were not found in the clock APK's extracted `assets/Port` directory; the next pass must resolve their owning HTC resource packages (Rosie/Fusion/weather packages) and preserve the exact original files.

## What this establishes / what remains

Established:
1. The two primary original clock/weather scenes have a decodable node hierarchy and 213 named controls combined.
2. Clock face flip timelines, weather-state timeline, city/weather labels, temperature labels, date, and both tap hitboxes are identified by their original names.
3. The scene stores 30 fps timeline metadata and named animation markers.

Not yet established:
1. Complete numeric property decoding for every scene node and parent/world transform composition.
2. Keyframe curve and texture payload decoding.
3. Scene-container child scene bindings and weather-state transitions.
4. A faithful Android renderer and its visual equivalence to HTC Sense.

No Sense4 Weather provider has been integrated. The port remains in stage 1; the existing Android AppWidget shell is not the recovered visual widget.
