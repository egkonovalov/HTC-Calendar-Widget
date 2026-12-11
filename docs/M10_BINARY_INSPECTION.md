# M10 binary inspection notes

Source: the original `htccalendarwidgets3d.apk`, scene files extracted byte-for-byte from `assets/scenes/qhd/` and `assets/scenes/qhd/port/`.

## Confirmed common header

All seven inspected M10 files begin with the four bytes `21 30 31 6d` (ASCII `!01m`) and a little-endian 32-bit version value of `2` at offset 0x04.

At offset 0x08, each file contains a 32-bit value equal to the total file length minus 16 bytes. Examples:

- `Calendar_4x4_ListItem.m10`: file length 853,920; header value 0x000D0790 (853,904).
- `Calendar_4x1.m10`: file length 113,760; header value 0x0001BC51 (113,744).
- `Agenda_ListItem.m10`: file length 31,400; header value 0x0007A981 (31,384).

This is a verified length relation, not a complete format specification.

## Repeated metadata words

The inspected scenes share recurring 32-bit values at offsets 0x0c–0x2c, including `0x7c8bed89`, `0x45821107`, `0x72aa706b`, `0x20fb52a9`, and `0x1d71483f`. Their meaning has not yet been established; they must not be treated as decoded fields.

## Payload status

The payloads are not plain XML and a scan did not find standard PNG, JPEG, DDS, or zlib streams at obvious boundaries. This does not establish that the scenes contain no images or that they use one particular compression method. The remaining payload is still opaque.

## Next reverse-engineering step

Use a known M10-capable Sense-era parser/editor in an isolated environment, or identify the container's record table and codecs from additional samples. Keep the original M10 files unchanged and compare any decoded/re-encoded output against byte-for-byte originals. Do not replace these scenes with approximated artwork.
