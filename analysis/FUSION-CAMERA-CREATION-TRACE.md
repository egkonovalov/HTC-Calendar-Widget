# Fusion camera creation and scene binding trace

Date: 2026-12-30
Branch: `port/new-desire-clock-weather`

## Verified native facts

The native analysis artifact `HTC-Calendar-deep-source-research` from run
`52822832621` completed both `inspect_mode10fx_runtime.py` and
`inspect_mode10_native_runtime.py`.

### Scene creation is not camera configuration

The recovered Java host path is:

`HostActivityBridge.createScene(path, visible)`
→ `FxSceneLoader.create(path)`
→ `FxScene.create(loader, visible)`
→ native `FxScene::LoadInternal/Load`.

The native symbol inventory confirms the loader-based JNI entry point
`Java_com_htc_fusion_fx_FxScene_create__Lcom_htc_fusion_fx_FxSceneLoader_2Z`,
the native `FxScene::LoadInternal`, `FxScene::Load`, `FxScene::Process`,
and `FxScene::Render`. The recovered path establishes scene loading, but
does not establish creation or assignment of a render camera in this method.
Do not add camera setup to the Android scene-loader adapter based only on
this evidence.

### Camera object defaults

The ARM native `libmode10.so` contains `Camera::Camera()` at 0x44ef8
(size 284 bytes) and `Camera::RegisterProperties()` at 0x42bc8.
The constructor initializes the six registered camera properties:
`Ortho`, `HorizontalFOV`, `VerticalFOV`, `NearClip`, `FarClip`,
and `Timeline`. It then registers those properties.

The constructor's default values are object defaults, not proof of the
effective widget camera. They must not be treated as the final clock scene
projection until the owning camera and any subsequent setup calls are traced.
In particular, `SetupDistance(width,height,distance)` and
`SetupMillimeter(...)` are separate methods; the current call-site evidence
does not identify either as the setup used by the Rosie clock widget.

### Camera ownership and lookup

`Timeline::GetRenderCamera()` walks the timeline's camera references and
then parent nodes. This confirms that a scene may obtain its render camera
through its runtime timeline/ancestor chain rather than from serialized
Rosie widget wrapper properties. The 16 Rosie wrappers and the inspected
clock scene do not serialize camera projection fields.

The host-side chain recovered from Java is:
`FxWorkspace` → `FxCellSceneContainer` → `ItemContainer` →
`FxSceneContainer.setScene(widgetScene)`.
This provides the relevant attachment point to investigate, but it does
not yet prove which ancestor receives the camera.

### ProjectToZDepth is not evidence of the main render projection

`FxHost::ProjectToZDepth` is present in `libmode10fx.so`. Its recovered
call site is the drag controller's projected-point helper. Therefore this
routine is currently evidence for pointer/drag coordinate projection, not
for the main scene render pass. It must not be copied as the sprite renderer's
projection algorithm without further call-graph evidence.

## Implementation decision

No perspective transform or depth sort was wired into
`HtcM10TextureRenderer` in this change. The current renderer remains an
orthographic textured-quad renderer. Guessing a 45-degree projection from a
camera constructor default, or using the drag-only `ProjectToZDepth` path,
could distort the clock digits and weather scenes.

## Next native trace required

1. Recover the full disassembly and call references for
   `FxScene::CreateInstance`, `FxScene::LoadInternal`, `FxScene::Process`,
   and `FxScene::Render`.
2. Recover `Timeline::GetRenderCamera` callers and the code that populates
   the timeline camera references.
3. Trace the runtime host's root timeline/scene attachment from
   `FxWorkspace` / `FxCellSceneContainer` to the render timeline.
4. Find all call sites of `Camera::SetupDistance` and
   `Camera::SetupMillimeter` and identify the one used for the widget view.
5. Only then implement the corresponding view/projection and depth ordering
   in the Android renderer, with tests against the original 530x344 M10 scene
   Timeline.

This report deliberately distinguishes proven facts from unresolved runtime
ownership. No Sense4 Weather integration is involved in this stage.

