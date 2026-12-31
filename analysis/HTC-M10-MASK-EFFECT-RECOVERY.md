# HTC M10 native mask and effect recovery

Date: 2026-12-30  
Branch: `port/new-desire-clock-weather`

## Native mask ownership and use

The pinned `libmode10.so` confirms that a Mask is not one of the ordinary
registered mode10 node classes. `TransformNode::InternalLoad()` explicitly
allocates a `Mask` object for each child record, calls its native loader, and
adds the result to the TransformNode mask list. The constructor/load path is
visible at `0x7896c–0x7899e`; `TransformNode::AddMask()` is at `0x7833c`.

The mask property registration table contains exactly these properties:

- `Opacity`
- `Mode`
- `Type`
- `Keyframes`
- `MaskVertices`
- `MaskNormals`
- `MaskPlanes`

The mask's animated keyframe selector is native, not guessed. Its
`InternalUpdate()` binary-searches the sorted keyframe array and writes the
active index at object offset `+0x8c`. `GetMaskVertices()` then returns a
pointer into the native vertex storage using that active index.
`PointInMask()` has separate Type-1 plane and Type-2 triangle-mesh paths.
`TransformNode::MaskSelectDetect()` transforms the hit point into
transform-local space, invokes mask selection, and recurses through parent
TransformNodes.

Native `Mask::Load()` supplies an important default: after loading the
property list, it checks the runtime Type field at `+0x20`; if it is zero,
it writes Type 2. The target scene serializes Type 0, so its effective
runtime type is **Type 2**, not Type 0.

The Sprite class also exports `ClipToMask(Mask const*)` and
`ClipToMasks()`. This path updates Sprite selection geometry only for
Type 1, using polygon/plane clipping. For every non-Type-1 type, including
the target's effective Type 2, the native function emits a level-3
diagnostic, follows the common `InternalSelect()` path with the original
selection geometry, and returns pass-through status. `Sprite::ClipToMasks()`
treats status 1 as continue/pass, status 0 as reject, and status 2 as stop.

The target's Type-2 mask instead participates in hit testing:
`TransformNode::MaskSelectDetect()` iterates the transform's masks and
calls `Mask::PointInMask()`; a false result rejects that selection path.
The Type-2 branch of `PointInMask()` consumes the active keyframe's inner
Vector3 list in groups of three, testing the point against each triangle.
The native `Math::PointPlaneTest()` computes a signed dot product between
the point offset and an edge-plane normal; all three edge half-space tests
must pass. The Type-1 branch uses the `MaskPlanes` Vector3 list. Thus the
target mask is a touch-selection mesh, not a draw-time clip for the visible
clock artwork.
`GraphicsDevice::Render(Node*)` separately checks
`TransformNode::HasMask()` when deciding whether a queued depth-sort batch
must be flushed; that is an additional render-order constraint.

## Original target-scene inventory

The packaged New Desire scenes were inspected from the successful adapter
artifact:

| Scene | Mask records | Effect-property records |
|---|---:|---:|
| `clock_weather_half.m10` | 1 | 0 |
| `clock_weather_small.m10` | 0 | 0 |
| `weather_scene.m10` | 0 | 0 |
| `weather_full.m10` | 0 | 0 |

The half-size clock scene's mask child is at source offset `0x2098`, parent
`0x1c80`. It retains all seven native mask properties. The geometry is now
fully decoded according to the native property types: `MaskVertices` is a
nested list with two keyframe meshes, and `MaskNormals`/`MaskPlanes` are
separate Vector3 lists. Each keyframe mesh contains 21 XYZ vectors (seven
triangles); the two keyframes are `30.0` and `31.0`. The target mask loads
as runtime Type 2 and uses these meshes for hit testing, not draw-time
sprite clipping.

## Effect classes

The native library registers `BlendModeEffect`, `DirectionalBlurEffect`,
and `GaussianBlurEffect`. Their recovered property names include:

- Directional blur: `Direction`, `Magnitude`
- Gaussian blur: `BlurAmount`
- Blend mode: no registered serialized properties in this build (the
  `RegisterProperties()` entry is a two-byte return stub)

The base `Effect::PreRender()`, `PostRender()`, and draw override methods
are also stubs in this library build. Effect resources are created through
`GraphicsDevice::CreateEffectResource()`. None of the four target clock and
weather scene JSON exports contains an effect instance/property record, so
these effects are not currently a blocker for reproducing the four original
scenes. They remain unsupported general Fusion capabilities.

