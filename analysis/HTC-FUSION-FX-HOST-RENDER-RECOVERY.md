# HTC Fusion FX host and camera recovery

Date: 2026-12-30

## Verified Java host path from the original HtcClock3DWidget source artifact

The original APK's WeatherClockWidgetView.onCreate() does not construct a camera or set projection parameters. It calls:

- getHost().createScene(ClockUtils.getClockPath(clockType, true), true) for portrait;
- the same Widget$Host.createScene(path, true) for landscape when supported.

The weather subscene is also obtained through Widget$Host.createScene(path, true), then assigned to the parent FxSceneContainer. The clock provider delegates rendering ownership to the Rosie widget host; it does not own a FxView instance and contains no Java-side camera setup.

The decompiled Rosie Widget.Host interface is decisive: it exposes createScene(String, boolean), destroyScene(FxScene), getContext(), worker/sensor/activity and interaction methods. It exposes no FxView, FxViewObject, camera, projection, or surface-size method. WidgetProvider stores this interface implementation as mHost and injects it into each Widget.Base instance. The implementation is outside the app-level interface and is supplied by the Rosie host runtime.

The original com.htc.fusion.fx.FxView implementation confirms the render-surface lifecycle:

1. FxView.initialize() creates FxViewObject through native FxViewObject.create(this).
2. It creates an internal FxSurfaceView, a real Android SurfaceView.
3. FxSurfaceView.surfaceChanged(holder, format, width, height) forwards holder.getSurface(), format, width and height to native FxViewObject.setSurface(...).
4. surfaceDestroyed() forwards setSurface(null, 0, 0, 0).
5. FxViewObject exposes native createScene, addScene, removeScene, pauseRendering, resumeRendering, captureBackBuffer, and setSurface. There is no Java API for setting a camera, FOV, near/far plane, or viewport.

This establishes that camera setup is not performed by WeatherClockWidgetView or the public Java FxView wrapper. It is internal to the native Fusion host/render path (or Rosie host integration), with surface dimensions passed into that native path.

## Consequence for the Android 16 port

Do not infer a camera position or FOV from the widget's visible bounds. The original widget's Java layer supplies scene paths and delegates to the Rosie host; native Fusion owns the render surface and camera state. The Android adapter's Canvas renderer currently lacks that host layer, so its XY-only projection is not equivalent to the original.

The native M10 camera exposes Ortho, HorizontalFOV, VerticalFOV, NearClip, FarClip, and Viewport. Native Timeline::GetRenderCamera() resolves camera references from the timeline/ancestor chain. The two reference M10 clock scenes do not serialize an explicit camera in their decoded control records. Therefore the missing piece is the native host's default camera creation/configuration, not a camera object hidden in the clock scene.

## Confirmed implementation boundary

- Recovered: scene creation entry point, orientation-specific scene path selection, weather subscene attachment, Rosie Widget.Host interface contract, SurfaceView lifecycle, native surface dimensions/format forwarding, native backbuffer capture API.
- Not yet recovered: Rosie host's concrete Widget.Host implementation and FxView ownership/attachment code, native default-camera creation, actual camera parameter values, and exact camera-to-surface viewport mapping.
- Not implemented: no guessed FOV, camera distance, or perspective constants have been introduced into the Android renderer.

## Next trace

Continue from the concrete Rosie Widget.Host implementation and the native FxViewObject::setSurface / render-host callback path. The required trace is:

Widget$Host.createScene -> concrete Rosie host -> host-owned FxView/FxViewObject -> native setSurface(width,height) -> default camera setup -> Timeline::GetRenderCamera -> GraphicsDevice render/depth passes.

The original source artifact contains the application, decompiled Rosie interface, and decompiled Fusion Java wrapper, but not the concrete Rosie framework host implementation or the complete native host callback implementation. The missing host layer must be obtained from the matching Rosie framework/native host before the projection can be called faithful.

## Native camera field and projection trace (2026-12-30)

A second pass over the ARM disassembly of the reference `libmode10.so` recovered the camera property layout and the two projection setup routines. These are symbol/disassembly findings, not yet a recovered Rosie host call site.

### Camera property storage

`Camera::RegisterProperties()` registers the six camera properties in this order:

