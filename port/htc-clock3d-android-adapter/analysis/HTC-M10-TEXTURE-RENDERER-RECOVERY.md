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

## Projection and texture-coordinate audit

The packaged v14 runtime scene was re-audited after the hierarchy export fix. In clock_weather_half.m10, the 250-control scene contains 160 digit-surface controls and 180 controls with a decoded four-corner Vertices property. Each digit quad stores four XYZ positions; no explicit UV/texture-coordinate, camera, FOV, or projection property name occurs in the decoded scene properties. The ten original digit images are independent bitmap assets rather than a single digit atlas.

The Canvas bridge therefore maps the four bitmap corners to the four recovered quad vertices. That is consistent with the available geometry and separately extracted digit bitmaps, but the native Fusion FX sampling/material convention is not fully specified by the M10 export. Likewise, the scene export contains no camera/FOV settings from which to recover the native perspective projection. The current renderer uses the recovered 3D quaternion transform followed by orthographic XY projection; it must not be described as a verified reproduction of HTC's native perspective camera.

## Remaining rendering limitations

This is a textured-quad Canvas bridge, not the original native Fusion FX renderer. The M10 parent/group transform relationship, quaternion-driven 3D flip projection, perspective, and texture-coordinate/material semantics are not yet fully recovered. The current renderer therefore does not establish that the original 3D flip animation is visually correct on-device.

Sense4 Weather has not been connected; the original-widget restoration stage remains separate.