## Adapter changes

- `HtcM10SceneAssetLoader.Control.isMask()` identifies a native mask child
  only when the complete `Keyframes`, `MaskVertices`, `MaskNormals`, and
  `MaskPlanes` property signature is present.
- The exporter preserves the property header separately from the nested
  per-keyframe vertex lists; the Android model exposes decoded frame meshes,
  keyframe times, and the native runtime Type default.
- `HtcM10MaskHitTester` mirrors native Type-2 triangle half-space tests and
  keyframe-floor selection. `HtcM10SceneHitTester` resolves the parent
  transform and supports both scene-space and screen-pixel hit testing by
  camera-ray/plane intersection.
- JVM tests cover mask signature validation, frame selection, triangle
  winding/interior/edge behavior, camera unprojection, and parent transforms.

## Remaining work

The current home-screen widget uses separate `RemoteViews` click targets
for `clock_group` and `weather_group`. A normal RemoteViews click delivers
the target view ID, not the tap's pixel coordinates, so the native mask mesh
cannot be called from that provider callback without replacing the interaction
surface. Keep those two click zones for the AppWidget; `containsScreenPoint`
is available for a custom interactive View/preview where coordinates exist.

Remaining validation:
1. Verify the original clock/weather click actions and visual hit regions on
   the target device.
2. Keep mask keyframe selection synchronized with scene playback wherever a
   coordinate-aware interaction surface is used.
3. Keep Type-1 polygon clipping separate; the four target scenes do not use it.


## Type-2 hit-test winding parity (2026-12-31)

The full native `Mask::PointInMask()` and `Math::PointPlaneTest()` traces establish the exact Type-2 predicate. For each triangle, native code constructs three edge planes and accepts the point only when all three `PointPlaneTest` calls pass; it then advances by three vertices and repeats for the remaining triangles. `PointPlaneTest` evaluates the plane-normal dot product and compares it with zero using a non-negative test. It is not an orientation-agnostic barycentric test.

The two actual `MaskVertices` keyframe lists in `clock_weather_half.m10` contain 7 triangles each. All 14 source triangles have counter-clockwise XY winding and Z=0. `HtcM10MaskHitTester` now mirrors the native positive half-space rule (`cross(edge, point-edgeStart) >= 0`, with a small edge tolerance) instead of accepting either winding. A JVM regression test verifies that the original counter-clockwise order is accepted and the reversed order is rejected. This keeps the local XY shortcut tied to the verified planar source geometry; it is not a general arbitrary-3D mask implementation.

The renderer's homogeneous six-plane frustum clipping is a separate camera
primitive and does not substitute for native mask hit testing.

## Exact raw geometry record decode (2026-12-30)

The mask child in the packaged `clock_weather_half.m10.json` was inspected
from the successful debug APK artifact (run `52840647969`). The outer
property value uses a `0x0e4a4722` wrapper; the nested list record begins
immediately after that four-byte wrapper.

| Property | Nested record word | Nested tag | Advertised payload | Bytes present in exported wrapper |
|---|---:|---:|---:|---:|
| `MaskVertices` | `0x00000fc2` | `0x7c989e34` | 252 | 248 |
| `MaskNormals` | `0x00000182` | `0x7c989e34` | 24 | 20 |
| `MaskPlanes` | `0x00000182` | `0x7c989e34` | 24 | 20 |

This section records the initial raw-byte inspection only. Its flat-vector
interpretation was provisional and is superseded by the native property type
and nested-list recovery in the following section. The four-byte size
discrepancy is a property-wrapper framing detail; it does not mean the
per-keyframe mesh data is truncated.

The `Keyframes` value is exactly two float32 values: `30.0` and `31.0`.
Native `Mask::InternalUpdate` binary-searches the keyframe array and stores
the selected index at object offset `+0x8c`. The subsequent native
`ListProperty<List<Vector3>>` analysis resolves how the two inner lists are
stored and selected. Do not use the initial flat-XYZ interpretation.


## Native mask property types and runtime layout (2026-12-31)

The additional native type inventory resolves the C++ container types used by
the mask properties. The native library contains both
`ListProperty<List<Vector3T<RealFloat>>>` and
`ListProperty<Vector3T<RealFloat>>` (as well as float-specialized vector
list variants). The `Mask::RegisterProperties()` call sites bind the three
geometry properties to object members at:

