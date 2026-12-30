# New Desire weather provider port into HTC Sense clock adapter

## Implemented

The Android adapter now has a standalone provider implementation based on the recovered New Desire Launcher 0.1.23 pipeline. It remains independent from Sense4 Weather and the legacy HTC weather-provider APIs.

- Reads the newest available last-known location from Android location providers after the user grants coarse or fine location access.
- Resolves a display city through Android Geocoder using the device locale, falling back to the localized “My location” string.
- Requests Open-Meteo current, hourly and daily fields with `timezone=auto` and a five-day forecast, matching the recovered New Desire request field set.
- Uses the provider's current WMO weather code and the recovered New Desire day/night icon-ID mapping.
- Reads current temperature and today's daily high/low, rounds them to integer Celsius values and persists the latest snapshot.
- Determines day/night from the API's sunrise/sunset values, with the same 06:00/20:00 fallback window when those values are missing.
- Refreshes at most every 30 minutes and keeps the last cached snapshot when a request fails.
- Connects city, condition, current temperature and high/low text to the orientation-specific M10 v14 text controls.
- Applies the original `timeline.weather_type` `position_1`, `position_2` or `position_3` marker based on the longer high/low temperature string.
- Decodes the legacy M10 v2 `s_XX.m10` weather condition scenes into the Android runtime scene model. Four-vertex XYZUV payloads are decoded as four five-float vertices; the renderer uses the recovered XYZ coordinates and the original bitmap corner order.
- Preserves the M10 v2 control-parent offsets so nested cloud, rain, lightning, snow and moon layers inherit their original static transforms.
- Resolves additional M10 v2 image names only by exact APK resource basename. The latest build resolves 21 of 152 unique dynamic-image names without ambiguous matches. Representative per-scene coverage: `s_01` 10/12, `s_15` 6/11, `s_33` 1/1, `s_41` 25/32, `s_44` 8/8.
- Selects the `s_XX.m10` asset from the New Desire condition ID and composites its static image layers into the original v14 `scenecontainer.forecast_weather_sta` quad using the recovered 480-unit container and parent transform.

## Permission flow

The launcher activity requests coarse/fine location permission. After the permission result it sends an update broadcast to the widget provider. The widget weather tap opens this permission entry point; it does not launch an unrelated HTC weather application.

## Still not complete

- M10 v2 condition scenes are now statically composited into the v14 forecast container. Their original animated Keyframes payloads are still retained as raw data and are not yet sampled, so clouds, rain, lightning and snow do not yet reproduce the original animated motion.
- The v2-to-v14 container bridge uses the recovered 480-unit container geometry and transform, but has not yet been compared against the native Fusion FX output on a device. It is a verified-asset Canvas bridge, not native Fusion FX scene attachment.
- The Canvas renderer is still not native Fusion FX: it does not yet provide the original HTC camera, perspective, material/depth pipeline or all weather effects.
- No device-side test has been performed. CI compilation and unit tests are necessary but do not prove location permission, network behavior, widget process lifecycle or visual correctness on Android 16.

This is a provider/data integration milestone, not a claim that the full HTC 3D weather widget is complete.
