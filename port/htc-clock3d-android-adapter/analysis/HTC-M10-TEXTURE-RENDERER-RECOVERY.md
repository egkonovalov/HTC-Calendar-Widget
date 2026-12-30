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


## Native mode10 camera and depth-property registration (confirmed from ROM library)

A later read-only disassembly of the matching Android reference-ROM `libmode10.so` changes the scope of the earlier conclusion: the M10 scene export does not expose camera/FOV settings, but the native engine absolutely has a camera model and depth pipeline. This is now established from the library's symbols, property-registration routines, and graphics-device API—not inferred from property names alone.

Reference library:
- Source: `MiCode/patchrom_sensation`, commit `9ab16c8fad4a599ca4cd158b41cf1689762117a3`, `stockrom/system/lib/libmode10.so`.
- SHA-256: `3ec52b584ef3badc9e1dffb97c936abedc1b5680349f85887cf07bef0290bfa7`.
- ELF: 32-bit ARM shared object, not an Android 16-compatible runtime dependency. It remains analysis-only and is not packaged in the port.

### Camera property schema

`fusion::mode10::Camera::RegisterProperties()` registers these six native properties:

- `Ortho`
- `HorizontalFOV`
- `VerticalFOV`
- `NearClip`
- `FarClip`
- `Viewport`

The class also exposes native setup routines `Camera::SetupDistance(...)` and `Camera::SetupMillimeter(...)`. The graphics-device API includes `SetViewport`, `GetViewport`, `GetProjectionMatrix`, and `GetActiveCamera`.

This confirms that HTC's engine supports both orthographic/perspective camera configuration and explicit clipping/viewport state. It does **not** yet tell us the actual values used by the clock widget: no camera control with these properties has been identified in the decoded clock/weather M10 scene, and the exported M10 data still contains no such property values. Do not invent a FOV, clipping range, or camera distance.

### Timeline depth property schema

`fusion::mode10::Timeline::RegisterProperties()` registers three distinct properties:

- `DepthTest`
- `DepthSort`
- `DepthSortLevel`

The native graphics device separately exposes `IsDepthTestEnabled()`, `SetDepthTestEnabled(bool)`, and `FlushDepthSorting(unsigned int)`. This establishes that depth testing and depth sorting are separate engine features, and that the three M10 timeline properties are genuine native timeline properties—not arbitrary exporter labels.

The property-registration disassembly shows that the three names are registered on the native Timeline class. It does not, by itself, establish the serialized enum/boolean representation, default values, inheritance rules, or exact rendering order. The M10 exporter now preserves each property's original wrapper word and raw child payload. In the clock/weather scenes, `DepthSort` wrapper words are consistently `0xFFFFFFFF`, `DepthSortLevel` are `0x00000000`, while `DepthTest` wrapper words vary. These values remain uninterpreted until the native property serialization/type implementation is traced. In particular, do not convert `0xFFFFFFFF` to a guessed boolean or sort mode.

### Consequence for the port

The current Canvas bridge must continue to be described as a partial renderer. We now have native evidence that the original engine supports camera projection and timeline depth operations, but we have not yet recovered the exact camera instance/state and the serialized meaning of the three depth properties for the clock flip timelines. The next reverse-engineering pass should trace the native property serializer and timeline render path, then correlate those findings with the original clock scene's timeline hierarchy and raw wrapper values.

The old Fusion FX Java API also confirms that `FxView` is backed by a `SurfaceView` and forwards the actual `Surface`, format, width, and height to `FxViewObject.setSurface(...)`. Thus the render-surface dimensions are supplied by the host view; their absence from M10 scene properties is expected and is not evidence that the native renderer has no viewport.

No original native library is copied into the Android 16 port. Sense4 Weather remains unconnected pending completion of the standalone original-widget stage.


### Clock scene inventory and Java host boundary

The original ROM's decoded clock files contain no `FxCamera` control:
- `clock_weather.m10`: 108 controls — 95 `FxTimelineControl`, 10 `FxTextLabel`, 2 `FxHitbox`, 1 `FxSceneContainer`.
- `Clock_Weather_4x1.m10`: 105 controls — 95 `FxTimelineControl`, 7 `FxTextLabel`, 2 `FxHitbox`, 1 `FxSceneContainer`.

The decompiled `FxViewObject` Java wrapper exposes scene creation/add/remove, rendering pause/resume, clear color, back-buffer capture, and `setSurface(Surface, format, width, height)`; it exposes no Java camera setter. `FxView` forwards SurfaceHolder changes to that native surface method. Combined with the native `Camera` class, this suggests the camera/projection is created or configured inside the native host/render path rather than as an explicit control in these two clock M10 files. This is a bounded inference, not yet a recovered camera configuration.

