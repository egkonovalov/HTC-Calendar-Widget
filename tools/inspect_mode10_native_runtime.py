#!/usr/bin/env python3
"""Static inventory and selected disassembly of HTC Sense mode10 native libraries."""
from __future__ import annotations
import hashlib
import re
import subprocess
import struct
import tempfile
import urllib.request
from pathlib import Path

LIBRARIES = [
    {
        "name": "libmode10.so",
        "url": "https://raw.githubusercontent.com/MiCode/patchrom_sensation/9ab16c8fad4a599ca4cd158b41cf1689762117a3/stockrom/system/lib/libmode10.so",
        "git_blob": "a882d86d7b7d8369720b44632921965c785c0ff4",
    },
    {
        "name": "libmode10fx.so",
        "url": "https://raw.githubusercontent.com/MiCode/patchrom_sensation/9ab16c8fad4a599ca4cd158b41cf1689762117a3/stockrom/system/lib/libmode10fx.so",
        "git_blob": "563a44628c34106f09cbc96f0716204ec2db46c3",
    },
    {
        "name": "liblz.so",
        "url": "https://raw.githubusercontent.com/MiCode/patchrom_sensation/9ab16c8fad4a599ca4cd158b41cf1689762117a3/stockrom/system/lib/liblz.so",
        "git_blob": "a055064bfba080df85ce8e5f9c08363de9ee0957",
    },
    {
        "name": "libutils.so",
        "url": "https://raw.githubusercontent.com/MiCode/patchrom_sensation/9ab16c8fad4a599ca4cd158b41cf1689762117a3/stockrom/system/lib/libutils.so",
        "git_blob": "fd86ff413a7779d3b903e331ea13aaac76b87015",
    },
    {
        "name": "libcutils.so",
        "url": "https://raw.githubusercontent.com/MiCode/patchrom_sensation/9ab16c8fad4a599ca4cd158b41cf1689762117a3/stockrom/system/lib/libcutils.so",
        "git_blob": "d4274074fc0e7f3baf8655a3b70bc57d1a6e2b50",
    },
]
KEYWORDS = re.compile(r"m10|mode10|scene|node|tag|texture|control|resource|bitmap|image|load|save|decode|encode|serializer|deserializer|font|inflate|deflate|zlib|compress|compressor|lzo|lz4|snappy|fxscene|fxobject", re.I)
TARGETS = [
    "_ZN6fusion12ClassFactory6CreateEj",
    "_ZN6fusion12ClassFactory7AddTypeEPNS_14ClassContainerE",
    "_ZN6fusion6mode1010InitializeEPKNS0_14IHostInterfaceE",
    "_ZN6fusion6mode1016GetHostInterfaceEv",
    "_ZN6fusion6mode1014GraphicsDevice6RenderEPNS0_4NodeE",
    "_ZN6fusion6mode1014GraphicsDevice13SortAndRenderEj",
    "_ZN6fusion6mode1012RadixSortF_8EPfS1_PjS2_j",
    "_ZN6fusion6mode1014GraphicsDevice17FlushDepthSortingEj",
    "_ZN6fusion6mode1014GraphicsDevice15GetActiveCameraEv",
    "_ZN6fusion6mode104Node18RegisterPropertiesEv",
    "_ZN6fusion6mode1013TransformNode18RegisterPropertiesEv",
    "_ZN6fusion6mode106Camera18RegisterPropertiesEv",
    "_ZN6fusion6mode105Light18RegisterPropertiesEv",
    "_ZN6fusion6mode104Mask18RegisterPropertiesEv",
    "_ZN6fusion6mode104Mask14InternalUpdateERNS0_14GraphicsDeviceERKNS_9RealFloatES6_b",
    "_ZNK6fusion6mode104Mask15GetMaskVerticesEv",
    "_ZNK6fusion6mode104Mask11PointInMaskERKNS_8Vector3TINS_9RealFloatEEE",
    "_ZN6fusion6mode104Mask15GenerateNormalsEv",
    "_ZN6fusion6mode104Mask6UpdateERNS0_14GraphicsDeviceERKNS_9RealFloatES6_b",
    "_ZN6fusion6mode1013TransformNode7AddMaskEPNS0_4MaskE",
    "_ZN6fusion6mode1013TransformNode10RemoveMaskEPNS0_4MaskE",
    "_ZN6fusion6mode1013TransformNode14RemoveAllMasksEv",
    "_ZN6fusion6mode1013TransformNode16MaskSelectDetectERKNS_8Vector3TINS_9RealFloatEEE",
    "_ZNK6fusion6mode1013TransformNode7HasMaskEv",
    "_ZN6fusion6mode1014GraphicsDevice11SetUseMasksEb",
    "_ZN6fusion6mode1014GraphicsDevice10GetUseMasksEv",
    "_ZN6fusion6mode1014GraphicsDevice8PushMasksERNS_4ListIPNS0_4MaskEEE",
    "_ZN6fusion6mode1014GraphicsDevice7PopMasksERNS_4ListIPNS0_4MaskEEE",
    "_ZN6fusion6mode106Effect4InitERNS0_14GraphicsDeviceE",
    "_ZN6fusion6mode106Effect6UpdateERNS0_14GraphicsDeviceERKNS_9RealFloatES6_b",
    "_ZN6fusion6mode106Effect9PreRenderERNS0_14GraphicsDeviceE",
    "_ZN6fusion6mode106Effect10PostRenderERNS0_14GraphicsDeviceE",
    "_ZN6fusion6mode106Effect16OverrideDrawTextERNS0_14GraphicsDeviceERNS0_4TextE",
    "_ZN6fusion6mode106Effect17OverrideDrawSpriteERNS0_14GraphicsDeviceERNS0_6SpriteENS_9RealFloatE",
    "_ZN6fusion6mode1015BlendModeEffect18RegisterPropertiesEv",
    "_ZN6fusion6mode1021DirectionalBlurEffect18RegisterPropertiesEv",
    "_ZN6fusion6mode1018GaussianBlurEffect18RegisterPropertiesEv",
    "_ZN6fusion6mode108MaterialC1Ev",
    "_ZN6fusion6mode107Texture10InitializeEiiNS0_13TextureFormat4EnumEPKvibb",
    "_ZN6fusion6mode107Texture13CreateTextureEiiiPKvibb",
    "_ZN6fusion6mode106Sprite12InternalLoadERNS0_12DeserializerE",
    "_ZN6fusion6mode106Sprite24RegisterSpritePropertiesEv",
    "_ZN6fusion6mode106Sprite10ClipToMaskEPKNS0_4MaskE",
    "_ZN6fusion6mode106Sprite11ClipToMasksEv",
    "_ZN6fusion6mode104Text18RegisterPropertiesEv",
    "_ZN6fusion6mode104Text12InternalLoadERNS0_12DeserializerE",
    "_ZN6fusion6mode104Text10SetTextERKNS_6StringINS_12UTF16EncodingEEE",
    "_ZN6fusion6mode104Text11GetTextSizeEv",
    "_ZN6fusion6mode104Text13GetTextBoundsEv",
    "_ZNK6fusion6mode104Text15GetBaseFontSizeEv",
    "_ZNK6fusion6mode104Text13GetLayoutSizeEv",
    "_ZNK6fusion6mode104Text13GetRenderRectEv",
    "_ZNK6fusion6mode104Text9GetBoundsEv",
    "_ZN6fusion6mode104Text18CalcTextRenderRectEv",
    "_ZN6fusion6mode104Text13OnSizeChangedERKNS_5SizeTINS_9RealFloatEEE",
    "_ZN6fusion6mode104Text14OnColorChangedERKNS_6ColorTINS_9RealFloatEEE",
    "_ZN6fusion6mode104Text14InternalRenderERNS0_14GraphicsDeviceE",
    "_ZN6fusion6mode104Text6RenderERNS0_14GraphicsDeviceE",
    "_ZN6fusion6mode104Font18RegisterPropertiesEv",
    "_ZN6fusion6mode1011FontLibrary8FindFontERKNS0_16FontIdAttributesE",
    "_ZNK6fusion6mode1024FontFallbackBuildInRules8GetChainERKNS0_16FontIdAttributesE",
    "_ZNK6fusion6mode1017FontFallbackRules8GetChainERKNS0_16FontIdAttributesE",
    "_ZNK6fusion6mode1017FontsFamilyRecord14GetFitesetFontERKNS0_16FontIdAttributesE",
    "_ZNK6fusion6mode1017FontsFamilyRecord18GetFitesetFontListERKNS0_16FontIdAttributesE",
    "_ZN6fusion6mode1011Interpolate11GetFunctionENS1_8FunctionE",
    "_ZN6fusion6mode1011Interpolate5TweenENS_9RealFloatES2_S2_S2_NS1_8FunctionE",
    "_ZN6fusion6mode1012PropertyList4LoadERNS0_12DeserializerE",
    "_ZN6fusion6mode1012PropertyList8RegisterEjPNS0_8PropertyE",
    "_ZN6fusion6mode1012PropertyList11GetPropertyEj",
    "_ZN6fusion6mode107Texture4LoadERNS0_12DeserializerE",
    "_ZN6fusion6mode1013LoadLibrariesERNS0_12DeserializerEb",
    "_ZN6fusion6mode1012LoadTimelineERNS0_12DeserializerEb",
    "_ZN6fusion6mode1012LoadTimelineERKNS_13StringEncodedINS_13UTF16EncodingEEEPN7android12AssetManagerEb",
    "_ZN6fusion6mode1013SaveLibrariesERKNS_13StringEncodedINS_13UTF16EncodingEEE",
    "_ZN6fusion6mode1012SaveTimelineERKNS_13StringEncodedINS_13UTF16EncodingEEEPNS0_8TimelineE",
    "_ZN6fusion6mode108Timeline18RegisterPropertiesEv",
    "_ZN6fusion6mode108Timeline4PlayEv",
    "_ZN6fusion6mode108Timeline8SetFrameERKNS_9RealFloatE",
    "_ZN6fusion6mode108Timeline19ProcessPlaybackModeERKNS_9RealFloatES4_S4_",
    "_ZN6fusion2fx17FxTimelineControl4StopEv",
    "_ZN6fusion2fx17FxTimelineControl20PlayWithNameInternalERKNS_13StringEncodedINS_13UTF16EncodingEEERKNS_9RealFloatES9_NS_6mode1012PlaybackMode4EnumES9_bS9_NSA_11Interpolate8FunctionE",
    "_ZN6fusion2fx17FxTimelineControl12PlayWithNameERKNS_13StringEncodedINS_13UTF16EncodingEEERKNS_9RealFloatES9_NS_6mode1012PlaybackMode4EnumES9_bS9_NSA_11Interpolate8FunctionE",
    "_ZN6fusion2fx17FxTimelineControl10PlayFramesERKNS_9RealFloatES4_NS_6mode1012PlaybackMode4EnumES4_bS4_NS5_11Interpolate8FunctionE",
    "_ZN6fusion2fx17FxTimelineControl10PlayMarkerERKNS_6mode106MarkerENS2_12PlaybackMode4EnumERKNS_9RealFloatEbSA_NS2_11Interpolate8FunctionE",
    "_ZN6fusion2fx17FxTimelineControl9GetMarkerERKNS_13StringEncodedINS_13UTF16EncodingEEE",
    "_ZN6fusion2fx17FxTimelineControl10PlayMarkerERKNS_13StringEncodedINS_13UTF16EncodingEEENS_6mode1012PlaybackMode4EnumERKNS_9RealFloatEbSC_NS7_11Interpolate8FunctionE",
    "_ZN6fusion2fx18TimelineController12PlayWithNameERKNS_13StringEncodedINS_13UTF16EncodingEEERKNS_9RealFloatES9_NS0_12PlaybackMode4EnumES9_b",
    "_ZN6fusion6mode107Texture4SaveERNS0_10SerializerE",
    "_ZN6fusion6mode107Texture13CompressPixelEv",
    "_ZNK6fusion6mode107Texture12IsCompressedEv",
    "_ZN6fusion6mode107Texture9GetStrideEv",
    "_ZN6fusion6mode107Texture27TextureFormatToBitmapConfigENS0_13TextureFormat4EnumE",
    "_ZN6fusion6mode107Texture15GetBitsPerPixelENS0_13TextureFormat4EnumE",
    "_ZN6fusion6mode107Texture16GetBytesPerPixelENS0_13TextureFormat4EnumE",
    "_ZN6fusion6mode107Texture13CopyOutBufferEPvib",
    "_ZN6fusion6mode107Texture13CreateTextureEiiiPKvibb",
    "_ZN6fusion6mode107Texture10InitializeEiiNS0_13TextureFormat4EnumEPKvibb",
    "_ZN6fusion6mode107Texture8CompressEv",
    "_ZN6fusion6mode107Texture15DecompressPixelEv",
    "_ZN6fusion6mode107Texture14SetCompactDataEv",
    "_ZN6fusion6mode106IImage15DitherToTextureEPhjjj",
    "_ZN6fusion6mode1014GraphicsDevice27TextureFormatToDeviceFormatENS0_13TextureFormat4EnumE",
    "_ZN6fusion6mode1012Deserializer12GetNodeCountEj",
    "_ZN6fusion6mode1012Deserializer13AdvanceToNodeEjRPNS0_10mode10NodeE",
    "_ZN6fusion6mode1012Deserializer4LoadEPKhj",
    "_ZN6fusion6mode1012Deserializer8PushNodeEj",
    "_ZN6fusion6mode1012Deserializer11AdvanceNodeERPNS0_10mode10NodeE",
    "_ZN6fusion6mode104Node4LoadERNS0_12DeserializerE",
    "_ZN6fusion6mode104Node12InternalLoadERNS0_12DeserializerE",
    "_ZN6fusion6mode1013TransformNode12InternalLoadERNS0_12DeserializerE",
    "_ZN6fusion6mode1012PropertyList4LoadERNS0_12DeserializerE",
    "_ZN6fusion6mode1010Serializer7PushTagEjj",
    "_ZN6fusion6mode1010Serializer14WriteAttributeEjPKhm",
    "_ZN6fusion6mode107Texture4LoadERNS0_12DeserializerE",
    "_ZN6fusion6mode107Texture13CreateTextureEiiiPKvibb",
    "_ZN6fusion6mode107Texture15DecompressPixelEv",
    "_ZN6fusion6mode107Texture16GetBitsPerPixelENS0_13TextureFormat4EnumE",
    "_ZN6fusion6mode107Texture16GetBytesPerPixelENS0_13TextureFormat4EnumE",
    "_ZN6fusion6mode107Texture10InitializeEiiNS0_13TextureFormat4EnumEPKvibb",
    "_ZN6fusion6mode107Texture8CompressEv",
    "_ZN6fusion6mode106Sprite12InternalLoadERNS0_12DeserializerE",
    "_ZN6fusion6mode1015NinePatchSprite12InternalLoadERNS0_12DeserializerE",
    "_ZN6fusion6mode1010BitmapFont4LoadERNS0_12DeserializerE",
    "_ZN6fusion6mode1011FontTTFDataC1Ev",
]

