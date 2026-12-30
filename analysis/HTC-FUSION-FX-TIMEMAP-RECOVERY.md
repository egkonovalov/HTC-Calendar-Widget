# HTC Fusion FX time-map recovery

## Confirmed native identifiers

The recovered original `FxTimeMapFunction` enum is represented by
`FusionFxTimeMapFunction`. Its integer identifiers are:

| ID | Function | ID | Function |
|---:|---|---:|---|
| 0 | LINEAR | 21 | EASE_IN_EXPO |
| 1–4 | IN/OUT/IN_OUT/OUT_IN_QUAD | 22–24 | OUT/IN_OUT/OUT_IN_EXPO |
| 5–8 | IN/OUT/IN_OUT/OUT_IN_CUBIC | 25–28 | IN/OUT/IN_OUT/OUT_IN_CIRC |
| 9–12 | IN/OUT/IN_OUT/OUT_IN_QUART | 29–32 | IN/OUT/IN_OUT/OUT_IN_ELASTIC |
| 13–16 | IN/OUT/IN_OUT/OUT_IN_QUINT | 33–36 | IN/OUT/IN_OUT/OUT_IN_BACK |
| 17–20 | IN/OUT/IN_OUT/OUT_IN_SINE | 37–40 | IN/OUT/IN_OUT/OUT_IN_BOUNCE |

The numeric mapping is retained in `FusionFxTimeMapFunction.java`.

## Compatibility evaluator added

`FusionFxTimeMap.java` maps a normalized time value in [0,1] through all 41
curves. It uses standard Penner-style equations and deterministic constants.
The evaluator clamps finite input, preserves exact endpoints, and rejects null
functions and non-finite input. Unit tests cover every curve's endpoints and
representative curve midpoints.

This is a mathematical compatibility layer, **not yet proven bit-identical to
the original native Fusion FX implementation**. In particular, the original
Elastic period/phase constants and any native precision/rounding differences
still need comparison with actual HTC playback or a recovered native reference.
The evaluator is not yet wired into scene playback; doing so before the native
parameter semantics are verified could alter the original timing.

## Files

- `port/htc-clock3d-android-adapter/app/src/main/java/com/egkonovalov/htcsenseclock/FusionFxTimeMapFunction.java`
- `port/htc-clock3d-android-adapter/app/src/main/java/com/egkonovalov/htcsenseclock/FusionFxTimeMap.java`
- `port/htc-clock3d-android-adapter/app/src/test/java/com/egkonovalov/htcsenseclock/FusionFxTimeMapTest.java`
- `.github/workflows/test-htc-clock3d-adapter.yml`

## Remaining work

1. Recover the native parameter defaults and exact Elastic constants.
2. Determine whether easing is selected per playback call, per curve, or both.
3. Decode the M10 curve payloads to locate any serialized time-map IDs.
4. Connect the evaluator to a frame sampler only after the above is established.
5. Validate sampled transforms against original HTC playback before enabling it
   in the Android renderer.

No Sense4 Weather integration is included in this stage.