## Additional cross-reference result from the full libmode10 disassembly

The latest native report contains the full ARM/Thumb disassembly around every
symbolically resolved reference to the camera constructor and projection
setup methods.

- The only visible direct `Camera::SetupDistance` branch annotation is in
  the `LayoutICU::LayoutParagraph` region (around 0x53bd4). This is a font
  layout path, not the Rosie/FxWorkspace render path; it is excluded as a
  widget-camera setup candidate.
- No direct `Camera::SetupMillimeter` caller is identified in the pinned
  `libmode10.so` disassembly.
- The constructor is called by a small allocation/factory thunk around
  0x58084. That thunk allocates 0x384 bytes and constructs a Camera. This
  proves Camera instances can be created through the native class factory,
  but does not prove that the widget host creates or attaches one.
- `Timeline::GetRenderCamera()` reads the camera references at offsets
  0x338 and 0x33c. If the first is empty, it walks parent nodes and checks
  their corresponding camera reference; it then falls back to the second
  reference on the current timeline. This narrows the missing write sites:
  recover the code that populates those two reference slots and the parent
  chain used by the workspace.

## Updated implementation boundary

The Android adapter must not synthesize a camera from the default
constructor values. The native code currently provides no verified call
that configures the Rosie widget camera with either projection helper.
The correct next target is the writer/initializer for Timeline offsets
0x338/0x33c and the workspace's root scene hierarchy. The renderer remains
unchanged until that ownership path is recovered.

## Confirmed camera-reference writer: Timeline::BuildUpdateTree

The expanded symbol and memory-access trace now recovers the writer that the
earlier exported-symbol-only scan missed.

- `Timeline::BuildUpdateTree()` at `0x75b68` clears the current render-camera
  reference at Timeline offset `0x338` when rebuilding the update tree.
- It walks the Timeline's child-node collection and invokes a child virtual
  lookup using the fixed six-character key `Camera` from entry 0 of the native string table.
  When the lookup returns a camera-bearing object, the routine stores the
  referenced object into `this + 0x338` and increments its reference count.
- The writer is therefore part of Timeline tree construction, not
  `FxScene::LoadInternal` and not the Camera constructor.
- `Timeline::GetRenderCamera()` at `0x758a8` first checks the current
  Timeline's `+0x338` reference. If absent, it walks `Node::GetParent()`
  and checks each ancestor's `+0x338`. If no ancestor supplies a camera, it
  checks the current Timeline's fallback reference at `+0x33c`.
- The Timeline constructor initializes both references to null. This is
  consistent with camera assignment being deferred until `BuildUpdateTree`.

### What is now established, and what remains

The native ownership model is no longer an unknown: the renderer camera is
resolved from the Timeline tree, and the normal reference is populated by
`BuildUpdateTree` after examining child nodes. The camera object's full construction/configuration path still needs to be
decoded before the Android adapter can reproduce its projection.
The reference at `+0x33c` is a separate fallback; it must not be treated as
the ordinary widget camera without tracing its writers.

Do not infer FOV, near/far clip, or widget projection from the constructor.
The known direct `SetupDistance` caller remains the text-layout path, not
the widget scene. The new native evidence resolves camera selection/ownership,
but does not yet prove the widget's effective projection parameters.

### Fixed child lookup key decoded: `Camera`

The static string table used by `Timeline::BuildUpdateTree` is now resolved
from the Thumb PC-relative literal and the helper at `0x4153c`. The helper
computes the native string hash; its call site passes length 6, and the
resolved bytes at the lookup base are exactly `Camera`.

This establishes the child lookup semantics more precisely: while building
its update tree, a Timeline checks child nodes for the special `Camera`
entry/property. When found, the referenced camera object is retained in
`Timeline + 0x338`. This is the ordinary render-camera assignment path.
`GetRenderCamera` then resolves that camera on the current Timeline or an
ancestor, with `+0x33c` as the local fallback.

