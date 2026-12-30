# New Desire weather provider and HTC condition-scene port

## Provider implementation

The Android adapter uses the recovered New Desire Launcher 0.1.23 weather pipeline. It remains independent from Sense4 Weather and legacy HTC weather-provider APIs.

- Reads the newest available last-known location from Android location providers after coarse or fine location permission is granted.
- Resolves a display city through Android Geocoder using the device locale, falling back to the localized “My location” string.
- Requests Open-Meteo current, hourly and daily fields with `timezone=auto` and a five-day forecast, matching the recovered New Desire request field set.
- Uses the provider's current WMO weather code and the recovered New Desire day/night icon-ID mapping.
- Reads current temperature and today's daily high/low, rounds them to integer Celsius values and persists the latest snapshot.
- Determines day/night from the API's sunrise/sunset values, with the same 06:00/20:00 fallback window when those values are missing.
- Keeps the last cached snapshot when a request fails and refreshes when the 30-minute cache expires. Minute ticks now check whether a refresh is due.
- Connects city, condition, current temperature and high/low text to the orientation-specific M10 v14 text controls.
- Applies the original `timeline.weather_type` `position_1`, `position_2` or `position_3` marker based on the longer high/low temperature string.

## Correct animated condition-scene source

The New Desire WMO mapper returns AccuWeather condition IDs. The animated HTC condition scenes for those IDs are the original `Port/s_XX.m10` assets from `HtcWeather3DWidget.apk` (M10 v2):

- The `s_XX` scenes contain the layered cloud, rain, lightning, snow, sun and moon controls.
- Their root timelines expose the `In`, `Rest` and `Out` markers used by the condition animation.
- The Android runtime decodes their parent offsets, XYZ quad vertices, UV orientation and dense/sparse transform tracks.
- The condition scene is fitted into the recovered 480-unit `scenecontainer.forecast_weather_sta` quad in the M10 v14 clock/weather parent.
- The `In` marker plays first. A playback-completion listener then starts the `Rest` marker in looping mode, so the weather effects continue after the entrance animation.

The Canvas bridge reuses decoded bitmaps and samples the original M10 transforms on animation frames. It does not yet reproduce native Fusion FX camera projection, perspective, material/depth sorting or every engine-specific effect.

## Same-release M10 v14 weather-scene investigation

The embedded `com.htc.widget3d.weather-v417057806.apk` from `Widgets+HTC.zip` contains 44 `weather_m_XX.m10` files. CI verified that all 44 use M10 v14, matching the clock/weather parent format.

A structural inspection showed that these are not the animated condition scenes: each exported `weather_m_XX` file has only two controls, a `forecast_*` state timeline with loading-state markers and a `weather_m_XX.pn` image control. They are static forecast/loading thumbnails. They are retained in the build assets for reference and possible static-icon work, but the animated weather renderer deliberately continues to use the `s_XX` M10 v2 scenes. This avoids mistaking a same-version file for the correct runtime behavior.

## Texture coverage

The latest completed all-source test before the current renderer changes reported:

- M10 v14 parent/weather scene extraction: 131 scenes scanned, 121 requested texture names, 177 resolved resources including supplemental assets, 87 unresolved references.
- M10 v2 condition scenes: 152 unique dynamic-image control names; 23 exact basename matches, 98 unresolved, zero ambiguous exact matches.
- No lookalike artwork is substituted for unresolved names.

The M10 v2 texture resolver intentionally requires exact names. Missing artwork remains a visible limitation, especially in some cloud, flare, fog and lightning effects.

## Permission flow

The launcher activity requests coarse/fine location permission. After the permission result it sends an update broadcast to the widget provider. The weather tap opens this permission entry point; it does not launch an unrelated HTC weather application.

## Still not complete

- The condition-scene bridge combines M10 v2 weather animations with the M10 v14 parent container. The coordinate bridge and timeline sampling compile and are unit-tested, but visual parity with the original HTC engine has not been established.
- Some M10 v2 textures remain unresolved; the renderer does not replace them with similar-looking images.
- The renderer is a Canvas implementation, not native Fusion FX. Camera perspective, full depth/material behavior and all native weather effects remain incomplete.
- The widget's process-restart and long-running animation behavior still needs device testing on Android 16.
- No device-side test has been performed on the RugOne Xever 7. CI compilation and unit tests do not prove location permission, network behavior, widget lifecycle or visual correctness on the device.

This is a substantial porting milestone, not a claim that the full HTC 3D clock/weather widget is complete.
