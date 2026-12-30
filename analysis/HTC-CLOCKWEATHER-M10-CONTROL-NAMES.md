# HTC ClockWeather M10 v14 — control-name map

## Scope

The names below are read from the property bags of the exact embedded HTC assets `clock_weather_half.m10` and `clock_weather_small.m10` (M10 v14). They are the names the Android 16 compatibility layer must resolve. The older reference `FxWeatherControls` class from the MiCode HTC APK uses a previous naming scheme without orientation suffixes; do not copy those strings unchanged.

## Shared controls

| M10 v14 control name | Native class | Role established by name / original call path |
|---|---|---|
| `button.clock.hitb` | FxHitbox | Clock interaction hitbox |
| `button.weather.hitb` | FxHitbox | Weather interaction hitbox |
| `timeline.tiltan` | FxTimelineControl | Clock tilt parent timeline |
| `timeline.flip_minu` | FxTimelineControl | Minute flip root |
| `timeline.tile_flip_anim_minu` | FxTimelineControl | Nested minute flip animation |
| `timeline.flip_ho` | FxTimelineControl | Hour flip root |
| `timeline.tile_flip_anim_ho` | FxTimelineControl | Nested hour flip animation |
| `Clock_weather_type` | FxTimelineControl | Parent weather-type control (case is significant) |
| `timeline.info` | FxTimelineControl | Information timeline |
| `timeline.weather_type` | FxTimelineControl | Weather-position / visibility timeline |
| `scenecontainer.forecast_weather_sta` | FxSceneContainer | Scene container for the forecast-weather scene |

## Orientation-specific text labels

Both M10 variants contain separate `_l` and `_p` text-label controls:

| Landscape | Portrait | Purpose |
|---|---|---|
| `textlabel.info_l` | `textlabel.info_p` | Info label |
| `textlabel.weatherclock_cityname_l` | `textlabel.weatherclock_cityname_p` | City name |
| `textlabel.weatherclock_weather_l` | `textlabel.weatherclock_weather_p` | Current condition text |
| `textlabel.weatherclock_noweather_l` | `textlabel.weatherclock_noweather_p` | No-weather / unavailable state |
| `textlabel.weatherclock_date_l` | `textlabel.weatherclock_date_p` | Date |
| `textlabel.weatherclock_todaytemp_l` | `textlabel.weatherclock_todaytemp_p` | Current temperature |
| `textlabel.weatherclock_H_l` | `textlabel.weatherclock_H_p` | High-temperature indicator |

The small scene includes the same labels, but its portrait controls are serialized in a different order. Resolve controls by exact name, never by array position.


## Forecast weather scene slot

The `scenecontainer.forecast_weather_sta` node is confirmed as `FxSceneContainer` (GUID `dfe642e7-c66f-4170-bd36-cb5153e60a5f`). It is not a passive placeholder: its own Position and Scale tracks animate the weather-scene slot, and its marker list contains `In`, `Rest`, and `Out`. The older HTC `WeatherView` code uses the `FxSceneContainer.setScene(...)` API and plays the child scene's `In` marker. This gives the port a concrete parent/child model: the v14 clock/weather layout owns the animated container; the selected `s_XX.m10` condition scene is the child asset.

The child condition scenes come from the legacy HTC Weather 3D Widget APK and are M10 v2, while the parent container is in the M10 v14 clock layout. The file and API contracts line up, but the Android port still needs to reproduce this nested-scene behavior and verify the cross-version data interpretation; no native runtime is being assumed.

## Differences from the older Java control helper

The old `FxWeatherControls` source queried names such as `button.clock.hitbox`, `timeline.flip_minute`, `timeline.flip_hour`, `timeline.tiltanim`, and labels without orientation suffixes. The v14 resources instead use shortened hitbox and timeline names plus explicit `_l` / `_p` label variants.

This is a resource/runtime version difference, not a reason to silently apply prefix matching. The compatibility layer should select the orientation-specific exact names from the current M10 asset.

## Porting implications

- Keep separate name maps for `clock_weather_half` and `clock_weather_small` if later scene analysis shows differences.
- Select `_l` or `_p` based on the rendered widget orientation.
- Use the exact root timelines and their nested animation controls; parent-child nesting does not prove automatic playback.
- The forecast container GUID `dfe642e7-c66f-4170-bd36-cb5153e60a5f` is now mapped to `FxSceneContainer` using the native Fusion FX registration string table. The adjacent GUID `6e1188c0-8340-47d3-b6b9-2d4c059d1256` maps to `FxCellSceneContainer`.
- The original weather code's condition scene contract is separate: it loads `s_XX.m10`, finds `timeline.s_XX`, and plays marker `In`.

