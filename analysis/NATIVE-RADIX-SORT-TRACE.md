# Native mode10 depth radix-sort trace

Date: 2026-12-30  
Branch: `port/new-desire-clock-weather`

## Source evidence

The pinned ARM `libmode10.so` exports:

- `GraphicsDevice::SortAndRender(unsigned int)` at `0x50688`;
- `RadixSortF_8(float*, float*, unsigned int*, unsigned int*, unsigned int)` at `0x50498`;
- `GraphicsDevice::FlushDepthSorting(unsigned int)` at `0x50700`.

The complete disassembly is preserved in native runtime report run
`52840647969`, artifact `18278322522`.

## Recovered algorithm

`RadixSortF_8` performs four least-significant-byte passes, in this order:

1. bits 0–7;
2. bits 8–15;
3. bits 16–23;
4. bits 24–31.

Each pass builds a 256-entry histogram, converts it to bucket offsets, and
scatters keys and their associated index/payload values in input order.
The forward scatter and cumulative bucket offsets make each pass stable.
The resulting order is ascending by the **unsigned raw 32-bit IEEE-754 key
representation**.

Critically, this routine does not perform a sign-aware float transform
before radix sorting. It is not equivalent to Java `Float.compare` for
negative values. For example, positive float bit patterns sort before
negative float bit patterns in this native unsigned-bit ordering.

## Integration boundary

`GraphicsDevice::SortAndRender` passes the device's prepared key array at
offset `+0x98`, a temporary key array at `+0xb8`, the node/payload array at
`+0x88`, and a temporary index array at `+0xa8`. It then renders nodes in
the returned index order.

The radix primitive itself is now ported as
`HtcM10NativeFloatRadixSort`, with JVM tests for unsigned raw-bit ordering
and stability. It is deliberately **not yet wired into**
`HtcM10DepthSort`: the remaining missing link is the exact producer of the
prepared key values and their relationship to camera-space depth. Until the
key-generation path is recovered, replacing the existing geometric
back-to-front comparator with raw-bit sorting would be unjustified.

## Next native target

Recover the body and callers of `GraphicsDevice::Render(Node*)` and trace
the writes to the device key array at `+0x98`. This will establish whether
the native key is a positive camera-space depth, a transformed distance, or
another sortable representation, and will determine the correct bridge
between the Android camera-space depth and the native radix primitive.


## Depth-key producer recovered from GraphicsDevice::Render(Node*)

The follow-up report from run `52841907326` includes the full function
`GraphicsDevice::Render(Node*)` at `0x5073c`. Its depth-queue path now
closes the missing link between the radix primitive and camera-space depth.

For a renderable node, the native path:

1. obtains the node transform matrix through the node vtable;
2. obtains the pivot/reference position from the node's pivot-position
   accessor at `+0x144`, falling back to the inline vector at `+0x148`;
3. negates all three pivot-position components;
4. transforms that reference point by the node world transform;
5. transforms the resulting point by the active graphics-device camera
   transform and reads camera-space Z;
6. only queues the item when that Z value is negative (the point is in front
   of the camera in the native handedness);
7. bitwise-complements the raw IEEE-754 Z bits and stores that 32-bit key in
   the device float-key array at `+0x98`, while storing the node pointer in
   the node array at `+0x88`.

The key write is explicit in the instructions at `0x50972–0x5097e`:
`MVNS` complements the transformed Z bits, then the result is written to
`device + 0x98 + index * 4`. The node pointer is written at
`device + 0x88 + index * 4` (`0x5093c–0x5094e`).

For negative finite camera-space Z values, ascending unsigned order of
`~Float.floatToRawIntBits(z)` is far-to-near. This is why the raw unsigned
radix passes produce the same back-to-front ordering as the previous
numeric comparator, while also specifying exact IEEE-754 tie behavior.

## Android adapter integration

- `HtcM10NativeFloatRadixSort.cameraSpaceDepthKey(float)` now exposes the
  exact native key encoding.
- `HtcM10DepthSort.order()` now compares these complemented keys with
  unsigned integer comparison, retaining source order for equal keys.
- JVM coverage verifies that a farther negative camera-space Z produces a
  smaller unsigned native key and that the radix primitive preserves equal
  key order.

The key-generation path is now understood at the algorithmic level. The
adapter now applies the native negative-Z gate before adding DepthSort sprites
to the queue. `DepthTest` is no longer misinterpreted as a sorting request:
those Canvas-rendered subtrees retain painter order because Canvas has no Z
buffer. The remaining verification is that the Android `cameraSpaceZ` value
matches the native node-world and device-camera matrix product. The radix
algorithm itself is no longer a blocker.