| Property | Camera object offset |
|---|---:|
| `Ortho` | `+0x2a0` |
| `HorizontalFOV` | `+0x2c4` |
| `VerticalFOV` | `+0x2e8` |
| `NearClip` | `+0x30c` |
| `FarClip` | `+0x330` |
| `Viewport` | `+0x354` |

The offsets are confirmed by the property-registration calls in `Camera::RegisterProperties()` at `0x42bc8`; they are not inferred from the scene JSON.

### SetupDistance

`Camera::SetupDistance(width, height, distance)` at `0x44b1c` reads and writes the registered camera fields. It uses the supplied distance and viewport-related values, evaluates `atan`, doubles the resulting angle, and writes the resulting FOV through the registered property interface. The routine also updates the camera's near/far and viewport-related properties. This is a computed projection path, not a fixed FOV constant.

### SetupMillimeter

`Camera::SetupMillimeter(width, height, focal/physical parameter, ... , flag)` at `0x44c5c` evaluates `atan` for half-dimensions and then `tan` to derive projection values. It writes the FOV-related properties and updates the same camera property set. The final boolean gates an additional update path. Exact semantic names for every scalar argument are intentionally not assigned until the Rosie caller is recovered.

### Render-camera lookup

`Timeline::GetRenderCamera()` at `0x758a8` first checks the timeline's direct camera reference at offset `+0x338`. If absent, it walks `Node::GetParent()`, checks each ancestor for the special `Timeline` property, and only then accepts that ancestor's `+0x338` camera reference. If no eligible ancestor provides one, it falls back to the current timeline's `+0x33c` reference. This confirms that the clock timeline can inherit a camera from a Timeline-bearing ancestor host node even when its own M10 scene contains no Camera control.

### What this narrows down

The remaining unknown is now specific: find the concrete Rosie host call site that creates/attaches the root scene and invokes either `SetupDistance` or `SetupMillimeter`, including the values passed from the actual surface dimensions and widget bounds. Until that caller is recovered, the Android adapter must keep the camera projection explicitly marked as incomplete rather than approximating the original with guessed constants.


## Fusion host native symbols recovered from libmode10fx.so

The matching reference repository also contains `stockrom/system/lib/libmode10fx.so`. Its ELF dynamic symbol table is available and resolves the previously missing host-side functions. This is a stronger lead than the M10 scene library alone:

| Native function | Address | Size | Relevance |
|---|---:|---:|---|
| `FxView::SetSurface(void*, DeviceFormat, width, height)` | `0xc2865` | 356 bytes | Receives the Java Surface and dimensions |
| `FxHost::OnViewSurfaceChanged(FxView*)` | `0xa84f9` | 70 bytes | Host callback after surface changes |
| `FxHost::SetupView(FxView const&)` | `0xabd11` | 684 bytes | Host-side view setup |
| `FxHost::CreateDevice()` | `0xa7c55` | 44 bytes | Graphics device creation |
| `FxHost::RenderView(FxView const&)` | `0xa7c81` | 108 bytes | Per-view render dispatch |
| `FxHost::RenderThread_SetupFrame(...)` | `0xa7fe9` | 74 bytes | Render-frame setup |
| `FxHost::ProjectToZDepth(Matrix4, Vector4, ...)` | `0xa77f1` | 1000 bytes | Host projection/depth conversion |
| `FxHost::GetHost(bool)` | `0xaafb5` | 184 bytes | Native host selection/creation path |

The JNI entry point `Java_com_htc_fusion_fx_FxViewObject_setSurface` is at `0xc29c9` (352 bytes) and is adjacent to the `FxView::SetSurface` implementation. This ties the Java SurfaceView callback directly to the native Fusion view and host lifecycle.

### Updated trace target

The next native call chain to disassemble is now bounded to actual symbols:

`Java_FxViewObject_setSurface` -> `FxView::SetSurface` -> `FxHost::OnViewSurfaceChanged` -> `FxHost::SetupView` -> `FxHost::CreateDevice` / `RenderThread_SetupFrame` -> `FxHost::ProjectToZDepth`.

The symbol table also confirms that the native host has an explicit world-to-screen/depth projection helper. This may expose the effective camera/viewport mapping without guessing FOV values. The symbols alone do not prove the exact call order or arguments; those still require instruction-level call-site tracing.

