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

This proves that flip motion is represented by independent timeline controls and quaternion curves. The precise binding is now recovered from the v14 record tree and exported as explicit parent/child control links (see the structural-binding section below). `LayerParent` values on the digit surfaces still vary by digit slot and are not used as control-parent links.

## Recovered structural binding (runtime export)

The first runtime export had empty parent_offset fields because the v14 tree reader stores record offsets as integers while the property decoder stores control offsets as hexadecimal strings. The exporter now canonicalizes both forms and links each control to its nearest ancestor control, skipping non-control structural records. This restores the actual M10 hierarchy rather than inferring it from LayerParent.

The decoded clock_weather_half.m10 tree now confirms these exact transform-control parents:

| Transform offset | Name | Parent layer timeline |
|---|---|---|
| 0x474c | til | timeline.top_0_minu |
| 0xd694 | til | timeline.top_1_minu |
| 0x163c8 | til | timeline.bottom_0_minu |
| 0x1fa6c | til | timeline.bottom_1_minu |
| 0x29a30 | tile_all_ | timeline.top_0_ho |
| 0x32af4 | tile_all_ | timeline.top_1_ho |
| 0x3b9a4 | tile_all_ | timeline.bottom_0_ho |
| 0x46204 | tile_all_ | timeline.bottom_1_ho |

Each transform control has child timelines timeline.first and timeline.second. Each of those owns ten digit surface controls named 9_top through 0_top. The hour bottom layers also contain a timeline.am_ child. Thus the quaternion tracks are not floating, unbound controls: the record tree proves their transform ancestry over the digit surfaces. The repeated names are disambiguated by their unique source offsets and parent chain.

The executor already samples all descendants of timeline.flip_minu / timeline.flip_ho at the playback frame. With the restored parent offsets, those sampled quaternion frames now reach the corresponding sprite surfaces through HtcM10HierarchyTransform.explicitChain. A dedicated unit test covers quaternion inheritance over an explicit parent chain.

This establishes the timeline-to-surface structural binding. It does not yet establish the final camera projection or the exact Fusion FX material/texture-coordinate behavior.

## Animated frame propagation fix

The timeline executor emits evaluated frames for every descendant of the active flip root, keyed by source offset. The render sink retains those frames. The Canvas scene renderer previously rebuilt its local frame map only from the textured controls and labels, dropping the sampled til / tile_all_ parent controls before hierarchy resolution. As a result, a child sprite could inherit the frame-zero quaternion even while the root playback was advancing.

The renderer now merges the incoming source-offset frame map before evaluating individual sprites. HtcM10HierarchyTransform.resolve can therefore sample the animated quaternion on the actual parent chain. An integration unit test verifies that a sampled parent quaternion survives the renderer's frame-map handoff and moves a textured child's vertex into Z.

## Renderer implications

- Preserve and sample the quaternion tracks at the same timeline frame as the associated flip operation.
- Apply the recovered X-axis quaternion to the correct top/bottom digit surfaces before projecting their vertices to the widget plane.
- Keep opacity, visibility, layer ordering and tile-slot assignment synchronized with the same animation frame.
- Do not infer camera distance, field of view, perspective, or static Euler conventions from these quaternion samples.

The Android renderer now composes affine parent/local transforms as matrices, including nonuniform scale and quaternion rotation. The camera/perspective model and exact timeline-to-surface binding remain open; this note is not a claim that the original 3D flip is complete.
