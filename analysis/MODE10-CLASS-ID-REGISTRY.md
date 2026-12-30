# HTC mode10 native class ID registry

Recovered from the pinned `libmode10.so` ARM/Thumb disassembly.

## Native hash algorithm

The helper at `0x4153c` starts with `5381`, applies
`hash = hash * 33 + byte` for every ASCII byte, then clears bit 31.
The same helper is used by the mode10 class-registration initializer and
Timeline's special property lookups.

## Built-in class registrations

| Native class | Class ID |
|---|---:|
| Timeline | `0x19930c9c` |
| TransformNode | `0x71a430e7` |
| Null | `0x7c89d520` |
| Camera | `0x2b4171ce` |
| Light | `0x0d999e3d` |
| Model | `0x0daef3d6` |
| Sprite | `0x51a63a9c` |
| Text | `0x7c8cdcea` |
| Font | `0x7c8558dc` |
| PolygonalFont | `0x6c80bf31` |
| Texture | `0x3a31ad76` |
| Material | `0x4c4bb974` |
| Sound | `0x0e1bd04e` |
| SoundClip | `0x5d2dde16` |
| GaussianBlurEffect | `0x17bce842` |
| BlendModeEffect | `0x2be6a1bc` |
| DirectionalBlurEffect | `0x51c58a15` |
| Mesh | `0x7c890592` |

The sequence is extracted from `fusion::mode10::Initialize()` and the
IDs are calculated using the native helper's exact arithmetic. The Camera
registration corresponds to the `ClassContainerT<Camera>` vtable at
`0x000ddfe0`, whose creator slot points to the Camera allocation thunk
at `0x58084`.

## Android adapter port

- `HtcM10ClassId.java` implements the native hash and maps all 18 built-in
  IDs back to their native class names.
- `HtcM10ClassIdTest.java` verifies Camera/Timeline IDs and round-trips
  every recovered class name through the hash/registry.
- `HtcM10CameraBinding.java` uses the recovered Camera/Timeline property
  semantics to reproduce the native render-camera reference selection.

This registry is metadata for decoding and ownership recovery. It does not
imply that every listed class is present in the clock scene.