The native host implementation is therefore no longer an entirely missing black box: the exact surface, setup, render and projection functions have been located. Their disassembly and call-site argument recovery are the next task.


## Rosie concrete host path recovered from decompiled framework sources

The Rosie framework source bundle contains the previously missing Java-side owner implementation. The actual chain is now explicit:

1. Launcher.onCreate() constructs FxWorkspace, then creates HostWidgetManager(new HostActivityBridge(this, mFxWorkspace.getViewObject())).
2. HostWidgetManager implements WidgetManager.Host; its createScene(path, visible) delegates to its Owner.
3. The concrete owner is com.htc.launcher.HostActivityBridge.
4. HostActivityBridge.createScene(path, visible) calls FxSceneLoader.create(path), then the static FxScene.create(loader, visible). It does not call FxView.createScene() and does not attach the scene with FxViewObject.addScene().
5. HostActivityBridge receives the workspace's FxViewObject, but its only use of that object in the recovered class is setPackageResourcePath(path) when provider packages are added.
6. The workspace itself is FxWorkspace extends FxView; its initFxWorkspace() sets the Fusion surface pixel format (when wallpaper composition requires it) and calls loadFxWorkspace(false).

This corrects the earlier assumption that the widget scene is created directly through the visible workspace FxViewObject. The widget's root scene is created through the static native scene factory, while the workspace FxViewObject establishes the shared Fusion host/resource context.

### Consequence for camera recovery

The camera is not configured in HostActivityBridge.createScene(); the recovered Java owner only loads the scene and visibility flag. Therefore the default camera/viewport setup must occur in the native static FxScene.create path or in the shared FxHost established by FxWorkspace, not in widget-specific Java code.

The next native trace should include the static JNI entry for FxScene.create(FxSceneLoader, boolean) in addition to the already located FxViewObject.setSurface chain. The two paths likely converge at the shared native host/scene graph, but that convergence must be demonstrated by call sites rather than assumed.

### Widget container geometry clue

FxWorkspace creates a widget container scene with FxScene.create(path, true) using an M10 path selected by layoutHelper.getM10PathByWH(spanX, spanY). Thus the native root scene receives a container whose dimensions are selected from the widget's grid span. The weather-clock widget's own subscene is then loaded under that container through the Widget.Host.createScene contract. This gives a concrete geometry input to investigate when tracing native camera setup.


## Call-site verification in libmode10fx.so

Instruction-level Thumb call scanning was run over the executable .text section (ELF32 little-endian ARM). This resolves an important ambiguity in the symbol list:

- FxHost::SetupView is called from FxHost::RenderThread_UpdateViews (call site 0xabff6 -> 0xabd10). It is part of the render-thread per-view update path.
- FxHost::RenderThread_SetupFrame is called from the render loop (0xac126 -> 0xa7fe8).
- FxHost::ProjectToZDepth is called from FxDragControl::DragController::GetProjectedPoint (0xd725e -> 0xa77f0), not from SetupView or the main render pass. Therefore ProjectToZDepth is a pointer/drag-coordinate helper; it must not be treated as the main scene camera projection implementation.
- FxHost::OnViewSurfaceChanged checks FxView::HasSurface and calls ClearViewSurface when the surface is no longer valid. It is a lifecycle notification, not a camera setup function.
- FxHost::SetupView calls FxView::GetSurface and checks FxView::IsRendering, then performs graphics-device/property-manager setup. There is no direct call from SetupView to ProjectToZDepth or to the camera setup routines recovered in libmode10.so.

### Revised conclusion

The surface/view path and the camera projection path are distinct. The camera object is part of the M10 scene graph and its setup routines live in libmode10.so. The host's ProjectToZDepth symbol is used for drag interaction only. The remaining camera task is to recover how the M10 scene graph supplies/inherits its Camera node and which parent scene owns it; the Rosie wrapper scene/container hierarchy is now the most relevant lead. Do not implement ProjectToZDepth as the widget's render projection.


## Exact Rosie scene/container hierarchy

The full widget placement path is now recovered from FxScreen, FxSceneManager and ItemContainer:

