# HTC M10 v14 — raw timeline field audit

## Scope

This audit uses the four original scenes decoded by successful GitHub Actions run #32 (commit `6c74ff06b93143426854f30f32b07c671a132a81`). It corrects an over-broad interpretation in the generated timeline graph: **not every 32-bit wrapper tag is safely a float32**.

The wrapper word is retained as the authoritative raw value. A float interpretation is only a numeric view, not a type declaration.

## Observed field patterns

| Property | Raw pattern in the four scenes | Safe handling |
|---|---|---|
| `Enabled` | Varies among `0x00000000`, `0x00000030`–`0x00000074`, and several values in between; the child payload is one byte `0x22` | Preserve as uint32 raw word. Do not decode as float or boolean. Its apparent values (48–116) are not a conventional true/false flag. |
| `Frozen` | Always `0x00000000`; child payload one byte `0x22` | Preserve raw; zero is observed, but the field's runtime semantics are not proven. |
| `TimelineInFrame` | Always `0x00000000`; child payload begins with marker `0x0e4a4722` | Raw integer 0 is consistent with a frame index. |
| `FramesPerSecond` | Always `0x00000001`; child payload begins with marker `0x0e4a4722` | Raw integer 1, not float32 (which would be approximately 1.4e-45). |
| `PlaybackMode` | Always `0x3f800000` | Float32 view is 1.0; the original `FxPlaybackMode` enum defines numeric 1 as `LOOPING`. Keep raw word too. |
| `PlaybackState` | Always `0x41f00000` | Float32 view is 30.0; enum/state meaning remains unknown. Keep raw word too. |
| `PlaybackSpeed` | Float32-representable values: clock 10–619; forecast 706–712; weather_full 1420 | Float32 view is useful for comparison, but units and meaning are unknown. Do not treat as a real-time speed multiplier. |
| `TimelineDuration` | Zero in clock scenes; `0xc1880000` in four forecast timelines | Forecast raw value has float32 view -17.0. The negative value makes a naïve duration interpretation unsafe. |
| `Duration` | Zero in clock scenes; forecast timelines `0x421c0000`, `0x42240000`, `0x422c0000`, `0x42340000` | Float32 views 39, 41, 43, 45. These do not equal the complete marker schedule ending at frame 103, so they are not simply total timeline frame lengths. |


## Confirmed Fusion FX enum values

The original `com.htc.fusion.fx.FxPlaybackMode` class defines:

| Numeric value | Constant |
|---:|---|
| -1 | `NOT_SET` |
| 0 | `STOP_AT_END` |
| 1 | `LOOPING` |
| 2 | `PING_PONG` |

Therefore the observed `PlaybackMode` value 1 is now confirmed as `LOOPING`, rather than a guessed interpretation.

The original `FxTimeMapFunction` class defines `EASE_OUT_ELASTIC = 30`. The observed `PlaybackState` float32 view of 30.0 numerically matches that constant, but the serialized property-to-enum relationship is not yet proven. The graph retains this only as a correlation candidate.

## Important correction

The previous graph report rendered every listed wrapper word as float32. That display was misleading for `Enabled`, `Frozen`, `TimelineInFrame`, and `FramesPerSecond`. The raw words above are the reliable evidence; field types and runtime behavior must remain conservative until corroborated against the native Fusion FX implementation.

The common one-byte payload `0x22` for `Enabled` and `Frozen` is consistent across controls, while their wrapper words differ. This strongly suggests the payload byte is a type/encoding marker rather than the property's value. It does **not** establish what the varying `Enabled` word means.

## Next reverse-engineering target

Inspect the M10 wrapper-record grammar and the native Fusion FX libraries to identify the meaning of the one-byte `0x22` payload and the scalar wrapper word. Separately, correlate forecast `Duration` / `TimelineDuration` against native timeline playback behavior before implementing them in the Android adapter.
