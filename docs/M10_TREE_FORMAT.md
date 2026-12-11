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

The decoder validates 438 property bags across the seven original scenes. It does not assign class names to unknown GUIDs. Some original payloads end with a one-byte-short final UTF-16 code unit; the extractor normalizes that final ASCII high byte only in its text output. The source scene bytes are never rewritten.

The 0x7c8d30e7 record family also contains a same-tag, four-byte child record in the inspected scenes. Its payload is preserved as a candidate class-factory type ID. The supplied scenes currently expose 0x7c8558dc and 0x3a31ad76; their semantic class names remain unresolved.


## Verified Fusion control GUID mapping

The property-bag GUIDs were matched against the GUIDs returned by the exported ARM32 native methods named GetTypeIdStatic in the reference libmode10fx.so. These are direct matches, not guesses from the visible control names.

| M10 ControlTypeId GUID | Native Fusion class |
|---|---|
| 04e4b2cc-3584-4a7a-8dca-e596542aec62 | FxHitbox |
| 1e7e16dc-e2f9-4187-a95c-cb51866c53d4 | FxButton |
| 8d3cc306-b12e-40eb-a3e7-5c9c72d37bbf | FxDynamicImage |
| 9bced7f9-c2a9-45ea-a279-26e419262303 | FxTextLabel |
| f96b71bb-c565-49e7-acad-ed32b6bad46c | FxSizeBasedListItem |
| d6efa15d-b529-4539-b8e9-a01b2e4ab6c2 | FxSizeBasedListView |
| 986ec30e-afba-4d18-9b62-5dea9aab18b9 | FxTimeBasedListView |
| e9a41938-aa62-46aa-ae31-8126c76d3279 | FxTimeBasedListItem |
| 2ea04a69-b2bf-4fe9-bf25-7c5244bcf664 | FxProgressBar |
| 8717b6db-0598-42e7-89c8-83eb97e3603d | FxTimelineControl |
| add8a1cd-7fc5-4e90-a40f-708e3dffdaa2 | ListItemAnimations |

The automated CI report now emits these native class names alongside each original control and its M10 ancestry. The original 4x4 month list-item scene contains 42 date-cell groups and their original text-label, image, button, hitbox, and timeline controls.


## Native scene-node property names

The native property-registration routines in libmode10.so expose these names:

- Node: Name, Enabled, InFrame, Duration, Layer, LayerParent.
- TransformNode: Position, Rotation, Scale, Opacity, Visible, Pivot, PivotPosition, PivotRotation, PivotScale, TwoDimension, Highlight.
- Camera: Ortho, HorizontalFOV, VerticalFOV, NearClip, FarClip, Viewport.
- Light: Ambient, Diffuse, Specular, SpotCutoff, SpotExponent, Direction, ConstantAttenuation, LinearAttenuation, QuadraticAttenuation.
- Mask: Opacity, Mode, Type, Keyframes, MaskVertices, MaskNormals, MaskPlanes.

These names were extracted from the original native RegisterProperties routines. The corresponding numeric property IDs and serialized value encodings still need to be mapped before scene transforms can be reconstructed.


## Numeric scene-property records and transforms

The native PropertyList loader reads each property ID and resolves it through PropertyList::GetProperty. In the supplied scenes, a property entry is represented by a 0x22c58b2a structural record containing:
- a 0x7c898026 flag-2 child with the 32-bit property ID;
- a 0x0e4a4722 flag-2 child with the serialized value bytes.

The property IDs match the HTC DJB2 string hash: initialize to 5381, then for each ASCII byte compute (hash * 33 + byte) modulo 2^32, and finally mask with 0x7fffffff. The mapping was checked against the native RegisterProperties names and the numeric IDs found in the original scenes.

| Property | ID |
|---|---|
| Name | 0x7c898026 |
| Enabled | 0x4adc5170 |
| InFrame | 0x7ce54727 |
| Duration | 0x7c9663eb |
| Layer | 0x0d958762 |
| LayerParent | 0x58e2438c |
| Position | 0x44b4de9a |
| Rotation | 0x1efcecf5 |
| Scale | 0x0e14e66d |
| Opacity | 0x514d83de |
| Visible | 0x5d19f533 |
| Pivot | 0x0de240f7 |
| PivotPosition | 0x1934dc8c |
| PivotRotation | 0x737ceae7 |
| PivotScale | 0x1b8a599f |
| TwoDimension | 0x39653585 |
| Highlight | 0x0f41447d |

The transform decoder now reads these values from all seven scenes. In the original 4x4 month list-item scene, it recovers all 42 date-cell controls, their local positions, scale, rotation, opacity, and visibility. Example local positions include Calendar_Item_01 at (36.5, 52, 0), Calendar_Item_02 at (109.5, 52, 0), and Calendar_Item_08 at (36.5, 156, 0). Child text, indicator, button, and hitbox controls also carry their own local transforms. The transform report additionally normalizes children of each Calendar_Item_XX against the first cell's template anchor. For example, the second cell's main day label resolves to (109.5, 58.5, 0), its hitbox to (73, 0, 0), and its event indicator to approximately (131.947, 13.056, 0). This repeated-template normalization matches the original seven-column cell layout in the extracted preview.