- FxScreen.getM10PathByWH(spanX, spanY) indexes the widget_containers resource array at ((spanX - 1) * 4) + (spanY - 1). The selected wrapper M10 is therefore specific to the widget's grid span, not the widget package.
- FxScreen.addItem() loads the widget's own M10 scene through FxSceneManager.getFxScene(path, widgetId, orientation), then builds an ItemContainer around that child scene and attaches the container to the screen's FxCellSceneContainer.
- FxSceneManager creates the item M10 through the static FxScene.create("Port/scenes/" + path, true) (and the corresponding Land path on tablet). It caches scenes by path, widget ID and orientation.
- ItemContainer.setContainer("container") resolves the FxSceneContainer control in the wrapper scene; ItemContainer.setItem(widgetScene) calls FxSceneContainer.setScene(widgetScene). The widget's root M10 is thus nested inside a Rosie-selected wrapper M10.
- FxWorkspace.setupFloating() uses the same wrapper path selection and nests the widget scene inside it for drag/floating state, confirming the wrapper is not incidental to normal placement.

This is the strongest concrete lead for the camera inheritance: the renderer does not necessarily use a camera authored in the widget's own M10. It can inherit the wrapper/screen camera through the parent node chain, matching Timeline::GetRenderCamera's ancestor walk. The next investigation must decode the actual widget_containers array and the wrapper M10 camera node/properties, then compare its transform/viewport to the clock widget's child scene. No camera constants are to be guessed.

## Camera reference binding recovered in Timeline update-tree construction

The follow-up native trace recovered the concrete writer for the camera
reference described above:

- `Timeline::BuildUpdateTree()` at `0x75b68` clears the normal camera
  reference at `Timeline + 0x338`, walks the child-node collection, and
  queries each child using the fixed native key `Camera`.
- The key was decoded from the exact PC-relative string table used by the
  lookup helper; the same table contains `TransformNode`, `Node`,
  `Ortho`, `HorizontalFOV`, `VerticalFOV`, `NearClip`, `FarClip`,
  and `Viewport`.
- If the child lookup yields a camera reference, the Timeline retains it in
  `+0x338`. This is the ordinary camera-binding path.
- `Timeline::GetRenderCamera()` checks that local reference, walks
  `Node::GetParent()` and checks ancestors, then falls back to the local
  `+0x33c` reference.

This proves how a Timeline binds to a camera already present in its child
tree. It does not yet identify where the Rosie/Fusion host creates or
attaches the root `Camera` child, nor the actual projection values used by
the 530×344 clock viewport. The adapter therefore remains orthographic;
the camera ownership algorithm is recovered, but the host camera instance
and its configuration are not yet reproduced.

## Ported camera ownership algorithm

The recovered selection logic is implemented in
`HtcM10CameraBinding.java`, with unit coverage in
`HtcM10CameraBindingTest.java`.

- `findChildCamera()` mirrors `Timeline::BuildUpdateTree()`: it inspects
  children in order and returns the first non-null special `Camera`
  reference.
- `resolveRenderCamera()` mirrors `Timeline::GetRenderCamera()`: local
  `+0x338` first; then parent traversal gated by the `Timeline` property;
  finally the current Timeline's `+0x33c` fallback.
- The resolver rejects cyclic parent chains instead of looping forever.
- Camera is an opaque handle at this stage. No projection defaults or
  guessed FOV values are introduced.

This is a faithful port of the recovered reference-selection algorithm, not
yet a complete camera renderer. The native host's actual camera instance,
surface-to-viewport mapping, and projection values remain open.

The native parent-lookup key was independently decoded from the Thumb
PC-relative literal: address `0x000bdf97`, bytes
`54 69 6d 65 6c 69 6e 65 00` (`Timeline`). The earlier interim
interpretation as `Viewport` was incorrect and has been replaced in the
adapter and tests.

## Native Camera class creation path

The pinned `libmode10.so` also identifies Camera as a registered class:

- `ClassContainerT<Camera>` vtable: `0x000ddfe0`.
- Its creator slot resolves to Thumb address `0x58084`.
- The creator allocates a Camera object (`0x384` bytes) and invokes
  `Camera::Camera()`.
- `ClassFactory::Create(unsigned int)` dispatches through the creator slot
  at `ClassContainer + 8`.

