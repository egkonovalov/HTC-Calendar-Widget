# HTC M10 v14 — semantics of timeline markers and playback fields

## Scope and confidence

This note separates direct observations from interpretation. Values below come from the original four M10 scene files extracted from the `Widgets+HTC.zip` release and decoded by the CI workflow. It does not claim that the proprietary Fusion FX runtime has been reproduced.

## Marker type codes: observed pairings

The marker record stores `frame`, a 32-bit numeric `type`, and a UTF-16LE name. The following pairings recur in the original assets:

| Numeric type | Observed marker names | Safe conclusion |
|---:|---|---|
| 0 | `am` and an empty/truncated following name | Used by the small AM/PM sub-timeline markers; exact event meaning unknown |
| 1 | `position_1`, `position_2`, `position`; `tilt_P`, `tilt`; `both_on`, `bottom_off`, `upper_o…` | Used by weather-position / visibility / tilt-related markers; these names are the evidence, not a decoded enum label |
| 5 | `single`, `doub…` | Paired with the single/double digit display switch in `tile_all_` |
| 11 | `Flip`, `Idle`, `Idle_L` | Shared by a clock flip marker and forecast idle markers; therefore not safe to label simply “Idle” |
| 21 | `Exit`, `Exit_L` | Consistently paired with forecast exit markers |
| 30 | `tilt_P`, `tilt`, truncated `ti…` | Used by clock tilt / flip parent markers |
| 31 | `Build`, `Build_L` | Consistently paired with forecast build markers |

### Forecast state sequence

Each of the four forecast timelines repeats the same event schedule:

- frame 0, type 31: `Build`
- frame 30, type 11: `Idle`
- frame 40, type 21: `Exit`
- frame 61, type 31: `Build_L`
- frame 92, type 11: `Idle_L`
- frame 103, type 21: `Exit`

This supports the practical event grouping **Build → Idle → Exit**, repeated for a second variant. Each forecast_0N_fir timeline is a top-level control with its own Position/Rotation/Scale/Opacity tracks. It does not establish whether the native runtime treats these as callbacks, state transitions, or named event dispatches. The clock `Flip` marker has type 11, proving that type 11 is a broader event category than “Idle”.

## Playback properties: wrapper-tag decoding

A key storage detail was recovered from the record tree: for scalar properties such as `PlaybackMode`, `FramesPerSecond`, `PlaybackState`, and `PlaybackSpeed`, the raw scalar is stored in the **32-bit wrapper record tag**, while the child value record carries the property hash and a marker payload. Reading only the child payload therefore loses the actual scalar.

The following raw wrapper words were observed consistently in the clock and forecast timeline controls:

- `PlaybackMode`: `0x3f800000`, IEEE-754 float32 = 1.0
- `FramesPerSecond`: wrapper word `0x00000001` (raw integer 1; do not reinterpret as float)
- `PlaybackState`: `0x41f00000`, IEEE-754 float32 = 30.0

`PlaybackSpeed` also resides in the wrapper tag and varies by control. Examples in the clock scene include float32 values 10, 45, 50, 60, 61, 100, 601 and 619; weather forecast timelines show 712, 710, 708 and 706. These values are now retained as raw words plus float32 interpretations by the timeline graph generator. Their units and semantic meaning remain unknown; in particular, they must not be treated as playback rates without runtime evidence.

The forecast timelines also have distinct `Duration` values 39, 41, 43 and 45, while the clock timeline controls commonly store `Duration=0`. This suggests that the property is not a simple universal animation length field. `TimelineDuration` and `PlaybackState` still need enum/runtime confirmation.

## Animation timing facts

The second 32-bit word in each animated sample is validated as the exact frame delta to the next sample. This is distinct from marker type codes and from the terminal metadata word. The timeline marker frame positions therefore provide event boundaries that can be aligned with the decoded property curves.

The forecast event boundaries (0/30/40/61/92/103) can be compared with its Position/Rotation/Scale/Opacity tracks. This provides a sound basis for segmenting those tracks into build, idle, and exit regions, but not yet for choosing interpolation functions.


## Scene containers are timeline-capable

The native Fusion FX Java API confirms that `FxSceneContainer` extends `FxTimelineControl`. The v14 `scenecontainer.forecast_weather_sta` therefore has its own playable `In` / `Rest` / `Out` markers and Position/Scale animation, in addition to hosting a nested weather condition scene. The graph builder and Android control model now include `FxSceneContainer` and `FxCellSceneContainer` wherever timeline-capable controls are enumerated.

## Remaining unknowns

1. Numeric marker-type enum definitions and the exact dispatch semantics.
2. `PlaybackMode=1` is confirmed as `FxPlaybackMode.LOOPING`; other observed modes are not present in these four scenes.
3. `PlaybackState=30` numerically matches `FxTimeMapFunction.EASE_OUT_ELASTIC`, but its serialized property mapping remains unconfirmed.
4. Units and meaning of `PlaybackSpeed`, `Duration`, and `TimelineDuration`.
5. Interpolation rules (linear, eased, step, quaternion slerp) and event triggers.
6. How native Fusion FX resolves nested timeline controls and invokes their children.

## Implementation impact

The Android adapter must not hard-code guessed enum meanings. It can safely implement the recovered marker schedule and keyframe timing as data, while keeping playback policy behind an explicit compatibility layer until the native behavior is established. The linked graph is generated by tools/build_m10_timeline_graph.py and preserves control offsets, nearest timeline parents/children, marker hints, and full decoded tracks.
