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