def run(args: list[str], path: str) -> str:
    try:
        p = subprocess.run(args + [path], text=True, stdout=subprocess.PIPE,
                           stderr=subprocess.STDOUT, check=False)
        return p.stdout
    except FileNotFoundError:
        return "[tool unavailable: " + args[0] + "]"

def disassemble_auto(lib: Path, address: int, size: int) -> str:
    command = ["arm-linux-gnueabi-objdump", "-d", "-C",
               f"--start-address=0x{address:x}", f"--stop-address=0x{address + size:x}", str(lib)]
    result = subprocess.run(command, text=True, stdout=subprocess.PIPE,
                            stderr=subprocess.STDOUT, check=False)
    return result.stdout

def disassemble(lib: Path, address: int, size: int) -> str:
    command = ["arm-linux-gnueabi-objdump", "-d", "-C", "-M", "force-thumb",
               f"--start-address=0x{address:x}", f"--stop-address=0x{address + size:x}", str(lib)]
    result = subprocess.run(command, text=True, stdout=subprocess.PIPE,
                            stderr=subprocess.STDOUT, check=False)
    return result.stdout

def read_vaddr(data: bytes, sections, address: int, count: int) -> bytes:
    for name, base, offset, size in sections:
        if base <= address and address + count <= base + size:
            file_offset = offset + address - base
            return data[file_offset:file_offset + count]
    raise RuntimeError(f"virtual address 0x{address:x} is outside ELF sections")