These are reconstructed cell-effective positions, not a complete world-transform calculation for every M10 node. Other ancestor transforms, rotations, and animation tracks still need to be composed and validated against the native runtime.


Additional property names were recovered from the native Text, Timeline, Model, Sound, DirectionalBlurEffect and GaussianBlurEffect registration routines. The decoder now recognizes text layout/style fields such as Size, HorzAlignment, VertAlignment, FontID, LineHeight, ShadowColor, ShadowDistance and MaxLineCount, plus timeline fields such as TimelineInFrame, TimelineDuration, PlaybackSpeed, PlaybackMode, FramesPerSecond, Markers and DepthSort. Values are decoded only when the serialized payload size matches the expected type; otherwise their raw bytes are retained.


The three additional property hashes present across the calendar and agenda scenes are also resolved:
- String: 0x51ee9bdc, UTF-16LE text payload (including empty strings);
- StringID: 0x08050c89, signed 32-bit identifier;
- Color: 0x0cfa2224, four-component float color.

Together with the native registration names, these cover the previously observed unknown property IDs in the original scene set. CI now checks the complete seven-scene decode and reports any remaining unmapped IDs.

## What the current decoder establishes

- All seven supplied original qHD scene files pass the root-boundary check.
- All seven root payloads parse as exactly seven top-level records.
- The decoder recursively recovers nested record boundaries where the sequence validates exactly.
- Raw tag IDs, flags, offsets, payload lengths, and payload bytes are preserved in the tree JSON.
- Property bags are decoded into GUIDs and key/value pairs; control names and property ancestry are emitted by the M10 control hierarchy extractor.
- The CI artifacts HTC-Calendar-decoded-M10-tree and HTC-Calendar-original-M10-control-hierarchy contain structural and control reports.

## Still unresolved

This is a partial semantic decoder, not yet an M10 editor or renderer. The main Fusion control GUIDs are mapped, but most numeric property tags, internal class-factory IDs, transforms, geometry, animation curves, and proprietary texture/image payloads remain unresolved. The reference-ROM native libraries are used only for static reverse engineering and are not bundled into the modern Android APK.

The next required steps are to map remaining property IDs and value encodings, compose the recovered local transforms, decode texture payloads and animation timelines, and connect the scene hierarchy to the Android widget rendering and interaction layer.

## Native texture and timeline loading path — additional verified evidence

A second static-analysis pass now targets the native Fusion loaders in the SHA-pinned Sense 3.x reference `libmode10.so`:

- `fusion::mode10::LoadTimeline(Deserializer&, bool)` constructs timeline objects through the native class factory after advancing the M10 deserializer through the timeline's record sequence.
- The asset-path overload of `LoadTimeline(..., AssetManager*, bool)` converts the supplied path, opens it through Android `AssetManager.open(...)`, loads it into a new M10 deserializer, and then invokes the timeline deserializer. This confirms that timeline loading can involve a separately named asset; the exact path-to-file mapping in the supplied calendar scenes is still being traced.
- `Timeline::RegisterProperties` registers `TimelineInFrame`, `TimelineDuration`, `PlaybackSpeed`, `PlaybackMode`, `FramesPerSecond`, `PlaybackState`, `Dimensions`, `Markers`, `DepthTest`, `DepthSort`, `DepthSortLevel`, and `Frozen`. These are now included in the native property-registration report.
- `Texture::Load` loads the texture property list and then reads its serialized texture payload. `Texture::CompressPixel` and `Texture::DecompressPixel` call the native `DataCompressor::Compress/Decompress` routines from `liblz.so`; the latter restores the compact pixel data before it is passed to the texture storage path.
- `Texture::Initialize` obtains bytes-per-pixel from a 23-entry native format lookup table and aligns row stride to four bytes before copying rows. The analysis script extracts the bits-per-pixel, bytes-per-pixel and compressed-format flags directly from the pinned library. Native `Texture::IsCompressed` reports compressed flags for enum indices 8, 9, 13, 14 and 17–21; indices 10–12 and 15–16 in that lookup range are not flagged as compressed. The enum names and format-specific block layouts remain unresolved.
- `DataCompressor::Decompress` in the paired native `liblz.so` calls `fastlz_decompress` directly. Thus the native compact-pixel texture path is confirmed to use FastLZ, rather than merely resembling the separately tested FastLZ code. The remaining unknown is how the original M10 texture/library records expose their compressed byte ranges and expected output sizes to the decoder.

This narrows the remaining binary work: correlate texture class records and their compact payload attributes in the original M10 tree, map the 23 texture-format enum indices and their GPU/device formats, identify the exact timeline asset names and record payloads, and validate the decompressed output against original HTC artwork.

The new disassembly is evidence about the reference Sense runtime, not a completed decoder for the supplied Calendar APK. No native HTC library has been bundled into the Android port, and no candidate framework artwork is silently substituted.