This establishes that the native class factory can instantiate Camera.
The actual caller/class ID used by the Rosie workspace is not yet recovered,
and the widget-specific camera's projection properties remain unknown.

## Native GraphicsDevice depth-queue path

The full `GraphicsDevice::Render(Node*)` disassembly at `0x5073c`
provides another concrete part of the original render path:

- `Timeline::PolicyRender()` calls `GraphicsDevice::Render(Node*)` for
  the nodes selected for rendering.
- `GraphicsDevice::SortAndRender()` also dispatches each queued node
  through that renderer.
- The renderer obtains the node's world transform, obtains the active
  graphics-device matrix through a virtual device method, transforms the
  node's reference point into that device space, and uses the resulting
  depth value to place the node in the depth-sorting queues.
- The function maintains two separate depth queues (node pointers and
  depth/reference values) and invokes `FlushDepthSorting()` when the
  relevant rendering group changes.

This confirms that native depth ordering is not simply the M10 `Layer`
number or local Z. It is based on a point transformed into the graphics
device's view space. The Android renderer's current layer/source-order sort
is therefore only a temporary 2D ordering approximation.

The view-matrix provider is the active `CameraGL2` selected by
`GraphicsDeviceGL2::GetActiveCamera()`. The default camera is created during
`GraphicsDeviceGL2::Initialize()` and stored at device offset `+0x11c`;
an explicit camera stack entry overrides it. The exact device projection
inputs and `TransformNode.Position` property generated by
`Camera::SetupMillimeter(..., true)` are now ported to
`HtcM10DeviceCameraSetup.java`. `CameraGL2::InternalUpdate()` calculates
the inverse of the camera world transform for its view matrix. The remaining
work is to match the native transform/matrix convention in the Android
renderer and port the native depth-queue semantics before enabling
perspective projection.

## Superseding on-screen camera and depth-sort findings (2026-12-30)

The earlier sections above contain intermediate hypotheses about a host-owned
root Timeline camera. The following native call-path findings supersede those
hypotheses for ordinary on-screen rendering:

- `GraphicsDeviceGL2::Initialize()` creates the default `CameraGL2` and
  stores it at device offset `+0x11c`.
- `GetActiveCamera()` returns the top of the explicit camera stack, or this
  default device camera when the stack is empty.
- `TimelineGL2::InternalRender()` obtains that active camera and uses its
  viewport and vertical FOV. The clock scene does not need a serialized
  Camera child for normal rendering.
- `Timeline::GetRenderCamera()` is called by
  `TimelineGL2::RenderToFramebuffer()` for the separate offscreen/snapshot
  path. Its ancestor-Timeline lookup remains ported, but is not the normal
  on-screen camera selection mechanism.

### Default device camera values

`GraphicsDeviceGL2::Initialize()` calls
`Camera::SetupMillimeter(50, 36 × height / width, width, height, true)`.
The resulting camera state is:

- `Ortho=false`, `HorizontalFOV=0` (constructor default);
- `VerticalFOV=-2 × atan((physicalHeight / 2) / 50) × 57.29578018`;
- `Viewport=[0,0,width,-height]`;
- `NearClip=0.1`, `FarClip=10000`;
- `TransformNode.Position=[width/2,height/2,(height/2)/tan(halfVerticalFov)]`;
- identity rotation and scale inherited from the TransformNode constructor.

`CameraGL2::CalculateProjection()` builds the conventional OpenGL
perspective matrix from those properties. `CameraGL2::InternalUpdate()`
builds the view matrix as the inverse of the camera world transform.

These values and matrix operations are ported in
`HtcM10DeviceCameraSetup.java` and `HtcM10CameraMatrices.java`.
`HtcM10TextureRenderer` now projects each textured quad through this camera
instead of drawing only its XY coordinates.

### Native Timeline depth sorting

`GraphicsDevice::Render(Node*)` uses the active view matrix to transform the
node's negative `PivotPosition` reference point and obtains camera-space Z.
A Timeline with `DepthSort=true` establishes a depth-queue context at its
`DepthSortLevel`; queued descendants are sorted back-to-front and flushed
when the context ends or is interrupted by a non-depth-sorted node. The
decoded clock scene contains a `Pre-comp 1` Timeline with
`DepthSort=true`, `DepthSortLevel=2`.