def elf_sections(data: bytes):
    if data[:4] != b"\x7fELF" or data[4] != 1 or data[5] != 1:
        raise RuntimeError("expected ELF32 little-endian library")
    shoff = struct.unpack_from("<I", data, 32)[0]
    shentsize, shnum, shstrndx = struct.unpack_from("<HHH", data, 46)
    headers = [struct.unpack_from("<IIIIIIIIII", data, shoff + i * shentsize)
               for i in range(shnum)]
    names_header = headers[shstrndx]
    names = data[names_header[4]:names_header[4] + names_header[5]]
    result = []
    for header in headers:
        name_offset, _, _, address, offset, size = header[:6]
        end = names.find(b"\0", name_offset)
        result.append((names[name_offset:end].decode("ascii", "replace"),
                       address, offset, size))
    return result

def extract_texture_format_tables(data: bytes, sections):
    """Read the two 23-entry lookup tables referenced by the pinned libmode10.so."""
    # The verified Thumb instructions at 0x70aba and 0x70ad2 use PC-relative
    # table bases. These addresses are valid only for the SHA-pinned library.
    bits_literal = struct.unpack("<I", read_vaddr(data, sections, 0x70ac0, 4))[0]
    bytes_literal = struct.unpack("<I", read_vaddr(data, sections, 0x70ad8, 4))[0]
    bits_base = (bits_literal + ((0x70aba + 4) & ~3)) & 0xffffffff
    bytes_base = (bytes_literal + ((0x70ad2 + 4) & ~3)) & 0xffffffff
    bits = struct.unpack("<23I", read_vaddr(data, sections, bits_base, 23 * 4))
    byte_counts = struct.unpack("<23I", read_vaddr(data, sections, bytes_base, 23 * 4))
    compressed_literal = struct.unpack("<I", read_vaddr(data, sections, 0x70c5c, 4))[0]
    compressed_base = (compressed_literal + ((0x70c50 + 4) & ~3)) & 0xffffffff
    compressed_flags = read_vaddr(data, sections, compressed_base, 14)
    return [
        f"| {index} | {bits[index]} | {byte_counts[index]} | "
        f"{('yes' if compressed_flags[index - 8] else 'no') if 8 <= index <= 21 else 'n/a'} |"
        for index in range(23)
    ]


def extract_registered_names(disassembly: str, data: bytes, sections):
    names = []
    lines = disassembly.splitlines()
    ldr_pattern = re.compile(r"^\s*([0-9a-f]+):.*ldr\s+r0,\s*\[pc,\s*#\d+\]\s*@\s*\(([0-9a-f]+)", re.I)
    length_pattern = re.compile(r"^\s*[0-9a-f]+:.*movs\s+r1,\s*#(\d+)", re.I)
    add_pattern = re.compile(r"^\s*([0-9a-f]+):.*add\s+r0,\s*pc", re.I)
    for index, line in enumerate(lines):
        match = ldr_pattern.match(line)
        if not match:
            continue
        # Property registration often loads the literal before setting r1;
        # mode10::Initialize sets r1 first. Search a small instruction window
        # on both sides instead of assuming one instruction ordering.
        window_start = max(0, index - 4)
        window_end = min(len(lines), index + 6)
        length_candidates = []
        add_candidates = []
        for candidate_index in range(window_start, window_end):
            length_match = length_pattern.match(lines[candidate_index])
            if length_match:
                length_candidates.append((abs(candidate_index - index), length_match))
            add_match = add_pattern.match(lines[candidate_index])
            if add_match and candidate_index > index:
                add_candidates.append((candidate_index, add_match))
        if not length_candidates or not add_candidates:
            continue
        length = int(min(length_candidates, key=lambda item: item[0])[1].group(1))
        literal_address = int(match.group(2), 16)
        literal = struct.unpack("<I", read_vaddr(data, sections, literal_address, 4))[0]
        add_address = int(add_candidates[0][1].group(1), 16)
        string_address = (literal + add_address + 4) & 0xffffffff
        raw = read_vaddr(data, sections, string_address, length)
        value = raw.decode("ascii", "replace").rstrip("\0")
        if value and all(32 <= ord(ch) <= 126 for ch in value):
            names.append(value)
    return names

