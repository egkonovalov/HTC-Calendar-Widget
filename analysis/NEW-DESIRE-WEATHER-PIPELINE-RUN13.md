# New Desire weather pipeline analysis (run 13)

## Verified source

The decompiled class `defpackage/ir3.java` contains the complete Open-Meteo request and JSON-to-model conversion. The source is preserved in the workflow artifact under `new-desire-relevant-sources/defpackage/ir3.java`.

Request:
- `current=temperature_2m,weather_code,apparent_temperature,relative_humidity_2m,wind_speed_10m,visibility`
- `hourly=temperature_2m,weather_code,is_day`
- `daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset`
- `forecast_days=5`
- `timezone=auto`

Network timeouts are 8 seconds for connect and read. The response is converted into a model `ar3` with city, current temperature, daily high/low, mapped icon ID, raw WMO weather code, hourly forecast, daily forecast, next-day morning forecast, apparent temperature, humidity, wind speed, visibility in km, sunrise and sunset.

## Behaviors recovered from code

- City name is resolved separately using Android `Geocoder` and the device default locale; fallback is `My location`.
- Location lookup checks last-known locations from network, GPS and passive providers and selects the newest timestamp.
- Forecast timezone is taken from `utc_offset_seconds` returned by Open-Meteo.
- Sunrise/sunset determine day/night. If either is missing, local fallback treats hours before 06:00 or from 20:00 as night.
- Hourly forecast starts from the current rounded-down hour and filters out earlier records.
- Daily forecast builds up to four entries starting today, plus a separate list beginning tomorrow.
- A separate morning forecast selects the next day's 09:00 hourly record.
- Visibility is converted from metres to kilometres.
- Temperatures and wind speed are rounded using the app's integer rounding helper.
- WMO weather codes are mapped to New Desire's own icon IDs. The mapping is not HTC's original weather icon mapping and must not be blindly reused for HTC M10 scenes.


## Connection to the original HTC weather scene runtime

The original HTC `WeatherView` code confirms the scene naming contract:

1. Parse the numeric condition ID.
2. Format it as two digits when below 10.
3. Load `s_XX.m10` from the Mode10 asset path.
4. Attach the resulting scene to the forecast-weather scene container.
5. When timeline support is enabled, find `timeline.s_XX` and play marker `In`; otherwise play the scene's `In` marker directly.

Therefore the New Desire WMO-to-AccuWeather ID mapping must resolve to **`Port/s_XX.m10`**, not `weather_m_XX.m10`. The Android adapter's `WmoToHtcWeatherScene` now returns the correct `s_XX.m10` basename, timeline name, and entry marker.



### Shared condition-ID namespace confirmed

The New Desire WMO mapper returns the standard AccuWeather condition IDs consumed by HTC's `StateResources` (the HTC resource switch maps IDs 1..54 to its weather condition labels/icons). The original `WeatherView` then formats that same numeric ID into `s_XX.m10`. Representative verified paths:

| Open-Meteo WMO | Day ID / scene | Night ID / scene |
|---:|---|---|
| 0 (clear) | 1 → `s_01.m10` | 33 → `s_33.m10` |
| 95 (thunderstorm) | 15 → `s_15.m10` | 41 → `s_41.m10` |

This confirms the numeric mapping between New Desire's provider and HTC's legacy condition-scene naming. It does not by itself prove that the legacy M10 v2 scene files can be nested into the newer v14 parent scene.

### Version boundary

The `s_XX.m10` condition scenes recovered from the older MiCode `HtcWeather3DWidget.apk` are **M10 v2**. The four parent/layout scenes from `Widgets+HTC.zip` (`clock_weather_half/small`, `weather_scene`, `weather_full`) are **M10 v14**. The name/marker contract is confirmed in the old HTC Java code, but cross-version loading of v2 condition scenes inside the v14 `FxSceneContainer` has not yet been demonstrated. Keep the two asset sets separate in the adapter and verify compatibility before combining them.

## Important limitations

This is New Desire's weather provider implementation, not the original HTC Sense widget runtime. It can inform a future provider/data adapter, but does not implement HTC Rosie lifecycle, HTC Fusion FX, M10 scene loading, flip-clock timelines, hitboxes, or HTC weather animations.

The original HTC WeatherClock port remains on its own track. Sense4 Weather v0.2.2 remains deferred until the original widget's standalone implementation is complete and tested.

## Next engineering step

Map New Desire's weather-code/icon mapping to the actual original HTC weather scene resources, then document the HTC M10 scene object names and animation timelines. Keep the Android 16 implementation independent of proprietary Rosie classes; do not claim visual/animation parity until a renderer and scene-state engine are implemented and tested.
