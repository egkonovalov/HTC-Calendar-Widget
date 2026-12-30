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