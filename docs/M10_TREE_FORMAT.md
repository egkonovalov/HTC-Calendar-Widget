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

The scene-tree decoder only labels flag 1 records as structural candidates, and only accepts nested records when they consume the entire candidate payload without crossing its boundary. Other payload bytes are retained verbatim; they are not guessed to be strings, floats, or textures.

## What the current decoder establishes

- All seven supplied original qHD scene files pass the root-boundary check.
- All seven root payloads parse as exactly seven top-level records.
- The decoder recursively recovers nested record boundaries where the sequence validates exactly.
- Raw tag IDs, flags, offsets, payload lengths, and payload bytes are preserved in JSON output.
- The CI artifact HTC-Calendar-decoded-M10-tree contains a concise structural report.

## Still unresolved

This is a structural parser, not yet a semantic M10 editor or renderer. Tag IDs have not yet been mapped to HTC class/property names, flag-2 attribute payloads have not yet been typed, and proprietary texture/image payloads have not been decoded. The reference-ROM native libraries are used only for static reverse engineering and are not bundled into the modern Android APK.

The next required steps are to map class-factory IDs and property tags, decode the relevant texture formats, and connect the recovered scene hierarchy to the Android widget rendering and interaction layer.
