# New Desire weather provider and HTC clock weather scene

## Provider implementation

The Android adapter uses the recovered New Desire Launcher 0.1.23 weather pipeline. Sense4 Weather is not connected.

- Reads the newest last-known fix from the original New Desire provider set: network, GPS and passive; it does not request a fresh location.
- Resolves a display city through Android Geocoder using the device locale, falling back to the localized “My location” string.
- Requests Open-Meteo current, hourly and daily fields with `timezone=auto` and a five-day forecast, matching the recovered New Desire request field set.
- Uses the provider's current WMO code with the exact recovered New Desire WMO-to-icon-ID mapping. The display condition name is resolved from the original `zq3` icon-ID table; Russian labels are loaded at runtime from the exact `assets/lang/ru.txt` file extracted from the same New Desire 0.1.23 APK, so day/night labels follow the selected icon ID rather than a generic WMO description.
- Reads current temperature and today's daily high/low values, rounds them to integer Celsius values and persists the latest snapshot.
- Determines day/night using the API `utc_offset_seconds` and the current local time at the weather location, comparing it with the first sunrise/sunset values. If either solar time is unavailable, it uses the original 06:00/20:00 fallback window.
- Connects city, condition, current temperature and high/low text to the orientation-specific M10 v14 text controls.
- Applies the original `timeline.weather_type` `position_1`, `position_2` or `position_3` marker based on the longer high/low temperature string.
- Checks weather freshness on minute ticks and follows the original `update_minutes` choices (15, 30, 60, 120 or 240 minutes); this port deliberately overrides the original 60-minute default with the requested 30-minute default. Network/location failures use a 15-minute retry backoff.

## Correct clock-widget weather scene

The clock widget's original M10 v14 scene contains a single weather container named `scenecontainer.forecast_weather_sta`. Its own markers are `In`, `Rest` and `Out`. The matching embedded `com.htc.widget3d.weather-v417057806.apk` from `Widgets+HTC.zip` contains 44 M10 v14 `weather_m_XX.m10` scenes.

- New Desire's WMO-to-icon mapping returns the AccuWeather condition ID; the same ID selects `weather_m_XX.m10`.
- Each `weather_m_XX` scene is a 120-unit static icon scene. Its image control is named `weather_m_XX.pn`; the loading-state controller has its own `unloaded_*` and `loading_*` markers.
- The icon's opacity track reaches full visibility at frame 30. The renderer samples the image control at that loaded frame.
- The matching HTC medium icon resource family is `common_m_weather_XX.png`. The texture extractor maps the same condition ID from `weather_m_XX.pn` to `common_m_weather_XX.png`; this is an ID-and-size-family mapping, not a visual lookalike substitution.
- The child scene's 120-unit quad is scaled into the parent's 480-unit container. The parent container's full M10 transform is applied.
- The parent container plays its original `In` marker and then loops its `Rest` marker. The image itself remains static, as indicated by the parent control's `forecast_weather_sta` name.

The older `Port/s_XX.m10` scenes from the separate legacy `HtcWeather3DWidget.apk` contain layered weather effects, but they are M10 v2 and do not match this v14 static clock-widget container. They are kept in CI analysis only and are not packaged or used by the clock runtime.

## Active clock-runtime binding (2026-12-31)

The AppWidget runtime now selects the v14 static icon scene by the recovered New Desire icon ID:
`weather_m_XX.m10` from `htc_m10_weather/`. It samples the child scene at frame 30, where the original `FxDynamicImage` has reached its loaded/full-opacity state, then draws that 120-unit icon through the parent `scenecontainer.forecast_weather_sta` transform into the 480-unit container.

The older `WmoToHtcWeatherScene` / `Port/s_XX.m10` mapping is retained only as legacy weather-widget research and is no longer the clock AppWidget's condition-scene path. The clock's static icon must not receive the legacy scene-wide `In` marker or the legacy `sunlight/weather_overlay_light` animation.

## Rendering and remaining limits

- M10 v14 parent scenes and all 44 matching weather icon scenes are decoded and exported to Android runtime JSON.
- The Canvas renderer draws the weather image control using the recovered quad geometry, the 120-to-480 scene scale and the parent container transform.
- The renderer is not native Fusion FX. Full native camera perspective, material/depth sorting and all engine-specific effects are not reproduced.
- The weather icon in this clock widget is static; the animated `weather_scene.m10` used by the separate full weather widget is not being substituted into the clock's static forecast container.
- The legacy v2 scene/texture extraction remains an analysis artifact only. It is not part of the installed widget's runtime assets.

## Texture coverage

The latest completed all-source M10 v14 extraction before the static-icon aliases reported 121 requested texture names, 177 resolved resources including supplemental assets, and 87 unresolved references. The runtime now generates 44 same-ID aliases from `weather_m_XX.pn` to `common_m_weather_XX.png`; CI requires all 44 aliases and verifies the `weather_m_01` loaded-frame opacity. Missing non-icon artwork is not replaced with guessed images.

## Permission flow

The launcher activity requests coarse/fine location permission. After the permission result it sends an update broadcast to the widget provider. The weather tap opens this permission entry point; it does not launch an unrelated HTC weather application.

## Not yet device-verified

- CI compilation and JVM tests do not prove visual correctness on the RugOne Xever 7.
- The weather icon, 3D digit flips, parent container transitions, location permission and Android 16 widget lifecycle still require an on-device test.
- The current Canvas bridge is a functional host/rendering implementation, not a complete native Fusion FX recreation.