| Property | Member offset | Runtime container |
|---|---:|---|
| `MaskVertices` | `+0x38` | nested list of Vector3 lists |
| `MaskNormals` | `+0x4c` | Vector3 list |
| `MaskPlanes` | `+0x60` | Vector3 list |

The member's list storage begins eight bytes into the property object:
`MaskVertices` data at `+0x40`, normals at `+0x50`, and planes at
`+0x64`. This agrees with `Mask::GetMaskVertices()`: it returns the
outer `MaskVertices` list's entry at `activeKeyframeIndex * 16`.
`Mask::GenerateNormals()` traverses each selected inner list as 12-byte
XYZ vectors. Therefore the 16-byte stride is the runtime outer-list entry
stride; it is not a 16-byte vertex format. The selected per-keyframe
vertex collection itself is a normal 3-float Vector3 list.

The original v14 tree resolves the nested-list framing. The
`MaskVertices` property wrapper contains a property-value/header node and
two zero-tag sibling records. Native `ListProperty<List<Vector3>>` loading
enumerates those two sibling records as its per-keyframe inner lists; each
contains one marked Vector3 payload. The property header node is not a
keyframe mesh and must not be mistaken for frame zero.

The two actual frame lists each decode to exactly 21 XYZ vectors (seven
triangles), matching the two `Keyframes` values `30.0` and `31.0`.
The per-frame wrapper word is zero, so the final vertex component is also
zero. The earlier flat decode of the property header used its outer
`0x42000000` wrapper word (32.0) as a vertex component; that was the wrong
node. The updated decoder preserves the header separately and exports the
two frame lists in source order. Android now retains those lists and keyframe
times in the scene model. `HtcM10MaskHitTester` selects the active list using
the native floor-keyframe rule and applies the three projected edge-plane
tests to each triangle in local XY space. `HtcM10SceneHitTester` now also
unprojects a device pixel through the recovered camera ray, intersects the
transformed parent-local mask plane, inverse-maps the intersection, and tests
the selected triangle mesh. JVM tests cover serialized Type 0 → runtime
Type 2, keyframe-floor selection, triangle interiors and edges, camera-ray
plane intersection, inverse parent transforms, and a translated,
non-uniformly-scaled mask parent.

## Native list descriptors and the weather hitbox (2026-12-31)

The mask in `clock_weather_half.m10` is a child of the `FxHitbox` control
`button.weather.hitbox` at offset `0x1c80`; the mask child is at `0x2098`.
This identifies it as the source weather interaction region, not a generic
visual sprite mask.

The full native callers clarify the 16-byte stride. `Mask::GetMaskVertices()`
returns the active entry at `Mask + 0x40 + activeIndex * 16`. Both
`Sprite::ClipToMask()` and `Mask::PointInMask()` then read a data pointer at
descriptor offset `+4` and a vector count at `+8`; the vertex loop advances
by 12 bytes and reads three float32 components. The 16-byte stride therefore
belongs to the per-keyframe list descriptor, while each actual vertex is a
12-byte XYZ vector. The first and last descriptor words remain unidentified.

The current v14 JSON export now preserves `mask_property_instances` separately:
`MaskVertices` has exactly two inner lists of 21 XYZ vertices each (seven
triangles), in source order. They align with the two native keyframe indices:
index 0 for `30.0`, index 1 for `31.0`. This matches the native binary-search
index stored at `Mask + 0x8c` and the `GetMaskVertices()` descriptor selection.
`MaskNormals` and `MaskPlanes` each have one two-vector list, shared by both
vertex keyframes. No proportional slicing of the 21 vertices is performed.

The widget adapter selects the active per-keyframe vertex list using the same
floor-keyframe rule as the native mask update, then projects that list through
the hitbox parent transform, fitted scene scale and device camera. It uses
the projected bounds for a transparent weather click overlay; the rest of the
widget is the clock click target. Android `RemoteViews` exposes rectangular
click regions, so this overlay is the active polygon's bounding rectangle
(padded slightly for usability), not a polygon-shaped touch region. The
separate `HtcM10SceneHitTester` retains triangle-level point testing for
model-side verification. The Type-0 diagnostic branch in `Sprite::ClipToMask()`
is not used by this scene after `Mask::Load()` promotes serialized Type 0 to
runtime Type 2.