The Android adapter now includes `HtcM10DepthSort.java` and applies
Timeline-scoped back-to-front ordering in `HtcM10TextureRenderer`, using the
same camera-space Z and PivotPosition reference point. This is a source-level
port of the recovered queue ordering; exact native GL batching, material
state, clipping and nested device-state behavior remain to be matched.

The adapter has not yet been validated on the RugOne Xever 7. A successful
JVM/Gradle build is not equivalent to a device rendering test.

The queue key is a 32-bit camera-space float, not a double. In
`GraphicsDevice::Render()` the native code accepts only negative camera-space
Z values, bitwise-inverts the IEEE-754 float bits, and stores that key with the
node pointer. `SortAndRender()` passes the arrays to `RadixSortF_8`, an
8-bit-digit radix sort over the 32-bit keys. This orders farther (more
negative Z) nodes before nearer nodes. The adapter's ascending
camera-space-Z comparator reproduces that ordering; source order is retained
for equal depths.

### Corrected native depth-sort scope boundaries (2026-12-30)

A second instruction-level pass over `GraphicsDevice::Render(Node*)`
(`0x5073c`) corrects the earlier simplified description above.

- The node's native depth-sort flag is read at node offset `+0x308`;
  its `DepthSortLevel` value is read at `+0x310`.
- When a depth-sorted Timeline is entered while the device depth-sort
  context at device offset `+0x80` is zero, the renderer saves the current
  queued-node count at `+0x8c`, writes the Timeline's level into `+0x80`,
  and invokes the Timeline's render method.
- After the Timeline render returns, the previous device context is restored
  and `FlushDepthSorting(savedQueueCount)` is called. The argument is the
  queue start index, so only entries accumulated by this Timeline scope are
  sorted/rendered at that boundary.
- If a nested depth-sorted Timeline is encountered while a depth-sort context
  is already active, the nonzero context takes the alternate path: it does
  not replace the active level or open an independent inner flush scope.

Therefore the native queue boundary is the outermost active DepthSort
Timeline's render completion, not an arbitrary change of `DepthSortLevel`
or a generic non-depth-sorted leaf. `DepthSortLevel` is a device rendering
context value, not a per-sprite sort-group identifier. The adapter now
retains the outermost active DepthSort Timeline as the queue owner when it
walks nested ancestry; it no longer lets a nested flag replace that owner.
This is still an Android Canvas approximation and does not reproduce native
GL state/batching.

### Timeline DepthTest state and Canvas limitation

The Timeline property registration and GLES2 backend confirm a separate
`DepthTest` setting in addition to `DepthSort`:

- `DepthTest` is tri-state: `-1` means inherit/leave device state unchanged,
  `0` disables GL depth testing, and `1` enables it.
- `TimelineGL2::PreRenderChildren()` reads this value and calls
  `GraphicsDevice::SetDepthTestEnabled()` when it is explicit.
- `DepthSort` and `DepthSortLevel` are separate properties consumed by
  `GraphicsDevice::Render()` to establish the CPU-side depth queue.

The Canvas adapter has no hardware Z buffer. It therefore uses the same
camera-space pivot depth for a back-to-front painter-order approximation
inside active DepthTest subtrees, while keeping the recovered native
DepthSort queue behavior separate. This is not pixel-identical to GL
per-fragment depth testing; exact parity requires a GLES renderer or a
software per-pixel depth buffer.

### Sprite material defaults

The native `Sprite::RegisterSpriteProperties()` table identifies the
serialized sprite fields `Size`, `DiffuseColor`, `DiffuseMap`,
`BlendMode`, `AntiAliased` and `Vertices`. The constructor initializes
`DiffuseColor` to white, `BlendMode` to enum value 2 and
`AntiAliased` to false. The decoded New Desire sprite records carry the
same white diffuse color and mode-2 default. The Canvas texture renderer now
keeps edge antialiasing disabled unless the control explicitly requests it,
while retaining filtered bitmap sampling and inherited opacity.

The exact GLES blend-factor mapping for non-default BlendMode values is not
yet ported. The current scene uses the constructor's default mode; the Canvas
path retains standard source-over compositing for that case.
