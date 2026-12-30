# New Desire Launcher — AClock renderer recovery

## Source verification

The verified New Desire Launcher APK (SHA-256 `4c1bb9693e13c56113e2baadcd9724710e78748135692d3a3ff3ef85ca6b21eb`) was decoded with Apktool by CI run #52766880924. The extracted artifact is `new-desire-clock-weather-source` (artifact ID `18247603340`).

This APK contains an independent layered clock renderer under `assets/aclock/`. It is **not** the same data format as HTC Fusion FX M10 v14. The APK extraction found no `.m10` scene files or references to `com.htc.fusion.fx` in the selected clock/weather code. Keep the two source tracks separate; do not feed these JSON scenes into the M10 parser.

## Recovered AClock scene inventory

There are 14 JSON scene definitions:

- `clock_03` through `clock_10`
- `clock_2x2`
- `clock_beam`
- `clock_dual`
- `clock_ring`
- `clock_spincycle`
- `clock_worldclock_1x1`

They contain 216 ordered bitmap layers in total. Every referenced PNG in the extracted `assets/aclock/` directory exists. The default selected clock is `clock_08`, read from preference `ace_lock_clock` with fallback `clock_08`. The world-clock and dual-clock widgets select `clock_worldclock_1x1` and `clock_dual` respectively.

Each scene has `cx`, `cy`, `tilt`, and an ordered `layers` array. Layer records include:

- `tex`, `layer`: bitmap key and filename
- `kind`: rendering role (observed values include `static`, `fixed`, `day`, `night`, `hour`, `minute`, `second`, `rings`, `ringm`)
- `x`, `y`, `s`: offset and scale
- optional `px`, `py`: pivot / anchor values
- optional `rot`, `a`, `rate`, `zone`: base rotation, alpha, rate, or time-zone selector

Do not collapse layer order: shadows, face, hands, and overlays are deliberately interleaved.

## Recovered runtime path

The obfuscated New Desire classes expose this flow:

1. The widget reads the chosen scene key (default `clock_08`).
2. The scene loader opens `aclock/<scene>.json`, reads `tilt` and `layers`, and constructs an ordered layer model.
3. For each layer it parses `tex`, `kind`, `s`, `x`, `y`, `layer`, `px`, `py`, `rate`, `a`, `rot`, and optional `zone`.
4. Bitmap layers are loaded from `aclock/<tex>.png` and cached.
5. Clock state is computed from a `Calendar` in the selected time zone. The hand angles use hour/minute/second fields; the dual-clock model additionally computes a day/night blend factor for each zone.
6. The drawing helper applies Canvas translate, scale, rotate, pivot offset, alpha, and bitmap drawing. This is a layered Android Canvas/Compose renderer, not a Fusion FX scene renderer.

The original code has special render paths for `clock_spincycle`, `clock_ring`, and dual/world clocks; those should be ported as separate strategies rather than forcing every layer kind into the simple analog-hand rule.


## Canvas renderer rules recovered from the drawing callback

The original `kn2` Canvas callback provides the actual per-layer behavior:

- Global scale is `canvasWidth / 426 × scene.tilt` for the default scene size. The drawing origin is the canvas center.
- Each layer translates to `center + (px, py) × scale`, then applies `s × scale`.
- Normal bitmap layers are drawn centered on their image, with `x/y` offsets. `fixed` layers use `x/y` as direct bitmap offsets and apply the configured `rot`.
- Hour hand angle: `(hour % 12) × 30° + minute × 0.5°`.
- Minute hand angle: `minute × 6° + second × 0.1°`.
- Second hand angle: `second × 6°`.
- `ringm` rotates by `-6° × minute`; `rings` rotates by `-6° × second`.
- A non-zero `rate` on a non-hand layer rotates it by `rate × secondsWithinCurrentHour`, modulo 360°.
- `day` overlays use a daylight alpha ramp; `night` layers remain underneath. The day factor is `min(clamp(hour−5.5), clamp(18.5−hour))`.
- Dual-clock scenes select a separate time zone for each `zone` value.

The original renderer also has a separate text-overlay table outside the JSON. For `clock_08`, the recovered entry is an AM/PM label at (91.5, 52.4), centered, 20 scene pixels, omitted in 24-hour mode. The Android renderer now implements that default overlay as well as the ordered bitmap layers.

## Separation from the HTC 3D ClockWeather port

This AClock subsystem is a separate analog clock-skin renderer inside New Desire Launcher. The APK's widget catalog separately lists HTC widgets such as `clockweather`, `clockDigital`, `clockDual`, and `weather4`; those entries are launcher catalog metadata and previews, not the HTC widget runtime implementation.

The AClock renderer was briefly prototyped in the Android adapter to validate the JSON/PNG path, then removed from the HTC 3D widget host. It is **not** the target HTC Sense 3D flip-clock/weather widget and must not be presented as that port. The adapter build no longer stages AClock assets.

The actual HTC 3D ClockWeather target remains the original HTC widget APK + M10 scenes + Fusion FX behavior. Use the New Desire APK only as a source of catalog metadata and its independently recovered weather pipeline; use the HTC widget APK and M10 assets for the clock/scene runtime.

## Weather relationship

The New Desire APK has a separate weather pipeline and a `weather4` widget/provider key. The recovered weather source requests Open-Meteo current, hourly, and daily data. This is the original New Desire weather path; it is not Sense4 Weather. The current project sequence remains: reproduce the New Desire clock and its own weather behavior first, then separately evaluate Sense4 Weather integration.

## Porting decision

The Android 16 adapter should have two clearly separated renderer paths:

- `AClockSceneRenderer` for the JSON + PNG layered clock assets in New Desire Launcher.
- `FusionFxM10Renderer` only for the independent HTC M10 v14 resources from `Widgets+HTC.zip`.

Do not claim that the M10 decoder reconstructs the New Desire AClock format. The next implementation step is a typed AClock scene parser, bitmap asset staging in the Android build, and a first verified `clock_08` render. The `tilt` projection and special layer kinds remain to be matched to the original code before calling the renderer complete.
