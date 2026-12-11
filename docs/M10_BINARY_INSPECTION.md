# M10 binary inspection notes

Source: the original `htccalendarwidgets3d.apk`, scene files extracted byte-for-byte from `assets/scenes/qhd/` and `assets/scenes/qhd/port/`.

## Confirmed common header

All seven inspected M10 files begin with the four bytes `21 30 31 6d` (ASCII `!01m`) and a little-endian 32-bit version value of `2` at offset 0x04.

At offset 0x08, each file contains a 32-bit encoded length word. Its low nibble is `1`, and the upper 28 bits equal the file length minus the 16-byte header:

`(word_at_0x08 >> 4) == (file_length - 16)`

Equivalently, `word_at_0x08 == ((file_length - 16) << 4) | 1`.

Verified examples:

- `Calendar_4x4_ListItem.m10`: file length 853,920; word 0x00D07901; upper bits 853,904.
- `Calendar_4x1.m10`: file length 113,760; word 0x001BC501; upper bits 113,744.
- `Agenda_ListItem.m10`: file length 31,400; word 0x0007A981; upper bits 31,384.

The formula holds for all seven M10 scenes extracted from the supplied APK. This decodes the length field only; it is not a complete format specification.

## Repeated metadata words

The inspected scenes share recurring 32-bit values at offsets 0x0c–0x2c, including `0x7c8bed89`, `0x45821107`, `0x72aa706b`, `0x20fb52a9`, and `0x1d71483f`. Their meaning has not yet been established; they must not be treated as decoded fields.

## Payload status

The payloads are not plain XML and a scan did not find standard PNG, JPEG, DDS, or zlib streams at obvious boundaries. This does not establish that the scenes contain no images or that they use one particular compression method. The remaining payload is still opaque.

## Next reverse-engineering step

Use a known M10-capable Sense-era parser/editor in an isolated environment, or identify the container's record table and codecs from additional samples. Keep the original M10 files unchanged and compare any decoded/re-encoded output against byte-for-byte originals. Do not replace these scenes with approximated artwork.


## Decoded R10 sidecar strings

The tracked R10 sidecars for the qHD calendar scenes expose sample resource strings. They are useful for identifying labels, but they are not the M10 scene graph:

- `Calendar_4x4_ListView.r10`: sample month `JAN`, date `24`, title `Jan 2011`, and weekday labels `SAT, FRI, THU, WED, TUE, MON, SUN`.
- `Calendar_4x1.r10`: sample date `24` and month `JAN`.
- `Agenda_ListView.r10`: sample date `24`, month `JAN`, title `Agenda`, and empty-state text `empty page`.

The sample order in the sidecar is Saturday-to-Sunday, so the Android replacement must not assume Monday-first or Sunday-first ordering without confirming the actual scene binding and locale behavior. The sidecar strings alone do not establish visual positions, font metrics, colors, object hierarchy, or animation states.
