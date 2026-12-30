# HTC M10 flip quaternion recovery

## Source

This note is based on the packaged, decoded `clock_weather_half.m10` v14 runtime scene. The source JSON preserves control offsets, scene properties, quaternion keys and incomplete terminal metadata. Values below are copied from the decoded scene, not inferred from a screenshot.

## Confirmed animated controls

The digit scene contains separate `FxTimelineControl` records named `til` and `tile_all_` with animated `Rotation` properties. They are not texture controls and must not be mistaken for digit bitmap surfaces.

| Offset | Control | Layer | LayerParent | Rotation |
|---|---|---:|---:|---|
| `0x474c` | `til` | 100 | 0 | 10 quaternion keys |
| `0x163c8` | `til` | 100 | 0 | 10 quaternion keys |
| `0x29a30` | `tile_all_` | 100 | 0 | 10 quaternion keys |
| `0x3b9a4` | `tile_all_` | 100 | 0 | 10 quaternion keys |

The two rotation directions are distinct:

- `0x474c` and `0x29a30`: XYZW starts at `[0,0,0,1]`; frame 1 is approximately `[-0.1564345,0,0,0.9876884]`; frame 9 is approximately `[-0.9876884,0,0,0.1564345]`. These are rotations about X progressing toward a half-turn.
- `0x163c8` and `0x3b9a4`: frame 0 is approximately `[1,0,0,0]`; frame 1 is approximately `[0.9990329,0,0,0.0439680]`; frame 9 is approximately `[0.0439681,0,0,0.9990329]`. This is the opposite side of the half-turn moving back toward the neutral orientation.

The final records are incomplete terminal metadata, not full quaternion keys. They are deliberately not promoted to invented fourth components.

## Playback relationship

The parent clock scene identifies `timeline.flip_minu`, `timeline.tile_flip_anim_minu`, `timeline.flip_ho`, and `timeline.tile_flip_anim_ho`. The minute/hour digit layer timelines have their own `timeline.top_1_*` and `timeline.bottom_1_*` transform tracks. The native HTC `DigitControl` source calls its nested flip animation and advances digit slots on root-timeline completion.

This proves that flip motion is represented by independent timeline controls and quaternion curves. It does **not** yet prove the precise binding from each `til` / `tile_all_` control to each textured quad in the flattened Android export. In particular, `LayerParent` values on the digit surfaces vary by digit slot and must not be treated as a control offset or assumed transform-parent link.

## Renderer implications

- Preserve and sample the quaternion tracks at the same timeline frame as the associated flip operation.
- Apply the recovered X-axis quaternion to the correct top/bottom digit surfaces before projecting their vertices to the widget plane.
- Keep opacity, visibility, layer ordering and tile-slot assignment synchronized with the same animation frame.
- Do not infer camera distance, field of view, perspective, or static Euler conventions from these quaternion samples.

The Android renderer now composes affine parent/local transforms as matrices, including nonuniform scale and quaternion rotation. The camera/perspective model and exact timeline-to-surface binding remain open; this note is not a claim that the original 3D flip is complete.