The camera-selection algorithm is therefore recovered at the native
ownership level. Remaining work is to trace how the `Camera` entry is
authored/attached in the original host scene, how its instance is configured
for the widget Timeline, and how the native renderer consumes its projection.

### Additional ancestor filter decoded: `Timeline`

A separate PC-relative string reference in `Timeline::GetRenderCamera()`
resolves to the eight-byte key `Timeline`. While walking parent nodes, the
native routine queries this property on each ancestor; it only accepts that
ancestor's `+0x338` camera reference when the `Timeline` lookup succeeds.
The local `+0x33c` fallback is checked only after the ancestor walk.

This means camera inheritance is Timeline-gated, not an unconditional
"first ancestor with a camera" search. The Android adapter now models this
exact selection rule in `HtcM10CameraBinding`. This is ownership resolution
only; the effective camera projection remains unresolved.

The corrected lookup address is `0x000bdf97`; its raw bytes begin
`54 69 6d 65 6c 69 6e 65 00`, confirming the exact key `Timeline`.

### Camera class-factory registration recovered

The latest pinned `libmode10.so` trace now ties the allocation thunk to the
native class-registration table rather than treating it as an isolated
constructor wrapper.

- The ELF symbol table exposes
  `_ZTVN6fusion15ClassContainerTINS_6mode106CameraEEE` at `0x000ddfe0`.
- Its vtable address point begins at `0x000ddfe8`; the creator entry at
  `+0x08` is `0x00058085` (Thumb function address `0x58084`).
- That creator thunk allocates `0x384` bytes and calls
  `fusion::mode10::Camera::Camera()`.
- `ClassFactory::Create(unsigned int)` at `0x45060` obtains the
  `ClassContainer` and invokes its creator function at offset `+0x08`.

This confirms that Camera is a registered native mode10 class and that the
generic Fusion class factory can instantiate it. It does not yet show which
host object requests that class ID or attaches the resulting Camera to the
root Timeline. No direct caller of the factory thunk was found; creation is
dispatched through the class-container virtual creator entry.

The Android port now reproduces the recovered Timeline camera-reference
selection algorithm, but must still wait for the host's actual camera
construction/attachment and projection values before enabling perspective.

### Native class/property ID hash recovered

The helper at `0x4153c` is now fully decoded. It starts with `5381`,
updates `hash = hash * 33 + byte` for each ASCII byte, and clears the
high bit before returning. This is the native DJB2-style ID used both for
built-in class registration and for the special Timeline property lookups.

The adapter now implements this exact helper in `HtcM10ClassId.java` and
tests the recovered values:

- `Camera` → `0x2b4171ce`
- `Timeline` → `0x19930c9c`

These are native IDs, not guessed constants. The Camera factory can therefore
be referred to by the same identifier the original mode10 class factory
expects.

## Clock scene Camera-node audit (2026-12-30)

The original HTC clock APK was decoded again with the native mode10 class
registry added to `decode_m10_v2_scene_nodes.py`. The v2 scene decoder now
recognizes factory ID `0x2b4171ce` as native `Camera` and retains unnamed
Camera nodes instead of filtering them out.

For the exact `clock_weather.m10` scene:

- File size: 707,624 bytes; M10 version 2.
- 632 named controls were recovered.
- No node with native class `Camera` was found.
- No `Ortho`, `HorizontalFOV`, `VerticalFOV`, `NearClip`, `FarClip`,
  or `Viewport` camera-property block was emitted for this scene.

The separate Rosie audit also found no serialized camera properties in any
of the 16 widget-container scenes or in `Rosie_screen.m10`. Thus the clock
scene and its Rosie wrapper do not author the render camera. This is now a
source-backed negative finding, not just a failed text search.

### Consequence of the missing serialized Camera

The absence of a Camera child means the clock scene does not override the
normal graphics-device camera. Normal on-screen rendering uses the default
`GraphicsDeviceGL2` camera created during device initialization, unless an
explicit camera is pushed onto the graphics-device camera stack.

