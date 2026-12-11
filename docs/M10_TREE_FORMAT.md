# M10 scene tree format: confirmed structural layer

Date: 2026-12-11

## Evidence

The supplied original HTC APK contains seven qHD .m10 scenes. Their common outer prefix is:

- bytes 0x00..0x03: ASCII !01m;
- bytes 0x04..0x07: little-endian version 2;
- bytes 0x08..0x0b: packed root-node size and flags;
- bytes 0x0c..0x0f: root tag identifier.

All seven scenes have the same root tag 0x7c8bed89, root flags 1, and a root payload size exactly equal to file_size - 16. The root payload starts at byte offset 0x10 and ends exactly at EOF.

The structural layout is independently supported by disassembly of the ARM32 HTC Sense libmode10.so from the public MiCode/patchrom_sensation reference ROM. The following exported routines were inspected:

- fusion::mode10::Deserializer::Load(unsigned char const*, unsigned int)
- fusion::mode10::Deserializer::PushNode(unsigned int)
- fusion::mode10::Deserializer::AdvanceNode(...)
- fusion::mode10::Node::Load(...)
- fusion::mode10::TransformNode::InternalLoad(...)
- fusion::mode10::PropertyList::Load(...)
- fusion::mode10::Serializer::PushTag(...)
- fusion::mode10::Serializer::WriteAttribute(...)

The disassembly shows the parser reading the 32-bit size/flags word, extracting the upper 28 bits as a length and the low 4 bits as flags, reading a 32-bit tag ID at +4, and advancing over an 8-byte record header plus a 4-byte-aligned payload.

## Confirmed record layout

For a record at offset p:

| Offset | Size | Meaning |
|---|---:|---|
| p + 0 | 4 | size_flags: payload length in bits 4–31; flags in bits 0–3 |
| p + 4 | 4 | tag identifier |
| p + 8 | size | payload bytes |
| after payload | 0–3 | alignment padding to a 4-byte boundary |

The next sibling begins at:

p + 8 + align4(size)

The scene-tree decoder only labels flag 1 records as structural candidates, and only accepts nested records when they consume the entire candidate payload without crossing its boundary. Other payload bytes are retained verbatim unless they match the property-bag layout below.

## Confirmed control property bags

The tag 0x7d51be77 with flag 2 identifies a property bag in the supplied scenes. Its payload layout was validated across all seven originals:

| Payload offset | Size | Meaning |
|---|---:|---|
| 0 | 16 | Type GUID bytes; reverse byte order to display the standard GUID string |
| 16 | 4 | Big-endian count of key/value pairs |
| 20 | 1 | Reserved/alignment byte observed as zero |
| 21 | variable | Repeated UTF-16LE key/value strings; each string has a little-endian 16-bit character count |

The decoder successfully reads 438 property bags? No: it validates the exact per-scene counts listed by the CI report and does not assign class names to unknown GUIDs. Some original payloads end with a one-byte-short final UTF-16 code unit; the extractor normalizes that final ASCII high byte only in its text output. The source scene bytes are never rewritten.

The 0x7c8d30e7 record family also contains a same-tag, four-byte child record in the inspected scenes. Its payload is preserved as a candidate class-factory type ID. The supplied scenes currently expose 0x7c8558dc and 0x3a31ad76; their semantic class names remain unresolved.

## What the current decoder establishes

- All seven supplied original qHD scene files pass the root-boundary check.
- All seven root payloads parse as exactly seven top-level records.
- The decoder recursively recovers nested record boundaries where the sequence validates exactly.
- Raw tag IDs, flags, offsets, payload lengths, and payload bytes are preserved in the tree JSON.
- Property bags are decoded into GUIDs and key/value pairs; control names and property ancestry are emitted by the M10 control hierarchy extractor.
- The CI artifacts HTC-Calendar-decoded-M10-tree and HTC-Calendar-original-M10-control-hierarchy contain structural and control reports.

## Still unresolved

This is a partial semantic decoder, not yet an M10 editor or renderer. Most numeric property tags, class-factory IDs, transforms, geometry, animation curves, and proprietary texture/image payloads remain unresolved. The reference-ROM native libraries are used only for static reverse engineering and are not bundled into the modern Android APK.

The next required steps are to map the remaining class/property IDs, decode scene transforms and texture payloads, and connect the recovered hierarchy to the Android widget rendering and interaction layer.
