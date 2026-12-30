# HTC Fusion FX keyframe interpolation layer

## What is implemented

The Android adapter now contains `FusionFxTransformInterpolation`, a renderer-independent numerical layer for interpolating between two complete decoded M10 keys:

- scalar values (e.g. Opacity);
- three-component vectors (e.g. Position and Scale payload samples);
- four-component quaternions in x,y,z,w order (Rotation).

The caller supplies normalized segment progress and the time-map function chosen for the playback operation. The time-map is therefore not inferred from the per-key `frame_delta_to_next` word. That word is used only to determine the next key's frame boundary.

Quaternion interpolation uses shortest-arc SLERP, flips the second quaternion when the dot product is negative, falls back to normalized linear interpolation for near-parallel quaternions, and normalizes the result.

## Important constraints

- Only complete key samples can be interpolated. Current terminal records are incomplete (2D terminal for vector tracks, 3D terminal for quaternion tracks, metadata-only for scalar tracks); they must not be fabricated into full values.
- This class does not yet parse M10 files or select a time-map automatically.
- The original native Fusion FX implementation has not yet been compared numerically. The easing formulas in `FusionFxTimeMap` remain a documented Penner-style compatibility approximation.
- Frame-rate conversion, playback speed units, and native time-map default values remain unverified.
- No weather provider integration is included.

## Files

- `FusionFxTransformInterpolation.java`
- `FusionFxTransformInterpolationTest.java`
- `FusionFxTimeMap.java`
- `FusionFxTimeMapTest.java`

## Next integration step

Implement a decoded-track sampler that:
1. locates the two complete samples surrounding a requested frame;
2. computes normalized progress using the actual frame numbers;
3. applies scalar/vector interpolation or quaternion SLERP;
4. holds the final complete sample after the last complete key until native terminal semantics are recovered (no invented terminal component);
5. accepts the time-map function as an explicit playback parameter.

Only after this sampler is tested against original HTC playback should it be connected to the widget's scene renderer.

## Absolute-frame sampler added

`HtcM10FrameSampler` now accepts strictly increasing absolute frame indices and
complete scalar, vec3, or quaternion key arrays. It locates the surrounding
keys, derives normalized progress from the frame positions, and delegates to
the interpolation layer. Values before the first key and after the last
complete key are held at the nearest complete key. This is deliberately
conservative: the incomplete terminal records are not converted into invented
values.

Unit tests cover scalar interpolation, vector hold behavior, quaternion
normalization, and rejection of duplicate/non-increasing frame positions.

This is still a pure numerical layer. M10 JSON decoding, native timing units,
playback-event scheduling, and renderer integration remain separate tasks.
