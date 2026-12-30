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
`0x1c80`. It retains all seven native mask properties. The three geometry
values are preserved as raw source bytes; their actual nested-list
serialization is not yet decoded by the Android exporter. Each wrapper
contains a `0x7c989e34` nested record. The size word is four bytes larger
than the byte sequence remaining after the wrapper and nested record header.
The strict simple-vector decoder therefore rejects these real payloads and
leaves them raw. Synthetic fixtures only validate well-formed simple
Vector3 lists; they do not establish the nested-list wire format.

Native type recovery establishes that `MaskVertices` is
`List<List<Vector3>>`, indexed by active keyframe, while `MaskNormals` and
`MaskPlanes` are `List<Vector3>`. The selected inner vertex list uses
12-byte XYZ elements; the outer runtime entries have a 16-byte stride.
The nested-list wire format and frame mapping are now recovered. The target
mask loads as Type 2, so these two triangle meshes are required to restore its
original touch region; they do not block draw-time clock composition.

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
- `hasRawMaskGeometry()` confirms that the three geometry payloads remain
  available as raw data. It deliberately does not claim that they are decoded.
- JVM tests cover complete mask signature recognition, partial-signature
  rejection, and missing raw geometry rejection.

## Remaining work

1. Connect `containsScreenPoint` to the interactive widget surface's tap
   dispatch and route clock/weather actions through the recovered hit region.
2. Verify the hit region against the original clock/weather interaction
   targets on the device and keep keyframe updates synchronized with playback.
3. Preserve the non-Type-1 diagnostic/pass-through behavior in
   `Sprite::ClipToMask`; Type 2 does not clip sprite selection geometry.
4. Keep Type-1 polygon/plane selection clipping as a separate capability for
   scenes that actually use Type 1.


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

The initial flat-XYZ interpretation of these records was provisional and is
superseded by the native type recovery below. The exported wrapper bytes are
four bytes shorter than each nested record's advertised payload, so none of
the three real scene records is accepted by the strict flat-vector decoder.
The native property types must be respected: vertices are a nested list,
while normals and planes are simple Vector3 lists.

The `Keyframes` value is exactly two float32 values: `30.0` and `31.0`.
Native `Mask::InternalUpdate` binary-searches the keyframe array and stores
the selected index at object offset `+0x8c`. The raw payload and native
active-index behavior are now both known. What is not yet established is
how the nested-list payload maps to the two per-keyframe inner Vector3 lists.
Do not split the raw bytes proportionally or treat the entire property as one
flat polygon until the list-property deserializer is recovered.

This raw decode is source-artifact analysis, not a completed mask renderer.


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
