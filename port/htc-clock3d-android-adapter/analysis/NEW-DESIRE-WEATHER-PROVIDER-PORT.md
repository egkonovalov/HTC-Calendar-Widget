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
- Preserves the M10 v2 control-parent offsets so nested cloud, rain, lightning, snow and moon layers inherit their original transforms.
- Preserves each M10 v2 quad's original UV coordinates as well as its XYZ vertices. The audited weather quads use two exact UV orientations (normal and vertically flipped); the renderer maps bitmap source corners through those values instead of assuming every image is upright.
- Decodes the original M10 v2 dense and sparse animation tracks for Position, Scale, Rotation and Opacity. The 1,032 raw transform tracks audited across the mapped condition scenes fit the two recovered layouts: value-only samples indexed by frame, or sparse frame/delta/value records. Sparse frame deltas are internally consistent.
- Runs each selected condition scene from its original `In` marker through the next distinct marker (`Rest`) and forwards the sampled child-control frames into the weather-scene renderer.
- Resolves additional M10 v2 image names only by exact APK resource basename. The latest all-source test build maps 54 of 152 unique dynamic-image names without ambiguous matches. The scan includes the original clock, weather, wallpaper, idle-screen, provider, launcher, HTC resource and framework APKs; the remaining unresolved names have no exact basename match, so no substitute artwork is assigned. Representative per-scene coverage: `s_01` 10/12, `s_15` 6/11, `s_33` 1/1, `s_41` 25/32, `s_44` 8/8.
- Selects the `s_XX.m10` asset from the New Desire condition ID and composites its image layers into the original v14 `scenecontainer.forecast_weather_sta` quad using the recovered 480-unit container and parent transform.
- Plays the selected scene's topmost timeline ancestor from `In` through the next distinct marker (`Rest`), samples its dense/sparse transform tracks and applies those samples while drawing directly into the transformed container. The renderer reuses decoded bitmaps across frames and avoids allocating an intermediate 480x480 bitmap on every animation tick.

## Permission flow

The launcher activity requests coarse/fine location permission. After the permission result it sends an update broadcast to the widget provider. The widget weather tap opens this permission entry point; it does not launch an unrelated HTC weather application.

## Still not complete

- The v2-to-v14 container bridge uses the recovered 480-unit container geometry and transform. The recovered scene tracks and introductory marker animation are sampled by the Canvas bridge, but persistent Rest-state loops, all nested timeline scheduling and native Fusion FX effects/depth behavior are not yet equivalent to HTC's engine.
- The condition scene composition and Android adapter have passed CI compilation and unit-test checks. It has not yet been visually compared against native HTC output on the RugOne device.
- Some M10 v2 image names remain unresolved by exact APK basename matching (no lookalike substitution is made). Current coverage for the mapped scenes is recorded in the texture-resolution report packaged with the APK.
- The Canvas renderer is still not native Fusion FX: it does not yet provide the original HTC camera, perspective, material/depth pipeline or all weather effects.
- No device-side test has been performed. CI compilation and unit tests are necessary but do not prove location permission, network behavior, widget process lifecycle or visual correctness on Android 16.

This is a provider/data integration milestone, not a claim that the full HTC 3D weather widget is complete.