def inspect(item: dict) -> list[str]:
    with urllib.request.urlopen(item["url"], timeout=90) as response:
        data = response.read()
    git_blob = hashlib.sha1(b"blob " + str(len(data)).encode() + b"\0" + data).hexdigest()
    if git_blob != item["git_blob"]:
        raise RuntimeError(f'{item["name"]}: Git blob SHA mismatch: {git_blob}')
    sha256 = hashlib.sha256(data).hexdigest()
    with tempfile.TemporaryDirectory(prefix="htc-mode10-") as td:
        lib = Path(td) / item["name"]
        lib.write_bytes(data)
        header = run(["readelf", "-h"], str(lib))
        symbols = run(["readelf", "-Ws"], str(lib))
        dynamic = run(["readelf", "-d"], str(lib))
        relocation_dump = run(["readelf", "-rW"], str(lib))
        strings = subprocess.run(["strings", "-a", "-n", "4", str(lib)],
                                 text=True, stdout=subprocess.PIPE, check=False).stdout
        disassembly = []
        registered_names = []
        class_registration_names = []
        helper = ""
        timeline_camera_lookup_helper = ""
        timeline_camera_lookup_table = ""
        timeline_parent_lookup = ""
        camera_factory_callers = []
        camera_factory_pointer_refs = []
        camera_factory_struct_trace = []
        texture_format_table = []
        native_trace_disassembly = []
        render_node_disassembly = ""
        sprite_property_disassembly = ""
        font_library_disassembly = ""
        local_text_method_disassembly = []
        text_symbol_inventory = []
        text_field_accesses = []
        local_symbols = ""
        camera_callsite_disassembly = []
        timeline_camera_callsite_disassembly = []
        timeline_camera_symbols = []
        camera_slot_accesses = []
        if item["name"] == "libmode10.so":
            sections = elf_sections(data)
            texture_format_table = extract_texture_format_tables(data, sections)
            # Discover camera/depth/render entry points from the verified ELF symbol
            # table instead of guessing mangled names or fixed addresses.
            candidates = []
            for line in symbols.splitlines():
                entry = line.split()
                if len(entry) < 8 or entry[-1] == "UND":
                    continue
                mangled = entry[-1]
                if not mangled.startswith("_ZN6fusion6mode10"):
                    continue
                demangled = subprocess.run(
                    ["c++filt", mangled], text=True, stdout=subprocess.PIPE,
                    stderr=subprocess.DEVNULL, check=False
                ).stdout.strip()
                if any(token in demangled for token in (
                        "Text::", "TextLayoutWorker::", "RichTextSpan::",
                        "LayoutICU::", "ParagraphLayout", "FontLibrary::",
                        "FontIdAttributes", "FontFallback",
                        "FontsFamilyRecord")):
                    try:
                        text_address = int(entry[1], 16) & ~1
                        text_size = int(entry[2], 10)
                    except (ValueError, IndexError):
                        text_address, text_size = 0, 0
                    if text_size:
                        text_symbol_inventory.append(
                            f"{demangled} (0x{text_address:x}, {text_size} bytes)"
                        )
                relevant_class = any(token in demangled for token in (
                    "GraphicsDevice::", "Camera::", "Timeline::", "Node::",
                    "TransformNode::", "Mask::", "Effect::", "Material::",
                    "Texture::", "Sprite::", "Text::", "TextLayoutWorker::",
                    "RichTextSpan::", "LayoutICU::", "ParagraphLayout",
                    "FontLibrary::", "FontIdAttributes",
                    "BlendModeEffect::", "DirectionalBlurEffect::",
                    "GaussianBlurEffect::"
                ))
                relevant_method = any(token in demangled for token in (
                    "PushCamera", "PopCamera", "CameraDepth", "SetCamera",
                    "DepthTest", "DepthSort", "SortAndRender", "FlushDepth", "GetRenderCamera",
                    "PolicyRender", "InternalRender", "UpdateTree", "BuildUpdateTree", "GetParent", "RegisterProperties", "CreateInstance",
                    "SetupDistance", "SetupMillimeter", "Camera::Camera",
                    "AddMask", "RemoveMask", "MaskSelectDetect", "HasMask",
                    "GetMaskVertices", "GetMaskNormals", "GetMaskPlanes", "PointInMask",
                    "PushMasks", "PopMasks", "SetUseMasks", "PreRender",
                    "PostRender", "OverrideDraw", "InternalUpdate",
                    "BlendMode", "Material", "Texture::Initialize",
                    "Texture::CreateTexture", "GenerateNormals", "Text::", "Font::",
                    "FontLibrary::", "FontFallback", "FontsFamilyRecord",
                    "TextLayoutWorker::", "RichTextSpan::", "LayoutICU::",
                    "ParagraphLayout", "FontIdAttributes",
                    "GetFirstLineVerticalAdjustment", "GetPositionAdjustment",
                    "SetLayout", "LayoutString", "CalcTextRenderRect", "GetBounds",
                    "OnStringChanged", "OnSizeChanged", "OnColorChanged",
                    "ResumeStringUpdate", "FxTimelineControl::", "TimelineController::",
                    "RegisterSpriteProperties", "ClipToMask", "ClipToMasks"
                ))
                if relevant_class and relevant_method:
                    try:
                        address = int(entry[1], 16) & ~1
                        size = int(entry[2], 10)
                    except (ValueError, IndexError):
                        continue
                    if size and size <= 0x3000:
                        candidates.append((demangled, address, size))
            seen = set()
            for demangled, address, size in candidates:
                key = (address, size)
                if key in seen:
                    continue
                seen.add(key)
                result = disassemble(lib, address, size)
                native_trace_disassembly.append(
                    f"### {demangled} (0x{address:x}, {size} bytes)\\n{result.strip()}"
                )
            for symbol in TARGETS:
                entry = next((line.split() for line in symbols.splitlines() if line.rstrip().endswith(symbol)), None)
                if not entry or len(entry) < 8:
                    disassembly.append("### " + symbol + "\n[exported symbol not found]")
                    continue
                address = int(entry[1], 16) & ~1
                size = int(entry[2], 10)
                result = disassemble(lib, address, size)
                disassembly.append("### " + symbol + f" (0x{address:x}, {size} bytes)\n" + result.strip())
                if "RegisterProperties" in symbol or "RegisterSpriteProperties" in symbol:
                    registered_names.extend((symbol, name)
                                             for name in extract_registered_names(result, data, sections))
                if symbol == "_ZN6fusion6mode1010InitializeEPKNS0_14IHostInterfaceE":
                    class_registration_names.extend(
                        extract_registered_names(result, data, sections)
                    )
            # Resolve direct ARM/Thumb call sites for camera construction and setup.
            # This avoids guessing host defaults from property registration alone.
            full_disassembly = run(
                ["arm-linux-gnueabi-objdump", "-d", "-C", "-M", "force-thumb"], str(lib)
            )
            # Recover native text-layout consumers by scanning every instruction
            # that accesses the Text property block registered below.
            text_field_offsets = {
                0x2a8: "Size", 0x2d8: "HorzAlignment", 0x2e0: "VertAlignment",
                0x310: "FontID", 0x338: "FadingDirection", 0x368: "LineHeight",
                0x370: "Ellipsis", 0x378: "FadingEdgeStrength", 0x380: "Multiline",
                0x388: "Shadow", 0x390: "ShadowDirection", 0x398: "ShadowDistance",
                0x3a0: "ShadowColor", 0x3a8: "ShadowOpacity", 0x3d0: "StyleID",
                0x3f4: "LabelHeightMode", 0x424: "MaxLineCount", 0x428: "LineHeightMode",
            }
            current_function = "[unlabelled native code]"
            for line in full_disassembly.splitlines():
                function_match = re.match(r"^\s*[0-9a-f]+ <(.+)>:$", line)
                if function_match:
                    current_function = function_match.group(1)
                if "fusion::mode10::" not in current_function:
                    continue
                for offset, property_name in text_field_offsets.items():
                    hex_offset = f"0x{offset:x}"
                    decimal_offset = str(offset)
                    if re.search(rf"@\s*{re.escape(hex_offset)}\b", line) or re.search(
                            rf"#\s*{decimal_offset}(?:\D|$)", line):
                        text_field_accesses.append(
                            f"{property_name} @ {hex_offset} | {current_function} | {line.strip()}"
                        )
                        break
            text_field_accesses = list(dict.fromkeys(text_field_accesses))[:500]
            # Render(Node*) may be local/hidden; inspect its verified call target directly.
            render_node_disassembly = disassemble(lib, 0x5073c, 0x300)
            # Sprite::RegisterSpriteProperties is local in this build.
            sprite_property_disassembly = disassemble(lib, 0x61bc4, 0x180)
            # The target mask clipper's Type-0 path falls beyond the short
            # generic symbol window. Decode the complete function and its
            # mask-vertex accessor explicitly for exact list/keyframe recovery.
            native_trace_disassembly.extend([
                "### Sprite::ClipToMask full body (0x61fa0)\n"
                + disassemble(lib, 0x61fa0, 0x4d0).strip(),
                "### Nested ListProperty<Vector3> load callback (0x5546c)\n"
                + disassemble(lib, 0x5546c, 0xe8).strip(),
                "### Simple Vector3 list copy/load helper (0x56518)\n"
                + disassemble(lib, 0x56518, 0x64).strip(),
                "### Math::PointPlaneTest (0x54ee8)\n"
                + disassemble(lib, 0x54ee8, 0x78).strip(),
                "### Mask::InternalUpdate (0x54f60)\n"
                + disassemble(lib, 0x54f60, 0x1a8).strip(),
                "### Mask::GetMaskVertices (0x54f54)\n"
                + disassemble(lib, 0x54f54, 0x30).strip(),
                "### Sprite::ClipToMasks (0x62470)\n"
                + disassemble(lib, 0x62470, 0x50).strip(),
                "### Mask::Load (0x55bc8)\n"
                + disassemble(lib, 0x55bc8, 0x40).strip(),
                "### Mask copy constructor (0x55c18)\n"
                + disassemble(lib, 0x55c18, 0x110).strip(),
                "### Mask default constructor (0x55cfc)\n"
                + disassemble(lib, 0x55cfc, 0xb0).strip(),
                "### Mask::PointInMask full body (0x5556c)\n"
                + disassemble(lib, 0x5556c, 0x2e0).strip(),
                "### Mask::GenerateNormals (0x558d8)\n"
                + disassemble(lib, 0x558d8, 0x1dc).strip(),
                "### ICUFontImageInterface base constructor / LayoutParameters (0x533cc)\n"
                + disassemble(lib, 0x533cc, 0x130).strip(),
                "### LayoutICU constructor (0x540b0)\n"
                + disassemble(lib, 0x540b0, 0x40).strip(),
                "### TextLayoutWorker::LayoutImplementation (0x6fc74)\n"
                + disassemble(lib, 0x6fc74, 0x268).strip(),
                "### Text::CalcTextRenderRect (0x6b030)\n"
                + disassemble(lib, 0x6b030, 0x430).strip(),
            ])
            # Text::InternalRender dispatches through the Text object's vtable at
            # address-point offsets 0xac and 0xb0. Resolve these exact callbacks
            # to identify the native glyph/text draw implementation.
            text_vtable = next((line.split() for line in symbols.splitlines()
                                if line.rstrip().endswith("_ZTVN6fusion6mode104TextE")), None)
            if text_vtable and len(text_vtable) >= 8:
                vtable_address = int(text_vtable[1], 16)
                for slot_offset in (0xac, 0xb0):
                    slot_address = vtable_address + 8 + slot_offset
                    target = struct.unpack("<I", read_vaddr(data, sections, slot_address, 4))[0]
                    target_address = target & ~1
                    target_size = 0x180
                    for line in symbols.splitlines():
                        entry = line.split()
                        if len(entry) >= 8 and entry[3] == "FUNC":
                            try:
                                if (int(entry[1], 16) & ~1) == target_address:
                                    target_size = max(0x10, int(entry[2], 10))
                                    break
                            except (ValueError, IndexError):
                                pass
                    native_trace_disassembly.append(
                        f"### Text vtable slot +0x{slot_offset:x} -> 0x{target_address:x} ({target_size} bytes)\n"
                        + disassemble(lib, target_address, target_size).strip()
                    )
            # FontLibrary::FindFont is exported but absent from the earlier target report.
            font_library_disassembly = disassemble(lib, 0x4d360, 0x2d4)
            # Some Text layout methods are local symbols and absent from .dynsym.
            local_symbols = subprocess.run(["arm-linux-gnueabi-nm", "-anC", str(lib)],
                                            text=True, stdout=subprocess.PIPE,
                                            stderr=subprocess.STDOUT, check=False).stdout
            text_symbol_inventory = [
                line.strip() for line in local_symbols.splitlines()
                if len(line.split(None, 2)) == 3
                and line.split(None, 2)[1].lower() in ("t", "w")
                and ("Text::" in line or "Font" in line)
            ]
            text_methods = (
                "Text::GetBaseFontSize()", "Text::GetLayoutSize()",
                "Text::GetRenderRect()", "Text::GetBounds()",
                "Text::CalcTextRenderRect()", "Text::OnSizeChanged(",
                "Text::OnColorChanged(", "Text::InternalRender(",
                "Text::Render("
            )
            for symbol_line in local_symbols.splitlines():
                fields = symbol_line.split(None, 2)
                if len(fields) != 3 or fields[1].lower() not in ("t", "w"):
                    continue
                if not any(method in fields[2] for method in text_methods):
                    continue
                try:
                    address = int(fields[0], 16)
                except ValueError:
                    continue
                local_text_method_disassembly.append(
                    f"### {fields[2]} (0x{address:x})\n"
                    + disassemble(lib, address, 0x180).strip()
                )
            # Mask geometry is serialized as nested List<List<Vector3>>.
            # Recover concrete list-property virtual implementations instead
            # of interpreting the M10 payload as a flat float array.
            mask_list_symbols = []
            for symbol_line in local_symbols.splitlines():
                fields = symbol_line.split(None, 2)
                if len(fields) != 3 or fields[1].lower() not in ("t", "w"):
                    continue
                demangled = fields[2]
                if "ListProperty<" not in demangled and "PrimitiveProperty<" not in demangled:
                    continue
                if "Vector3T" not in demangled and "Vector3" not in demangled:
                    continue
                try:
                    address = int(fields[0], 16)
                except ValueError:
                    continue
                mask_list_symbols.append(
                    f"### {demangled} (0x{address:x})\\n"
                    + disassemble(lib, address, 0x100).strip()
                )
            native_trace_disassembly.extend(mask_list_symbols[:80])
            # Template list-property callbacks may be referenced only by
            # vtable relocations, with no demangled function symbol in .symtab.
            mask_vtable_relocations = []
            for symbol_line in symbols.splitlines():
                entry = symbol_line.split()
                if len(entry) < 8 or entry[-1] == "UND":
                    continue
                mangled = entry[-1]
                if not mangled.startswith("_ZTVN6fusion6mode1012ListProperty"):
                    continue
                if "Vector3" not in mangled:
                    continue
                try:
                    table_address = int(entry[1], 16)
                    table_size = int(entry[2], 10)
                except (ValueError, IndexError):
                    continue
                demangled = subprocess.run(
                    ["c++filt", mangled], text=True, stdout=subprocess.PIPE,
                    stderr=subprocess.DEVNULL, check=False
                ).stdout.strip()
                matches = []
                for relocation_line in relocation_dump.splitlines():
                    fields = relocation_line.split()
                    if not fields or not re.fullmatch(r"[0-9a-fA-F]+", fields[0]):
                        continue
                    try:
                        relocation_address = int(fields[0], 16)
                    except ValueError:
                        continue
                    if not (table_address <= relocation_address < table_address + table_size):
                        continue
                    try:
                        pointer_bytes = read_vaddr(data, sections, relocation_address, 4)
                        pointer = struct.unpack("<I", pointer_bytes)[0]
                    except (RuntimeError, struct.error):
                        pointer = 0
                    target = pointer & ~1
                    nearest = "unlabeled"
                    detail = relocation_line.strip() + f" ; addend=0x{pointer:08x} ; {nearest}"
                    if target:
                        detail += "\\n" + disassemble(lib, target, 0x90).strip()
                    matches.append(detail)
                mask_vtable_relocations.append(
                    f"### {demangled} (0x{table_address:x}, {table_size} bytes)\\n"
                    + "\\n".join(matches)
                )

            native_trace_disassembly.extend(mask_vtable_relocations)
            # Vtable symbols are retained even when template virtual methods
            # have no standalone ELF symbol. Resolve the concrete callbacks
            # from the list-property vtables and disassemble each target.
            native_symbol_addresses = []
            for symbol_line in local_symbols.splitlines():
                fields = symbol_line.split(None, 2)
                if len(fields) != 3:
                    continue
                try:
                    native_symbol_addresses.append((int(fields[0], 16), fields[2]))
                except ValueError:
                    continue
            native_symbol_addresses.sort()
            for symbol_line in local_symbols.splitlines():
                fields = symbol_line.split(None, 2)
                if len(fields) != 3 or fields[1].upper() != "V":
                    continue
                demangled = fields[2]
                if "ListProperty<" not in demangled or "Vector3T" not in demangled:
                    continue
                try:
                    table_address = int(fields[0], 16)
                    table = read_vaddr(data, sections, table_address, 24)
                except (ValueError, RuntimeError):
                    continue
                words = struct.unpack("<6I", table)
                callbacks = []
                for slot, pointer in enumerate(words[2:], start=2):
                    target = pointer & ~1
                    if target == 0:
                        continue
                    nearest = next((name for address, name in reversed(native_symbol_addresses)
                                    if address <= target and target - address < 0x400), "unlabeled")
                    callbacks.append(
                        f"slot {slot}: 0x{target:x} ({nearest})\\n"
                        + disassemble(lib, target, 0x90).strip()
                    )
                native_trace_disassembly.append(
                    f"### vtable {demangled} (0x{table_address:x})\\n"
                    + "\\n".join(callbacks)
                )

            lines = full_disassembly.splitlines()
            needles = ("Camera::Camera()", "Camera::SetupDistance", "Camera::SetupMillimeter")
            timeline_needles = ("Timeline::GetRenderCamera()", "Timeline::BuildUpdateTree()")
            for index, line in enumerate(lines):
                if any(needle in line for needle in needles):
                    start = max(0, index - 4)
                    end = min(len(lines), index + 5)
                    camera_callsite_disassembly.append("\n".join(lines[start:end]))
                if any(needle in line for needle in timeline_needles):
                    start = max(0, index - 5)
                    end = min(len(lines), index + 6)
                    timeline_camera_callsite_disassembly.append("\n".join(lines[start:end]))

            # Timeline::GetRenderCamera resolves camera references stored on a
            # Timeline and its ancestors. Trace every instruction touching the
            # recovered reference slots (+0x338/+0x33c), not just exported
            # symbols: the writer may be a local/hidden native function.
            camera_slot_accesses = []
            slot_pattern = re.compile(
                r"\[(?:r\d+|sp|ip|fp|sl)(?:,\s*#(?:824|828|0x338|0x33c))?\]"
                r"|#(?:824|828|0x338|0x33c)\b", re.I
            )
            for index, line in enumerate(lines):
                if slot_pattern.search(line):
                    # Keep only actual memory instructions to reduce unrelated constants.
                    if not re.search(r"\b(?:ldr|str|ldm|stm|vldr|vstr)\w*\b", line):
                        continue
                    start = index
                    while start > 0 and not re.match(r"^[0-9a-f]+ <.*>:$", lines[start-1].strip()):
                        start -= 1
                    end = min(len(lines), index + 2)
                    camera_slot_accesses.append("\n".join(lines[start:end]))

            # Include all symbol-table visibility classes for Timeline camera
            # methods. Hidden/local symbols are omitted by the old GLOBAL-only
            # inventory but can still contain the reference writer.
            timeline_camera_symbols = []
            for line in symbols.splitlines():
                entry = line.split()
                if len(entry) < 8 or entry[-1] == "UND":
                    continue
                mangled = entry[-1]
                if "Timeline" not in mangled and "GetRenderCamera" not in mangled:
                    continue
                demangled = subprocess.run(
                    ["c++filt", mangled], text=True, stdout=subprocess.PIPE,
                    stderr=subprocess.DEVNULL, check=False
                ).stdout.strip()
                if not any(token in demangled for token in (
                    "GetRenderCamera", "Timeline::", "Camera"
                )):
                    continue
                try:
                    address, size = int(entry[1], 16) & ~1, int(entry[2], 10)
                except (ValueError, IndexError):
                    continue
                if not size or size > 0x4000:
                    continue
                timeline_camera_symbols.append(
                    f"### {demangled} (0x{address:x}, {size} bytes)\n"
                    + disassemble(lib, address, size).strip()
                )
            helper = disassemble(lib, 0x416e0, 0x80)
            # The fixed key used by Timeline::BuildUpdateTree is fetched
            # through the anonymous helper at 0x4153c. Preserve its machine
            # code and the referenced static table for string-ID recovery.
            timeline_camera_lookup_helper = disassemble(lib, 0x4153c, 0x90)
            try:
                table_literal = struct.unpack("<I", read_vaddr(data, sections, 0x75cb4, 4))[0]
                # Thumb ADD Rd, PC uses the current instruction address + 4;
                # unlike an LDR literal, this base is not word-aligned.
                table_base = (table_literal + (0x75c4e + 4)) & 0xffffffff
                table_bytes = read_vaddr(data, sections, table_base, 192)
                names = [part.decode("ascii", "replace") for part in table_bytes.split(b"\0") if part]
                timeline_camera_lookup_table = (
                    f"literal=0x{table_literal:08x}; base=0x{table_base:08x}\n"
                    + "\n".join(f"[{i}] {value}" for i, value in enumerate(names))
                )
            except (RuntimeError, struct.error):
                timeline_camera_lookup_table = "[table address could not be resolved]"
            try:
                viewport_literal = struct.unpack("<I", read_vaddr(data, sections, 0x7590c, 4))[0]
                viewport_base = (viewport_literal + (0x758be + 4)) & 0xffffffff
                viewport_raw = read_vaddr(data, sections, viewport_base, 16)
                timeline_parent_lookup = (
                    f"literal=0x{viewport_literal:08x}; base=0x{viewport_base:08x}; "
                    f"key={viewport_raw.split(bytes([0]), 1)[0].decode('ascii', 'replace')}; raw={viewport_raw.hex()}"
                )
            except (RuntimeError, struct.error):
                timeline_parent_lookup = "[Timeline lookup address could not be resolved]"
            # Find direct call sites to the native Camera factory thunk and
            # render-camera resolver. Preserve the containing function labels.
            targets = {"0x58084": "Camera factory thunk",
                       "0x758a8": "Timeline::GetRenderCamera",
                       "0x45060": "ClassFactory::Create",
                       "0x4510c": "ClassFactory::AddType",
                       "0x57bac": "mode10::Initialize",
                       "0x50688": "GraphicsDevice::SortAndRender",
                       "0x50700": "GraphicsDevice::FlushDepthSorting",
                       "0x5073c": "GraphicsDevice::Render(Node)",
                       "0x77744": "Timeline::PolicyRender",
                       "0x41a84": "GraphicsDevice::GetActiveCamera",
                       "0xa77f0": "FxHost::ProjectToZDepth"}
            current_function = "[unknown function]"
            # The factory is registered through ClassFactory/ClassContainer
            # function pointers, so its references may be data relocations
            # rather than direct BL instructions.
            for section_name, section_base, section_offset, section_size in sections:
                if section_name not in (".rodata", ".data", ".data.rel.ro", ".got"):
                    continue
                raw_section = data[section_offset:section_offset + section_size]
                for offset in range(0, max(0, len(raw_section) - 3), 4):
                    value = struct.unpack_from("<I", raw_section, offset)[0]
                    if (value & ~1) == 0x58084:
                        factory_va = section_base + offset
                        camera_factory_pointer_refs.append(
                            f"{section_name}+0x{offset:x} (VA 0x{factory_va:x}) = 0x{value:08x}"
                        )
                        # ClassFactory::Create loads the creator from
                        # ClassContainer + 8; inspect that candidate object
                        # and locate references to its start in registration tables.
                        candidate_base = factory_va - 8
                        try:
                            raw = read_vaddr(data, sections, candidate_base, 0x30)
                            words = struct.unpack("<12I", raw)
                            camera_factory_struct_trace.append(
                                f"candidate ClassContainer 0x{candidate_base:x}: "
                                + " ".join(f"{word:08x}" for word in words)
                            )
                            for ref_name, ref_base, ref_offset, ref_size in sections:
                                if ref_name not in (".rodata", ".data", ".data.rel.ro", ".got"):
                                    continue
                                ref_raw = data[ref_offset:ref_offset + ref_size]
                                for ref_off in range(0, max(0, len(ref_raw) - 3), 4):
                                    ref_value = struct.unpack_from("<I", ref_raw, ref_off)[0]
                                    if (ref_value & ~1) == candidate_base:
                                        camera_factory_struct_trace.append(
                                            f"container reference: {ref_name}+0x{ref_off:x} "
                                            f"(VA 0x{ref_base + ref_off:x}) = 0x{ref_value:08x}"
                                        )
                        except (RuntimeError, struct.error):
                            camera_factory_struct_trace.append(
                                f"candidate ClassContainer 0x{candidate_base:x}: out of mapped range"
                            )
            for index, line in enumerate(lines):
                label = re.match(r"^\s*([0-9a-f]+) <(.+)>:$", line)
                if label:
                    current_function = f"{label.group(2)} (0x{label.group(1)})"
                for address, description in targets.items():
                    if re.search(r"\bblx?\s+" + r"(?:0x)?" + re.escape(address.replace("0x", "")) + r"\b", line):
                        start = max(0, index - 5)
                        end = min(len(lines), index + 3)
                        camera_factory_callers.append(
                            f"### {description} called by {current_function}\n"
                            + "\n".join(lines[start:end])
                        )
        if item["name"] == "liblz.so":
            for symbol in [
                "_ZN14DataCompressor10DecompressEPKhjRPhRj",
                "_ZN14DataCompressor8CompressEPKhjRPhRjNS_8StrategyE",
                "fastlz_decompress",
                "fastlz_compress_level",
            ]:
                entry = next((line.split() for line in symbols.splitlines() if line.rstrip().endswith(symbol)), None)
                if not entry or len(entry) < 8:
                    disassembly.append("### " + symbol + "\n[exported symbol not found]")
                    continue
                address = int(entry[1], 16) & ~1
                size = int(entry[2], 10)
                result = disassemble_auto(lib, address, size)
                disassembly.append("### " + symbol + f" (0x{address:x}, {size} bytes)\n" + result.strip())
            already_inspected = set(TARGETS)
            for line in symbols.splitlines():
                if "RegisterPropertiesEv" not in line or "GLOBAL" not in line:
                    continue
                entry = line.split()
                if len(entry) < 8 or entry[-1] in already_inspected:
                    continue
                symbol = entry[-1]
                address = int(entry[1], 16) & ~1
                size = int(entry[2], 10)
                result = disassemble(lib, address, size)
                registered_names.extend((symbol, name)
                                         for name in extract_registered_names(result, data, sections))
        elif item["name"] == "libmode10fx.so":
            fx_timeline_disassembly = [
                ("FxTimelineControl::Stop", 0xbc704, 0x138),
                ("FxTimelineControl::PlayWithNameInternal", 0xbc83c, 0x3a4),
                ("FxTimelineControl::PlayWithName", 0xbcbe0, 0x3e),
                ("FxTimelineControl::PlayFrames", 0xbcc20, 0x54),
                ("FxTimelineControl::PlayMarker(Marker const&)", 0xbcc74, 0x78),
                ("FxTimelineControl::GetMarker", 0xbf2c4, 0x166),
                ("FxTimelineControl::PlayMarker(StringEncoded)", 0xbfe8c, 0x110),
                ("TimelineController::PlayWithName", 0xc8f54, 0xd8),
            ]
            disassembly.extend(
                f"### {name} (0x{address:x})\n"
                + disassemble(lib, address, size).strip()
                for name, address, size in fx_timeline_disassembly
            )
    symbol_lines = [line for line in symbols.splitlines()
                    if "GLOBAL" in line or "WEAK" in line or "UND" in line]
    class_registration_table = []
    for name in class_registration_names:
        value = 5381
        for byte in name.encode("ascii", "replace"):
            value = (value * 33 + byte) & 0xffffffff
        class_registration_table.append(
            f"| {name} | 0x{value & 0x7fffffff:08x} |"
        )
    key_strings = [line for line in strings.splitlines() if KEYWORDS.search(line)]
    compression_symbols = [line for line in symbols.splitlines() if KEYWORDS.search(line)]
    return [
        f"## {item['name']}",
        "",
        f"Reference: {item['url']}",
        f"Git blob SHA-1: {git_blob}",
        f"SHA-256: {sha256}",
        f"Size: {len(data)} bytes",
        "",
        "### ELF header",
        header.strip(),
        "",
        "### Dynamic dependencies",
        dynamic.strip(),
        "",
        "### Global, weak and undefined symbols",
        "\n".join(symbol_lines[:1200]),
        "",
        "### Registered M10 property names",
        "\n".join(f"{symbol}: {name}" for symbol, name in registered_names),
        "",
        "### Native mode10 class registration names and class IDs",
        "| Class name | Native class ID |",
        "|---|---:|",
        *class_registration_table,
        "",
        "### Texture format lookup tables (enum indices; native enum names not yet recovered)",
        "| Enum index | Bits per pixel | Bytes per pixel | Compressed pixel data |",
        "|---:|---:|---:|",
        *texture_format_table,
        "",
        "### BuiltInFontFallbackPlan property-ID helper",
        helper.strip(),
        "",
        "### Timeline camera lookup helper (0x4153c)",
        timeline_camera_lookup_helper.strip(),
        "",
        "### Timeline camera lookup static table (referenced by BuildUpdateTree)",
        timeline_camera_lookup_table,
        "",
        "### Timeline parent Timeline lookup used by GetRenderCamera",
        timeline_parent_lookup,
        "",
        "### Direct callers of Camera factory and GetRenderCamera",
        "\\n\n".join(camera_factory_callers),
        "",
        "### Static data references to Camera factory thunk",
        "\n".join(camera_factory_pointer_refs),
        "",
        "### Camera ClassContainer candidate and registration references",
        "\n".join(camera_factory_struct_trace),
        "",
        "### Selected M10 parser/serializer disassembly",
        "\n\n".join(disassembly),
        "",
        "### Camera, timeline and depth render-path symbol discovery",
        "\n\n".join(native_trace_disassembly),
        "",
        "### Native nested mask list-property symbols",
        "\n".join(line for line in local_symbols.splitlines() if "ListProperty" in line and "Vector3" in line),
        "",
        "### GraphicsDevice::Render(Node*) direct address trace (0x5073c)",
        render_node_disassembly.strip(),
        "",
        "### Sprite::RegisterSpriteProperties direct address trace (0x61bc4)",
        sprite_property_disassembly.strip(),
        "",
        "### FontLibrary::FindFont direct address trace (0x4d360)",
        font_library_disassembly.strip(),
        "",
        "### Local Text and Font symbol inventory",
        "\n".join(text_symbol_inventory),
        "",
        "### Native Text field access scan",
        "\n".join(text_field_accesses),
        "",
        "### Local Text layout and render method traces",
        "\n\n".join(local_text_method_disassembly),
        "",
        "### Direct camera constructor and projection-setup call sites",
        "\\n\n".join(camera_callsite_disassembly),
        "",
        "### Timeline camera methods (all symbol visibility classes)",
        "\\n\n".join(timeline_camera_symbols),
        "",
        "### Call sites for Timeline camera lookup and update-tree construction",
        "\\n\n".join(timeline_camera_callsite_disassembly),
        "",
        "### Native memory accesses to Timeline camera reference slots (+0x338/+0x33c)",
        "\\n\n".join(camera_slot_accesses),
        "",
        "### Compression-related symbols",
        "\n".join(compression_symbols[:1000]),
        "",
        "### Strings matching M10/Fusion terms",
        "\n".join(key_strings[:1600]),
        "",
    ]

def main() -> int:
    sections = [
        "# HTC Sense mode10 native libraries: static inventory",
        "",
        "This is read-only static inspection of reference-ROM libraries. They are not copied into the app, redistributed, or treated as an Android 9–16 runtime.",
        "",
    ]
    for item in LIBRARIES:
        sections.extend(inspect(item))
    Path("docs/MODE10_NATIVE_RUNTIME_REPORT.md").write_text("\n".join(sections), encoding="utf-8")
    print("Verified and inspected " + ", ".join(item["name"] for item in LIBRARIES))
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
