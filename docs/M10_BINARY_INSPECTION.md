# M10 binary inspection notes

Source: the original `htccalendarwidgets3d.apk`, scene files extracted byte-for-byte from `assets/scenes/qhd/` and `assets/scenes/qhd/port/`.

## Confirmed common header

All seven inspected M10 files begin with the four bytes `21 30 31 6d` (ASCII `!01m`) and a little-endian 32-bit version value of `2` at offset 0x04.

At offset 0x08, the 32-bit word is **not** a plain payload length. Its low nibble is `1`; the upper 28 bits encode the payload byte count:

`payload_length = word_at_0x08 >> 4`

`length_flags = word_at_0x08 & 0x0f`

For the seven original scenes, `payload_length == file_length - 16`. Verified examples:

- `Calendar_4x4_ListItem.m10`: file length 853,920; word 0x00D07901; payload 853,904; flags 1.
- `Calendar_4x1.m10`: file length 113,760; word 0x001BC501; payload 113,744; flags 1.
- `Agenda_ListItem.m10`: file length 31,400; word 0x0007A981; payload 31,384; flags 1.

The new `tools/analyze_m10_payload.py` parses and validates this encoded field and rejects truncated files, unsupported versions and length mismatches. Regression tests cover the actual bit encoding. This corrects the earlier analyzer, which incorrectly treated the encoded word as an unshifted byte count.

## Repeated metadata word

At offset 0x0c, all seven inspected scenes contain `0x7c8bed89`. Other recurring words were observed at later offsets, but their meanings have not been established. They must not be treated as decoded fields or pointers.

## Payload status

The outer header is now parsed correctly, but the payload remains opaque. The inspection script reports byte entropy, zero-byte fraction and obvious standard image/archive signatures as reproducible clues only. A lack of PNG/JPEG/DDS/GZIP signatures does not prove the absence of embedded images or identify a codec. No scene hierarchy, transforms, materials, textures, or timeline records have yet been decoded.

## Next reverse-engineering step

Continue with record-boundary discovery and comparison across related scenes, then validate every proposed record against all seven files. Keep the original M10 files byte-for-byte unchanged. Do not replace unknown scene data with guessed offsets or approximate artwork.