The next camera investigation therefore targets native host initialization and the clock widget's `FxViewObject` lifecycle, rather than searching only the M10 control tree for an `FxCamera` node.


## Native camera inheritance and timeline render path (disassembly-confirmed)

The next disassembly pass traced the camera lookup used by timeline rendering. This provides a more precise host boundary than the earlier inference based only on Java wrappers.

### Timeline camera lookup

In the matching `libmode10.so`, `Timeline::GetRenderCamera()` is a real implementation (symbol at `0x758a8`, size `0x68`). Its control flow:

1. Checks the timeline's stored camera-reference fields at object offsets `0x338` and `0x33c`.
2. If the local reference is absent, walks upward through `Node::GetParent()`.
3. At each ancestor, calls the node's virtual type/query method and checks the same camera-reference fields.
4. Returns a retained camera reference when one is found; otherwise returns null.

This confirms that the renderer resolves a timeline's render camera through its node ancestry. A camera therefore need not be a visible child control of every animated digit timeline; it may be attached to an ancestor/host-side node. The two offsets are native object-layout offsets, not M10 serialized field offsets.

### Timeline render dispatch

`Timeline::PolicyRender(GraphicsDevice&)` (symbol at `0x77744`) performs child traversal and dispatches renderable nodes through `GraphicsDevice::Render(Node*)`. In its batching path it also collects eligible render entries into an internal list before submission. `Timeline::InternalRender` delegates into this policy path. This is the native path that must ultimately be matched by the Canvas adapter; simply drawing digit controls in source order cannot reproduce all native scheduling semantics.

The `GraphicsDevice` exports distinct `PushCamera`, `PushCamera2D`, `PopCamera`, `PushCameraDepth`, `PopCameraDepth`, `SetCameraDepth`, `SetDepthTestEnabled`, and `FlushDepthSorting` operations. This is direct evidence that camera stack state and depth state are managed during rendering, independently of the timeline's property registration.

### What is and is not established

Established:
- Timelines resolve a render camera by searching their parent-node chain.
- The native renderer has camera-stack operations and a separate depth-test/depth-sort path.
- Timeline rendering traverses child nodes and dispatches them through the graphics device.

Not yet established:
- Which exact ancestor of the original clock scene owns the camera reference (or whether Rosie/FxHost supplies it outside the M10 scene).
- The runtime camera's actual projection values for the clock widget.
- The serialized value types/defaults and exact effects of `DepthTest`, `DepthSort`, and `DepthSortLevel`.
- Whether the digit flip timeline switches camera/depth state at a particular frame.

Next tracing target: identify the native code that populates the camera-reference fields and the code paths that call `PushCamera` / `PushCameraDepth` / `FlushDepthSorting` from the clock's render traversal. The adapter must not hardcode projection or depth behavior until those paths and source scene values are correlated.

## Native camera/depth trace follow-up (CI artifact 18259587081)

The ARMv7 disassembly pass now completes in GitHub Actions. It confirms several runtime facts but does not yet recover the camera instance used by the clock scene:

- `Camera::RegisterProperties` registers the native camera properties `Ortho`, `HorizontalFOV`, `VerticalFOV`, `NearClip`, `FarClip`, and `Viewport`. These are engine capabilities, not values recovered from the clock M10 files.
- `Timeline::GetRenderCamera` first checks the timeline's camera reference at native object offset `0x338`; when absent it walks `Node::GetParent()` and checks the same reference on ancestors. It then checks the fallback reference at `0x33c`. These are native in-memory object offsets, not serialized M10 offsets.
- `Timeline::PolicyRender` dispatches child nodes through `GraphicsDevice::Render(Node*)`; the batching branch is selected by the timeline's render-policy field and checks whether batching is enabled.
- `GraphicsDevice::FlushDepthSorting` calls `SortAndRender` before continuing the depth-sorting pass. `SetDepthTestEnabled` is a separate graphics-device state operation.
- The exported `PushCamera`, `PushCameraDepth`, `PopCameraDepth`, and `SetCameraDepth` symbols resolve to the same two-byte address as `Node::InternalRender` in this library image. Their exported symbol entries therefore do not provide usable standalone implementations or trustworthy call-site evidence; they must not be treated as recovered camera setup code.

The current clock M10 exports still contain no decoded camera control or camera-property instance. Therefore the camera's concrete owner, projection mode/values, and the exact depth-state transitions for the flip timelines remain unresolved. The Android Canvas renderer must continue to be described as an approximation, not native Fusion FX parity. The next useful trace is the object construction/scene-loader path that populates the native timeline camera references, followed by the native render dispatch path that consumes `DepthTest` / `DepthSort` values.
