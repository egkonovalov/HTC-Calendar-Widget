# Native mode10 RadixSortF_8 — exact recovery

Source: `libmode10.so`, ARMv7 disassembly extracted by workflow run `52840647969` (commit `00f550c173ccf1bc16d9285de6b1e70e8d843fb4`).

Symbols:
- `fusion::mode10::RadixSortF_8(float*, float*, unsigned int*, unsigned int*, unsigned int)` at `0x50498`, 496 bytes.
- `fusion::mode10::GraphicsDevice::Render(Node*)` at `0x5073c`.

## Exact key-generation path

In `GraphicsDevice::Render(Node*)`:

1. The node's negative `PivotPosition` is transformed by its world matrix.
2. The resulting point is transformed by the active camera matrix.
3. Camera-space Z is checked at `0x50900..0x5091c`; non-negative Z branches out without entering the depth queue.
4. For accepted negative Z, the float bits are loaded at `0x50966`, bitwise complemented by `MVNS` at `0x50976`, and stored in the depth-key array at `0x5097c`.
5. The node pointer is stored in the parallel render-node array; the sorted index array later preserves this association.

Therefore the radix routine does **not** sort the raw camera-space float directly. Its key is:

`keyBits = ~Float.floatToRawIntBits(cameraSpaceZ)`

for camera-space Z values that passed the negative-Z test.

## Recovered radix algorithm

The function performs four stable counting-sort passes over the four bytes of the 32-bit key, in least-significant-byte order:

1. bits 0..7
2. bits 8..15
3. bits 16..23
4. bits 24..31

Each pass builds a 256-entry histogram, converts it to cumulative bucket **start offsets**, then scatters source entries in forward order while incrementing each bucket cursor. Thus each pass orders byte buckets from 0 to 255 and is stable. Four stable LSD passes produce stable **ascending unsigned 32-bit key-bit** order.

Because the key is the bitwise complement of a negative IEEE-754 camera-space Z value, this yields far-to-near ordering for the accepted negative-depth domain. This conclusion is specific to the native key-generation path; it is not a general float comparator.

## Evidence in disassembly

- `0x508c2..0x508e0`: negates PivotPosition components before the world transform.
- `0x508e8..0x508f8`: applies the camera matrix to the transformed point.
- `0x50900..0x5091c`: accepts only negative camera-space Z.
- `0x50966..0x5097c`: complements the Z float bits and stores the key.
- `0x504ca..0x50510`: counts all four bytes of each key.
- `0x5052a..0x5058a`: builds cumulative bucket start offsets.
- `0x50596..0x505c8`: stable scatter for byte 0.
- `0x505d0..0x50604`: stable scatter for byte 1.
- `0x5060c..0x50642`: stable scatter for byte 2.
- `0x5064a..0x5067c`: stable scatter for byte 3.

The parallel unsigned index array is carried through every pass, preserving the association between each key and its queued node.

## Renderer implications

- Native ordering is stable ascending unsigned order of the **complemented camera-Z bit pattern**.
- Do not use `Float.compare(cameraZ)`, descending raw camera-Z bits, or an untransformed `PivotPosition.z`.
- Preserve source order for identical keys; the radix passes are stable.
- The Android adapter must use the same camera-space transform and bitwise complement before ordering.
- The surrounding `GraphicsDevice::SortAndRender` loop consumes the sorted index array to render queue entries.

## Remaining verification

1. Compare the adapter's actual key construction and tie handling against this exact native path.
2. Add golden tests using negative camera-space Z values, duplicates, and raw bit patterns; verify stable ascending complemented-key order.
3. Check boundary behavior around Z=0 and confirm the adapter's rejection matches the native branch.
4. Only then mark the depth queue native-equivalent.

This document records static native-binary recovery, not device-level visual validation.