The Timeline ancestor lookup is still used by the separate
`TimelineGL2::RenderToFramebuffer()` snapshot/offscreen path. In that path,
the root Timeline or an ancestor may supply the Camera reference at
`+0x338`, with the local fallback at `+0x33c`.

The Camera class factory is therefore useful for decoding serialized or
runtime-created Camera nodes, but the normal clock render camera is created
by `GraphicsDeviceGL2::Initialize()`, not by a Camera child in the M10 scene.

### Exact native Camera constructor defaults

The original `Camera::Camera()` constructor at `0x44ef8` initializes
the registered camera property storage with these values:

| Property | Constructor default |
|---|---:|
| Ortho | `false` |
| HorizontalFOV | `0.0°` |
| VerticalFOV | `45.0°` |
| NearClip | `0.1` |
| FarClip | `2.0` |
| Viewport | `[0, 0, 800, 480]` |

The float constants were decoded directly from the constructor's PC-relative
literals: `0x42340000 = 45.0`, `0x3dcccccd ≈ 0.1`,
`0x40000000 = 2.0`, `0x44480000 = 800.0`, and
`0x43f00000 = 480.0`. The horizontal FOV and the first two viewport
coordinates are initialized to zero.

These exact constructor defaults are now represented by
`HtcM10CameraDefaults.java` with JVM tests. They are metadata for a newly
constructed native Camera, not proof of the effective projection used by
the Rosie clock. In particular, the 800×480 default must not replace the
known 530×344 widget scene viewport without finding the host-side override.

## Confirmed normal-render camera: GraphicsDeviceGL2 default 2D camera

The actual device camera creation path is now recovered from the original
`libmode10GLES20.so` and `libmode10fx.so`:

1. `FxHost::SetupView()` obtains the current `FxView` surface and initializes
   the graphics device for that surface.
2. `GraphicsDeviceGL2::Initialize(void*, DeviceFormat, Size<int>, ...)`
   allocates a `CameraGL2`, calls its constructor, and stores the reference
   at device offset `+0x11c`.
3. `GraphicsDeviceGL2::Get2DCamera()` returns that `+0x11c` reference.
   `GetActiveCamera()` returns the top of the explicit camera stack when
   nonempty, otherwise it returns the default `+0x11c` camera.
4. `TimelineGL2::InternalRender()` obtains `GraphicsDevice::GetActiveCamera()`
   and reads its vertical FOV and viewport while building the centralized
   viewport. Thus ordinary view rendering uses the device camera even though
   `clock_weather.m10` contains no serialized Camera node.
5. `Timeline::GetRenderCamera()` is imported by the GLES2 backend and is
   called in `TimelineGL2::RenderToFramebuffer()` for the offscreen
   framebuffer/snapshot path. Its ancestor-Timeline lookup remains relevant
   there; it is not evidence that the normal on-screen render needs a
   Camera child inside the clock scene.

### Exact default device-camera projection setup

`GraphicsDeviceGL2::Initialize()` calls the base
`Camera::SetupMillimeter()` with these arguments, derived from its actual
surface size `width × height`:

- viewing distance: `50.0 mm`;
- reference horizontal physical extent: `36.0 mm`;
- physical vertical extent: `36.0 × height / width mm`;
- viewport pixel dimensions: the actual surface width and height;
- pose/setup flag: `true`.

The base method then sets:

- `Ortho = false`;
- `VerticalFOV = -2 × atan((physicalHeight / 2) / 50) × 57.29578018`;
- `HorizontalFOV` remains its constructor default `0`;
- `Viewport = [0, 0, width, -height]`;
- `NearClip = 0.1`;
- `FarClip = 10000.0`.

The negative vertical FOV and negative viewport bottom are intentional
native values; preserve both signs. The camera's constructor defaults
(`VerticalFOV=45`, `FarClip=2`, `Viewport=[0,0,800,480]`) are immediately
overridden by this device initialization path.

