# Original HTC M10 v14 forensic inventory

**Scope:** original assets from the `Widgets+HTC.zip` release archive. This is a byte-level inventory, not a scene decoder. The legacy v2 parser is intentionally unchanged.

## Confirmed header facts

All four source scenes use magic `!01m` and version `14`. The 32-bit word at offset 8 is `1` in all four files. The word at offset 12 varies by scene and is not the file size, payload length, CRC32, or Adler32 in the tested candidates.

| Scene | Bytes | Version | Header word @ 0x08 | Header word @ 0x0c |
|---|---:|---:|---:|---:|
| `clock_weather_half.m10` | 392,932 | 14 | `0x00000001` | `0x005fed01` |
| `clock_weather_small.m10` | 393,132 | 14 | `0x00000001` | `0x005ff981` |
| `weather_full.m10` | 22,344 | 14 | `0x00000001` | `0x00057341` |
| `weather_scene.m10` | 156,104 | 14 | `0x00000001` | `0x00261b41` |

## Byte-pattern inventory

The following are raw byte-pattern counts only. They are not proof of record boundaries or semantic meaning.

| Scene | `7c8bed89` | `72aa706b` | `150a8d11` | `7c8d30e7` | `7c8558dc` | `22c58b2a` |
|---|---:|---:|---:|---:|---:|---:|
| `clock_weather_half.m10` | 1 | 1 | 1 | 1,039 | 4 | 7,843 |
| `clock_weather_small.m10` | 1 | 1 | 1 | 1,039 | 6 | 7,860 |
| `weather_full.m10` | 1 | 1 | 1 | 52 | 0 | 388 |
| `weather_scene.m10` | 1 | 1 | 1 | 203 | 9 | 1,633 |

## What this changes

- The previous CI step failed immediately because it passed a v14 scene into a parser that explicitly accepts only v2.
- A separate `tools/m10_v14_forensics.py` now inventories v14 headers and candidate tag byte sequences without pretending to decode the hierarchy.
- Unit tests cover v14 classification, invalid magic, and report disclaimers.
- A dedicated GitHub Actions workflow extracts these four original assets, runs the tests, applies the forensic reader, and uploads JSON/Markdown results.
- No keyframe values, transforms, animation curves, scene hierarchy, or control coordinates have yet been decoded from v14. That remains the actual reverse-engineering task.

## Next reverse-engineering target

Determine the v14 record framing from the byte stream and compare the repeated structures across the two clock scenes and two weather scenes. Only after a framing grammar validates exact parent boundaries should property IDs and keyframe payloads be interpreted.
