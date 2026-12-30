# Native mode10 RadixSortF_8 — exact recovery

Source: `libmode10.so`, ARMv7 disassembly extracted by workflow run `52840647969` (commit `00f550c173ccf1bc16d9285de6b1e70e8d843fb4`).

Symbol:
`fusion::mode10::RadixSortF_8(float*, float*, unsigned int*, unsigned int*, unsigned int)`
Address: `0x50498`, size: 496 bytes.

## Recovered algorithm

The function performs four stable counting-sort passes over the four bytes of each 32-bit float representation, in least-significant-byte order:

1. bits 0..7
2. bits 8..15
3. bits 16..23
4. bits 24..31

The histogram is 256 entries per pass. The prefix calculation stores descending bucket end offsets, then the forward scatter increments the bucket cursor. Consequently, each pass orders byte buckets from 255 down to 0 while preserving input order within a bucket. Four stable LSD passes therefore produce a stable **descending unsigned 32-bit raw-float-bit** ordering.

Important distinction: this is not a numeric `Float.compare` ordering and the native routine does not apply the common IEEE-754 sign-bit normalization. For the renderer's camera-space keys, verify the sign/domain assumptions at the key-generation call site before treating the raw-bit order as a general float comparator. NaN and positive-depth behavior must not be inferred from ordinary numeric ordering.

## Evidence in disassembly

- `0x504ca..0x50510`: counts all four bytes of each input float bit pattern.
- `0x5052a..0x5058a`: builds reverse bucket end offsets by subtracting one and accumulating counts.
- `0x50596..0x505c8`: stable scatter for byte 0.
- `0x505d0..0x50604`: stable scatter for byte 1.
- `0x5060c..0x50642`: stable scatter for byte 2.
- `0x5064a..0x5067c`: stable scatter for byte 3.

The routine carries the parallel unsigned index array through every scatter pass, preserving the correspondence between depth keys and render-queue entries.

## Renderer implications

- The native key order is stable and descending by raw IEEE-754 bits.
- Do not substitute `Float.compare` or a generic numeric comparator.
- Do not claim full equivalence for positive values, infinities, or NaNs without matching the exact native key domain and testing those cases.
- The Java adapter should mirror the byte-pass behavior directly (or use an equivalent comparator only after proving the key domain).
- The surrounding `GraphicsDevice::SortAndRender` loop consumes the sorted index array to render queue entries.

## Remaining investigation

1. Trace the exact float value written into the key array in `GraphicsDevice::Render(Node*)` and confirm its sign/domain.
2. Compare the Android adapter's key construction and tie handling against that call site.
3. Add golden tests using raw float bit patterns and duplicate keys, checking stable descending unsigned-bit order.
4. Only then treat the depth queue as native-equivalent.

This document records the native algorithm, not device-level visual validation.
