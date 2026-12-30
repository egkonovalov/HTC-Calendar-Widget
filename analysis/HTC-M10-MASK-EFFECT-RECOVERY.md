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
pointer into the native vertex storage using that active index. The native
`PointInMask()` tests a point against the mask's polygon planes. The
`TransformNode::MaskSelectDetect()` path transforms the hit point into
transform-local space, invokes mask selection, and recurses through parent
TransformNodes.

This establishes a confirmed hit-selection path. The Sprite class also
exports `ClipToMask(Mask const*)` and `ClipToMasks()`. The complete native
body shows that this path updates Sprite's internal selection geometry: it
obtains the current selection vertices, clips them against mask planes for
Type 1, and passes the resulting geometry back through `InternalSelect()`.
This is not a draw-time GL polygon clip. The native clipper branches on the
mask Type: Type 1 enters polygon/plane selection clipping, while
`Mask::PointInMask()` enters its polygon hit-test path only for Type 2.

The only mask in `clock_weather_half.m10` has Type 0. Its complete native
branch does not call `GetMaskVertices()` or enter the polygon loop. It emits
a level-3 diagnostic through `Debug::Trace()`, then follows the common
`InternalSelect()` path with the Sprite's original selection geometry and
returns pass-through status. `Sprite::ClipToMasks()` treats status 1 as
continue/pass, status 0 as reject, and status 2 as stop processing further
masks. Thus the target scene's Type-0 mask does not require polygon clipping
to reproduce the visible clock artwork. Preserve the diagnostic/pass-through
behavior; do not implement Type 0 as a polygon mask.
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
contains a `0x7c989e34` nested record, but the nested record advertises four
more payload bytes than are present in the wrapper bytes exported from the
scene. The strict decoder therefore rejects these real payloads and leaves
them raw. Synthetic fixtures only validate the decoder's handling of
well-formed simple Vector3 lists; they do not establish the source scene's
serialization.

Native type recovery establishes that `MaskVertices` is
`List<List<Vector3>>`, indexed by active keyframe, while `MaskNormals` and
`MaskPlanes` are `List<Vector3>`. The selected inner vertex list uses
12-byte XYZ elements; the outer runtime entries have a 16-byte stride.
The exact nested-list wire format and the four-byte size discrepancy remain
unresolved. Since the target mask is Type 0 and passes selection geometry
through unchanged, this gap does not block the target scene's draw-time
composition; it remains relevant to faithful mask data loading and any
future Type-1/Type-2 scene support.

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

1. Recover the exact serialized list format for `MaskVertices`,
   `MaskNormals`, and `MaskPlanes`, including their header/count fields.
2. Map the native active-keyframe index to the correct vertex-set range.
3. Trace `Sprite::ClipToMask` / `ClipToMasks` and identify which mask geometry
   each sprite consumes.
4. Port the local-space polygon/plane hit test and connect it to the widget's
   touch target behavior if the original interaction requires it.
5. Implement sprite clipping using the recovered mask vertices and active
   keyframe, then test the half-size scene against its original composition.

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
how the 21 vertices are partitioned/selected for those two keyframe values,
or whether the two normals/planes represent a static clip region or a
per-keyframe pair. Do not assume 7 vertices per frame or bind the arrays by
simple proportional slicing until `GetMaskVertices` and `ClipToMask`
have been traced through their list indexing.

This raw decode is source-artifact analysis, not a completed mask renderer.


## Native mask container correction (2026-12-31)

The successful full native disassembly workflow (run `52850417813`) exposed
an important distinction that supersedes the earlier flat-vector interpretation
above. `Mask::GetMaskVertices()` at `0x54f54` performs:

- load active keyframe index from Mask offset `+0x8c`;
- load the vertex-storage base pointer from offset `+0x40`;
- return `base + index * 16`.

Therefore the active index addresses a sequence of **16-byte entries**, not
a flat array of XYZ triples. The earlier description of the entire
`MaskVertices` blob as 21 independent XYZ vertices is not established and
must not be used as the renderer's data model. Likewise, the two 3-float
records found by a superficial payload interpretation do not yet prove the
native meaning or cardinality of `MaskNormals` and `MaskPlanes`.

The latest packaged APK confirms that the exported raw values for
`MaskVertices`, `MaskNormals`, and `MaskPlanes` each have four fewer
bytes after the nested record header than the nested size word advertises.
The loader currently preserves these bytes rather than silently accepting
them as valid vector arrays. The earlier synthetic decoder tests only prove
the decoder's handling of well-formed fixtures; they do not validate this
real scene payload. This discrepancy must be resolved at the source-record
boundary before enabling decoded geometry.

The full `Sprite::ClipToMask()` disassembly is now available through
`0x6246a`. It confirms that Type 1 enters the polygon clipping loop and
calls `GetMaskVertices()`; Type 0 takes a separate JNI/diagnostic fallback
path before common sprite selection. It is not yet safe to label Type 0 as
a polygon mask or to infer that the fallback is equivalent to clipping.
The next recovery step is to decode the 16-byte per-keyframe entry layout
and trace the list/property loader that populates the storage at `+0x40`,
then identify the actual Type-0 fallback contract.

This correction intentionally blocks a premature flat-XYZ mask implementation.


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

The real exported source payload still does not pass the provisional flat
vector decoder: each of the three nested records advertises four more payload
bytes than are present in the wrapper bytes supplied to the exporter. The
decoder consequently leaves the real values raw and does not mark the
Android mask geometry as decoded. Synthetic fixtures that decode correctly
are not evidence that the target scene's serialized nested-list framing has
been recovered.

The native property types and in-memory layout are now established. The
remaining serialization gap is specifically the nested-list reader/writer
format and the four-byte boundary discrepancy. Do not construct an Android
mask from the provisional XYZ list until both are resolved.
