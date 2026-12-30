# Rosie widget container M10 recovery

Reference package: `MiCode/patchrom_sensation`, commit `9ab16c8fad4a599ca4cd158b41cf1689762117a3`.

Extracted package: `stockrom/system/app/Rosie.apk`
SHA-256: `b97b7d7b399ecfb1537908c7e924ae68bcfa455a867792a00d6d274249c6111b`

## Resource lookup and mapping

The decompiled `FxScreen.getM10PathByWH(w,h)` uses:

```java
m10s[((w - 1) * 4) + (h - 1)]
```

The Rosie APK contains all 16 matching `assets/Port/scenes/<w>x<h>_container.m10` files for spans 1..4 by 1..4. This is the exact asset family selected by the lookup. The 16 binary scenes have been extracted from the reference Rosie APK and parsed with the M10 v2 record/property decoder. The actual `widget_containers` string-array values from `resources.arsc` are retained for the automated AAPT extraction workflow; the index-to-filename association below is corroborated by the exact 16 named scene assets and the span formula.

| spanX × spanY | Drag Dimensions (M10 units) | SceneContainer Dimensions |
|---|---:|---:|
| 1×1 | 125 × 142 | 125 × 212 |
| 1×2 | 125 × 344 | 125 × 414 |
| 1×3 | 125 × 546 | 125 × 616 |
| 1×4 | 125 × 748 | 125 × 818 |
| 2×1 | 260 × 142 | 260 × 212 |
| 2×2 | 260 × 344 | 260 × 414 |
| 2×3 | 260 × 546 | 260 × 616 |
| 2×4 | 260 × 748 | 260 × 818 |
| 3×1 | 395 × 142 | 395 × 212 |
| 3×2 | 395 × 344 | 395 × 414 |
| 3×3 | 395 × 546 | 395 × 616 |
| 3×4 | 395 × 748 | 395 × 818 |
| 4×1 | 530 × 142 | 530 × 212 |
| 4×2 | 530 × 344 | 530 × 414 |
| 4×3 | 530 × 546 | 530 × 616 |
| 4×4 | 530 × 748 | 530 × 818 |

## Recovered control structure

Each of the 16 container M10s contains exactly three named controls:

- `Drag` — the draggable container/timeline control. Its `Dimensions` are the actual grid-span dimensions shown above.
- `hitbox.drag_<w>x<h>` — hitbox positioned at the center of the Drag area.
- `scenecontainer.container<w>x<h>` — `FxSceneContainer` which receives the actual widget scene via `ItemContainer.setItem()`.

The SceneContainer is centered at the same coordinate as the Drag control. Its width is the same, while its height is consistently 70 M10 units greater than the Drag dimensions. This extra 70-unit extent is present in the source assets and must not be silently normalized away. Its exact runtime semantics (clip region, interaction margin, or other container extent) are not yet established. The nested widget scene itself retains its own authored dimensions.

## Camera search result — important negative finding

All 16 widget-container M10s were parsed. The Rosie screen M10 (`Rosie_screen.m10`) and the other 57 M10 scenes in `Rosie.apk` were also inspected. None contains a decoded `Ortho`, `HorizontalFOV`, `VerticalFOV`, `NearClip`, `FarClip`, or `Viewport` camera property.

Therefore the earlier working hypothesis that the camera is authored in a widget-container or Rosie screen M10 is **not supported** by the extracted source package. The wrapper contributes exact widget bounds and a SceneContainer attachment point, but it does not provide a serialized camera. The camera must be supplied by the Fusion/M10 runtime default or by a non-M10 host-level object.

## Clock widget geometry cross-check

The original `clock_weather.m10` root timeline has `Dimensions = [530,344]`. This exactly matches the Rosie `4x2_container.m10` Drag dimensions `[530,344]`. Thus the clock/weather scene is designed for the 4×2 wrapper geometry, and its root pose is centered at `[265,172]`, matching the wrapper's SceneContainer center.

This establishes the wrapper-to-clock coordinate frame without inventing a scale or camera FOV. For this widget the nested scene is already authored in the same 530×344 M10 unit space as the 4×2 Drag region; the wrapper's extra 70-unit SceneContainer height is a separate host/container extent.

## Implementation consequences

1. Keep the source M10 geometry in its native 530×344 unit space for the 4×2 clock/weather widget.
2. Model the Rosie SceneContainer attachment as an identity child placement at center `[265,172]`; do not scale the child to the taller 530×414 SceneContainer extent.
3. Preserve the SceneContainer's 70-unit extra extent as a separate, currently unclassified host-container extent; do not reinterpret it as child scene scale.
4. Do not synthesize camera FOV from the widget span. The extracted Rosie scene family does not contain camera parameters.
5. Continue native tracing at Fusion scene creation/render initialization to identify where the default camera is instantiated and how its viewport is tied to the Surface dimensions.

The extraction is source-grounded. The camera projection is still unresolved; this report does not claim the Android renderer has become a full Fusion-equivalent 3D renderer.


## Adapter restoration applied

The Android Canvas renderer now prefers the authored root timeline `Dimensions` when fitting the clock scene to its output surface. For the recovered `clock_weather.m10` root timeline this is 530×344, centered at (265,172), exactly matching the Rosie 4×2 Drag viewport. It no longer derives the projection rectangle solely from visible text/texture bounds when a root viewport is present, which could crop or enlarge the clock scene differently from Rosie. The 530×414 SceneContainer extent is deliberately not used to stretch the child.

Implementation commits:
- `36036204` — fit renderer to authored M10 root viewport.
- `b9d614f1` — add a unit test asserting the 530×344 root bounds resolve to [0,0,530,344] and do not absorb the SceneContainer's extra 70 units.

The unit test has been added but has not yet been executed by CI in this session. The 3D camera projection and depth behavior remain open; this change restores the source-authored widget viewport geometry, not the missing Fusion perspective camera.