The Android adapter now ports these exact projection/viewport inputs in
`HtcM10DeviceCameraSetup.java`, with JVM tests for both 800×480 and the
clock scene's 530×344 viewport. The remaining camera detail is the pose
created by the final `SetupMillimeter(..., true)` branch; until that transform
is fully decoded, the adapter must not pretend the view matrix is known.

### Camera position property from SetupMillimeter(..., true)

The final boolean branch of `Camera::SetupMillimeter()` is no longer
unresolved. It builds a three-component value and assigns it through the
`TransformNode.Position` property at Camera offset `+0x7c`. The property
registration confirms that `+0x7c` is `Position`.

The vector components are:

- `x = widthPixels / 2`;
- `y = heightPixels / 2`;
- `z = focalLengthPixels`, where
  `focalLengthPixels = (heightPixels / 2) / tan(halfVerticalFov)`.

Here `halfVerticalFov = atan((physicalHeightMm / 2) / 50)`. This is the
native focal-length-in-pixels calculation, not a guessed camera-distance value.
The Android adapter now reproduces the vector in
`HtcM10DeviceCameraSetup.cameraPosition()` and tests the 800×480 and
530×344 cases.

`CameraGL2::InternalUpdate()` first updates the TransformNode world matrix,
then calculates and caches its inverse as the view matrix. The exact property
vector is therefore known, but the final Android integration must still use
the same matrix convention and camera-space handedness as the native
TransformNode path; do not replace this with an unverified translation sign.

## Current Android renderer status (2026-12-30)

The remaining-camera warnings in the earlier intermediate sections above are
superseded by the completed native matrix recovery and Android integration:

- `HtcM10CameraMatrices.viewMatrix()` now applies the inverse camera
  translation recovered from `CameraGL2::InternalUpdate()`.
- `projectionMatrix()` uses the native signed vertical FOV, negative
  viewport height, near/far planes and OpenGL perspective layout.
- `HtcM10TextureRenderer` now projects each M10 quad through that camera
  instead of drawing the scene only in XY.
- The renderer computes the native camera-space depth from the transformed
  negative `PivotPosition` reference point.
- `HtcM10DepthSort` applies Timeline-scoped back-to-front queues, including
  `DepthSortLevel`, and the clock scene's `Pre-comp 1` queue is enabled.

The Android adapter and JVM tests passed on commit
`ea29c5fe01e573114a5f86943df9e353647a0928`. This is a successful
source/build/test milestone, not a rendering test on the RugOne Xever 7.
Native GL batching, masks/material state, clipping and the full effect path
remain outside the current Canvas renderer.


## Homogeneous frustum clipping integrated (2026-12-30)

The Android renderer previously projected four quad corners independently and
discarded the entire sprite if any corner crossed the near plane. Native GL
clips primitives in homogeneous clip space instead; a partially visible quad
must not disappear merely because one vertex is outside the view volume.

The adapter now includes `HtcM10CameraClipper`, a six-plane
Sutherland–Hodgman implementation over `[clipX, clipY, clipZ, clipW, u, v]`.
It clips against left, right, bottom, top, near and far planes before
perspective division, interpolating texture coordinates at each intersection.
The resulting convex polygon is fan-triangulated; each triangle is mapped
from its interpolated source UV coordinates to surface pixels and clipped on
Canvas before drawing. This preserves partially visible geometry at the
frustum boundaries rather than rejecting whole sprites.

JVM tests cover fully-inside quads, side-plane clipping with UV interpolation,
near-plane intersection, and complete rejection behind the near plane.
The adapter also reads each Sprite's `AntiAliased` property and applies it to
the bitmap filtering flag rather than forcing filtering for every texture.

The test-and-build workflow for commit
`572aac6d4393eaf81d1a15550dbf94f58b2d5092` completed successfully: JVM
tests, Android debug assembly, and native runtime analysis all passed. The
per-sprite filtering adjustment is being checked separately.

This remains a Canvas compatibility implementation, not the original GL
pipeline: stencil/mask operations, material state, shader/effect passes and
depth-buffer behavior still require native recovery.
