# HTC Fusion FX — playback API recovered from the original framework

## Source and confidence

The reference is the original `com.htc.fusion.fx.jar` downloaded by workflow `Inspect original HTC 3D clock widget` from the same HTC Sensation ROM snapshot as `HtcClock3DWidget.apk`. The workflow artifact contains JADX-decompiled framework classes and the original clock widget smali. This is stronger evidence than inferring behavior from M10 field values alone.

## Confirmed playback mode enum

The original `com.htc.fusion.fx.FxPlaybackMode` declares:

| Integer | Framework constant | Meaning |
|---:|---|---|
| -1 | `NOT_SET` | No explicit mode |
| 0 | `STOP_AT_END` | Stop at the end |
| 1 | `LOOPING` | Loop |
| 2 | `PING_PONG` | Alternate forward and reverse |

Therefore the M10 wrapper value `PlaybackMode=0x3f800000` (float32 view 1.0) corresponds to enum integer 1 and is **LOOPING**. This mapping is confirmed by the framework enum, not by a guess about the M10 value.

## Confirmed time-map enum

The original `FxTimeMapFunction` declares `LINEAR=0` and easing functions with explicit integer values:

- 1–4: quadratic in/out/in-out/out-in
- 5–8: cubic
- 9–12: quartic
- 13–16: quintic
- 17–20: sine
- 21–24: exponential
- 25–28: circular
- 29–32: elastic
- 33–36: back
- 37–40: bounce

The exact individual names are in the original class and should be carried into the compatibility layer as constants. This proves Fusion FX supports selectable time-map/easing functions. It does **not** prove that the M10 per-key sample's second word is an easing code: in the inspected tracks that word is exactly the frame delta to the next key.

## Confirmed FxTimelineControl contract

The framework exposes native methods:

- `playMarker(name, playbackMode, playbackSpeed, triggerEvent, delayFrames, timeMapFunction)`
- `playFrames(start, end, playbackMode, playbackSpeed, triggerEvent, delayFrames, timeMapFunction)`
- `playWithName(name, start, end, playbackMode, playbackSpeed, triggerEvent, delayFrames, timeMapFunction)`
- `getMarker(name)`, `containsMarker(name)`, `getFrame()`, `setFrame(frame)`, `isPlaying()`, `stop()`
- `freeze()` / `freeze(ratio)`, `thaw()`, `pulseFreeze()`, `setAsync(boolean)`
- playback completion is observable through `getPlaybackCompleteSource()`, whose payload is `FxPlaybackInfo`.

The default convenience overload `playMarker(name)` calls the native API with mode 0, speed 1.0, and event triggering enabled. The default `playFrames(start,end)` uses the same defaults.

`FxPlaybackInfo` contains `name`, `mode`, `playbackSpeed`, `timeMapFunction`, and `playbackResult`. Results are `PLAYBACK_NOTSET=0`, `PLAYBACK_COMPLETED=1`, and `PLAYBACK_INTERRUPTED=2`.

## Original HTC clock/weather code paths observed

The decompiled original `HtcClock3DWidget.apk` confirms that the widget is driven by named Fusion FX controls rather than by static RemoteViews:

- `FxWeatherControls` resolves clock/weather hitboxes, minute/hour flip timelines, date/weather labels, temperature labels, forecast scene container, tilt timeline, information timeline, and weather-type timeline by their control IDs.
- The minute/hour display is delegated to `DigitControl`, which resolves a flip root plus top/bottom digit timelines and invokes `playFrames` / `setFrame` to update the digit transition.
- `WeatherView` resolves a weather-condition scene and invokes its `In` marker. For the sunny condition, it can additionally invoke the `sunlight` timeline's `weather_overlay_light` marker.
- Temperature label layout is selected by calling `playMarker` on the weather-type timeline with `position_1`, `position_2`, or `position_3`, according to the displayed temperature string length.
- Weather visibility and error-state handling are separate from the scene animation; the original code has explicit no-weather/error text paths.

These call sites establish the operational pattern for the compatibility layer: locate named controls, update text/visibility, and explicitly play named markers or frame ranges. Merely reconstructing the M10 hierarchy is insufficient; the Android host must reproduce these control lookups and event triggers.


## Newly identified field correlation (candidate, not yet proven)

The native library's exported/mangled symbols confirm that `FxTimelineControl` calls carry both a `PlaybackMode` enum and an `Interpolate::Function` enum. The Java API's final `playMarker` / `playFrames` / `playWithName` argument is the time-map function, and `FxPlaybackInfo` reports it as `timeMapFunction`.

In the decoded M10 controls, `PlaybackState` is consistently stored as float32-view `30.0`. The framework's `FxTimeMapFunction` assigns integer `30` to `EASE_OUT_ELASTIC`. This is a meaningful numeric correlation and a candidate explanation for the M10 field, but the property name differs and no native loader mapping has yet been recovered. Therefore do **not** decode `PlaybackState` as `EASE_OUT_ELASTIC` in production code until the serialized-property-to-native-field mapping is confirmed.

The native timeline method signature also shows that easing is a timeline playback argument, not the second word in each M10 key sample. That second word remains independently validated as the frame delta to the next key.

## What remains unknown

1. The semantics of the varying M10 `Enabled` wrapper values. They are not ordinary booleans, and the inspected public Java API does not expose a corresponding getter.
2. The meaning and units of M10 `PlaybackSpeed`, `Duration`, and `TimelineDuration`. The framework method accepts a float playback-speed argument, but the asset values alone do not prove the units or the conversion used by the native loader.
3. The mapping from M10 marker type integers to event dispatch categories.
4. Whether the newer New Desire M10 v14 scenes preserve all control IDs and trigger logic from the stock HTC APK. The stock APK code is a reference for behavior, not proof of binary compatibility with the newer scenes.
5. Native renderer compatibility: `FxObject` loads `libmode10fx.so`; the original framework checks exact native version 1.1821.1. The legacy library depends on Android private/system libraries and cannot be assumed to load on Android 16.

## Porting consequence

Implement the widget's behavior behind a renderer-independent control interface first:

- `findControl(name)`
- `setText(name, value)`
- `setVisible(name, visible)`
- `playMarker(name, mode, speed, triggerEvent, delayFrames, timeMapFunction)`
- `playFrames(name, start, end, ...)`
- playback-completion callback

Then bind the recovered M10 assets to that interface. This preserves original HTC event logic while allowing a new Android 16 renderer to replace the unavailable legacy native engine. Do not add Sense4 Weather at this stage.
