# HTC M10 textured-surface renderer recovery

## Connected in the Android adapter

- `HtcM10TextureNameResolver` maps exact M10 image-control names to extracted texture-map keys. Digit controls such as `9_top` resolve to `common_digit_9.png`; legacy `.pn` names resolve only through an exact `.png` key.
- `HtcM10TextureAssetLoader` reads `assets/htc_textures/texture-map.json` and lazily caches the corresponding PNG bitmaps. PNG payloads stored with the HTC `.pn` suffix are also accepted by BitmapFactory.
- `HtcM10TextureRenderer` draws decoded M10 quads using the recovered vertices, pivot, position, scale, opacity and layer ordering.
- `HtcM10CanvasRenderer.renderClockWeatherScene` composes the textured controls and dynamic text labels into one bitmap.
- `WidgetRenderer` now calls that combined renderer for the AppWidget.

## M10 format corrections

The actual `Vertices` marker bytes in the original clock scene are `9a de b4 44`, i.e. little-endian integer `0x44B4DE9A`. The earlier constant was incorrect and prevented quad decoding. After correction, CI validates 160 digit-surface controls with four decoded vertices each.

The M10 `Layer` and `LayerParent` scalar values are carried by the property wrapper tag, not by the value-node payload. The decoder now preserves these as decoded values; the renderer uses `Layer` for draw ordering.

## Texture source inventory

The CI extractor searches the original clock widget APK, original weather widget APK, New Desire Launcher APK, and HTC framework resources APK. The latest verified extraction contains 176 resolved texture entries, including all ten `common_digit_0.png` through `common_digit_9.png` textures.

44 image references remain unresolved. In particular, the clock-weather panel variants, AM/PM images, and location-indicator images were not found by exact-name or HTC `.pn`/nine-patch lookup in those APKs. They are not substituted with visually similar assets.

## Depth metadata recovery (raw values preserved)

A second audit of the decoded clock scene found that the original M10 property vocabulary includes `DepthTest`, `DepthSort`, and `DepthSortLevel`. These fields occur on the clock flip roots, tile-flip timelines, digit layer timelines, and their child timelines. The current decoder recognizes their names but does not yet decode their payload semantics: the child payloads are type-marker bytes (commonly `0x22` or the marked scalar prefix), not the actual setting.

The scalar/enum candidate is stored in the property wrapper word. The Android runtime exporter previously discarded that word for ordinary scene properties, retaining it only for a small playback-property subset. The exporter now preserves `wrapper_word` alongside each decoded or raw scene property without assigning a type or interpreting the value. A regression test covers all three depth properties and verifies the original raw child payload is retained.

### Observed wrapper-word values in all four runtime scenes

The regenerated Android runtime assets now retain the raw wrapper word. A scan of all four packaged scenes gives:

| Property | Clock half | Clock small | Weather scene | Weather full |
|---|---:|---:|---:|---:|
| Controls carrying property | 48 | 48 | 12 | 5 |
| `DepthSort` wrapper | `0xffffffff` on every occurrence | same | same | same |
| `DepthSortLevel` wrapper | `0x00000000` on every occurrence | same | same | same |
| `DepthTest` wrapper | multiple distinct words | multiple distinct words | multiple distinct words | multiple distinct words |

The child payload for `DepthSort` is the one-byte `0x22` marker; `DepthTest` and `DepthSortLevel` carry the marked four-byte payload `22 47 4a 0e`. The `DepthTest` wrapper words vary and do not form an immediately safe float or boolean interpretation. The repeated `DepthSort=-1` and `DepthSortLevel=0` values are observations only; without the native property schema they are not enough to conclude whether depth sorting is disabled, inherited, or delegated to a parent.

The same four scene exports contain no decoded `Ortho`, `HorizontalFOV`, `VerticalFOV`, `NearClip`, `FarClip`, `Viewport`, `TextureCoords`, or `MaterialName` properties. Their absence from these scene property bags does not prove the renderer has no camera/material state; that state may be external to the M10 scene.

This is evidence that depth handling is explicitly represented in the M10 scene, but it is not yet proof of the meaning of any particular wrapper value or of the native sort direction. The Canvas renderer still uses recovered `Layer` plus source order; depth testing/sorting must remain unimplemented until wrapper semantics are corroborated.

## Projection and texture-coordinate audit

The packaged v14 runtime scene was re-audited after the hierarchy export fix. In clock_weather_half.m10, the 250-control scene contains 160 digit-surface controls and 180 controls with a decoded four-corner Vertices property. Each digit quad stores four XYZ positions; no explicit UV/texture-coordinate, camera, FOV, or projection property name occurs in the decoded scene properties. The ten original digit images are independent bitmap assets rather than a single digit atlas.

The Canvas bridge therefore maps the four bitmap corners to the four recovered quad vertices. That is consistent with the available geometry and separately extracted digit bitmaps, but the native Fusion FX sampling/material convention is not fully specified by the M10 export. Likewise, the scene export contains no camera/FOV settings from which to recover the native perspective projection. The current renderer uses the recovered 3D quaternion transform followed by orthographic XY projection; it must not be described as a verified reproduction of HTC's native perspective camera.

## Remaining rendering limitations

This is a textured-quad Canvas bridge, not the original native Fusion FX renderer. The M10 parent/group transform relationship, quaternion-driven 3D flip projection, perspective, and texture-coordinate/material semantics are not yet fully recovered. The current renderer therefore does not establish that the original 3D flip animation is visually correct on-device.

Sense4 Weather has not been connected; the original-widget restoration stage remains separate.
