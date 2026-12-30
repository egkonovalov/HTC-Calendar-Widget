#!/usr/bin/env python3
"""Static inventory and targeted ARM disassembly of the Sense mode10fx runtime."""
from __future__ import annotations
import hashlib
import re
import subprocess
import struct
import tempfile
import urllib.request
from pathlib import Path

URL = "https://raw.githubusercontent.com/MiCode/patchrom_sensation/9ab16c8fad4a599ca4cd158b41cf1689762117a3/stockrom/system/lib/libmode10fx.so"
EXPECTED_GIT_BLOB = "563a44628c34106f09cbc96f0716204ec2db46c3"
KEYWORDS = re.compile(r"m10|mode10|scene|texture|control|resource|bitmap|image|load|save|decode|encode|font|xml|inflate|deflate|zlib|fxscene|fxobject", re.I)
TARGETS = [
    "_ZN6fusion2fx8controls8FxButton15GetTypeIdStaticEv",
    "_ZN6fusion2fx8controls14FxDynamicImage15GetTypeIdStaticEv",
    "_ZN6fusion2fx8controls10FxListItem15GetTypeIdStaticEv",
    "_ZN6fusion2fx8controls10FxListView15GetTypeIdStaticEv",
    "_ZN6fusion2fx8controls11FxTextLabel15GetTypeIdStaticEv",
    "_ZN6fusion2fx8controls20FxCellSceneContainer15GetTypeIdStaticEv",
    "_ZN6fusion2fx8controls19FxSizeBasedListItem15GetTypeIdStaticEv",
    "_ZN6fusion2fx8controls19FxSizeBasedListView15GetTypeIdStaticEv",
    "_ZN6fusion2fx8controls13FxDragControl15GetTypeIdStaticEv",
    "_ZN6fusion2fx8controls13FxDropControl15GetTypeIdStaticEv",
    "_ZN6fusion2fx8controls15FxSettingButton15GetTypeIdStaticEv",
    "_ZN6fusion2fx8controls11FxTextInput15GetTypeIdStaticEv",
    "_ZN6fusion2fx9FxControl6OnLoadERKNS_3MapINS_13StringEncodedINS_13UTF16EncodingEEES5_EE",
    "_ZN6fusion2fx18ControlInformation4LoadERNS_12MemoryStreamEPNS_6mode104NodeE",
    "_ZN6fusion2fx17FxTimelineControl9GetMarkerERKNS_13StringEncodedINS_13UTF16EncodingEEE",
    "_ZN6fusion2fx17FxTimelineControl14ContainsMarkerERKNS_13StringEncodedINS_13UTF16EncodingEEE",
    "_ZN6fusion2fx17FxTimelineControl10PlayMarkerERKNS_6mode106MarkerENS2_12PlaybackMode4EnumERKNS_9RealFloatEbSA_NS2_11Interpolate8FunctionE",
    "_ZN6fusion2fx17FxTimelineControl10PlayMarkerERKNS_13StringEncodedINS_13UTF16EncodingEEENS_6mode1012PlaybackMode4EnumERKNS_9RealFloatEbSC_NS7_11Interpolate8FunctionE",
    "_ZN6fusion2fx17FxTimelineControl20PlayWithNameInternalERKNS_13StringEncodedINS_13UTF16EncodingEEERKNS_9RealFloatES9_NS_6mode1012PlaybackMode4EnumES9_bS9_NSA_11Interpolate8FunctionE",
    "_ZN6fusion2fx17FxTimelineControl16SetFrameInternalERKNS_9RealFloatE",
    "_ZN6fusion2fx17FxTimelineControl23EventListenerController14UpdateTimelineEPNS_6mode108TimelineERKNS_9RealFloatES8_S8_S8_",
    # Camera ownership and render-scene lifecycle: these functions are the
    # missing bridge between FxScene loading and Timeline::GetRenderCamera().
    "_ZN6fusion2fx7FxSceneC1Ev",
    "_ZN6fusion2fx7FxScene14CreateInstanceERKNS_3RefINS0_8FxObjectEEE",
    "_ZN6fusion2fx7FxScene12LoadInternalERKNS_3RefINS0_11SceneLoaderEEEb",
    "_ZN6fusion2fx7FxScene4LoadERKNS_3RefINS0_11SceneLoaderEEEb",
    "_ZN6fusion2fx7FxScene7ProcessEPNS_6mode1014GraphicsDeviceE",
    "_ZN6fusion2fx7FxScene6RenderERNS_6mode1014GraphicsDeviceE",
    "_ZN6fusion2fx7FxScene6UpdateERNS_6mode1014GraphicsDeviceERKNS_9RealFloatE",
    "_ZN6fusion2fx6FxView11CreateSceneERKNS_3RefINS0_11SceneLoaderEEEb",
    "_ZN6fusion2fx6FxHost9SetupViewERKNS_6mode106FxViewE",
    "_ZN6fusion2fx6FxHost10RenderViewERKNS_6mode106FxViewE",
    "_ZN6fusion2fx6FxHost23RenderThread_SetupFrameERKNS_6mode106FxViewE",
    "_ZN6fusion2fx6FxHost20OnViewSurfaceChangedERKNS_3RefINS0_6FxViewEEE",
]

def run(args: list[str], path: str) -> str:
    try:
        p = subprocess.run(args + [path], text=True, stdout=subprocess.PIPE,
                           stderr=subprocess.STDOUT, check=False)
        return p.stdout
    except FileNotFoundError:
        return "[tool unavailable: " + args[0] + "]"

def elf_sections(data: bytes):
    if data[:4] != b"\x7fELF" or data[4] != 1 or data[5] != 1:
        raise RuntimeError("expected ELF32 little-endian reference library")
    shoff = struct.unpack_from("<I", data, 32)[0]
    shentsize, shnum, shstrndx = struct.unpack_from("<HHH", data, 46)
    headers = [struct.unpack_from("<IIIIIIIIII", data, shoff + i * shentsize)
               for i in range(shnum)]
    names_header = headers[shstrndx]
    names = data[names_header[4]:names_header[4] + names_header[5]]
    sections = []
    for header in headers:
        name_offset, sh_type, flags, address, offset, size = header[:6]
        end = names.find(b"\0", name_offset)
        name = names[name_offset:end].decode("ascii", "replace")
        sections.append((name, address, offset, size))
    return sections

def read_vaddr(data: bytes, sections, address: int, count: int) -> bytes:
    for name, base, offset, size in sections:
        if base <= address and address + count <= base + size:
            file_offset = offset + address - base
            return data[file_offset:file_offset + count]
    raise RuntimeError(f"virtual address 0x{address:x} is outside ELF sections")

def extract_guid_string(data: bytes, sections, symbol_line: str):
    entry = symbol_line.split()
    start = int(entry[1], 16) & ~1
    # Thumb GetTypeIdStatic routines load the Guid object pointer from
    # start+0x30 and the GUID string pointer from start+0x34. The latter
    # is PC-relative to the ADD r1, pc instruction at start+0x1a.
    literal = struct.unpack("<I", read_vaddr(data, sections, start + 0x34, 4))[0]
    pc = start + 0x1a + 4
    string_address = (literal + pc) & 0xffffffff
    raw = read_vaddr(data, sections, string_address, 64)
    match = re.search(rb"\{([0-9A-Fa-f]{8}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{12})\}", raw)
    if not match:
        raise RuntimeError(f"no GUID literal near 0x{string_address:x}")
    return match.group(1).decode("ascii").upper()

def main() -> int:
    with urllib.request.urlopen(URL, timeout=60) as response:
        data = response.read()
    git_blob = hashlib.sha1(b"blob " + str(len(data)).encode() + b"\0" + data).hexdigest()
    sha256 = hashlib.sha256(data).hexdigest()
    if git_blob != EXPECTED_GIT_BLOB:
        raise RuntimeError(f"Git blob SHA mismatch: {git_blob}")
    with tempfile.TemporaryDirectory(prefix="mode10fx-") as td:
        lib = Path(td) / "libmode10fx.so"
        lib.write_bytes(data)
        header = run(["readelf", "-h"], str(lib))
        symbols = run(["readelf", "-Ws"], str(lib))
        dynamic = run(["readelf", "-d"], str(lib))
        strings = subprocess.run(["strings", "-a", "-n", "4", str(lib)],
                                  text=True, stdout=subprocess.PIPE, check=False).stdout
        sections = elf_sections(data)
        disassembly = []
        type_guid_lines = []
        symbol_entries = [line.split() for line in symbols.splitlines()
                          if "GetTypeIdStaticEv" in line and "GLOBAL" in line]
        for entry in symbol_entries:
            try:
                guid = extract_guid_string(data, sections, " ".join(entry))
                type_guid_lines.append(f"{entry[-1]}: {guid}")
            except (RuntimeError, ValueError, struct.error) as error:
                type_guid_lines.append(f"{entry[-1]}: [unresolved: {error}]")
        for symbol in TARGETS:
            entry = next((line.split() for line in symbols.splitlines()
                          if line.rstrip().endswith(symbol)), None)
            if not entry or len(entry) < 8:
                disassembly.append("### " + symbol + "\\n[symbol not found]")
                continue
            address = int(entry[1], 16) & ~1
            size = int(entry[2], 10)
            result = subprocess.run(
                ["arm-linux-gnueabi-objdump", "-d", "-C", "-M", "force-thumb",
                 f"--start-address=0x{address:x}",
                 f"--stop-address=0x{address + size:x}", str(lib)],
                text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, check=False
            )
            disassembly.append("### " + symbol + f" (0x{address:x}, {size} bytes)\\n" + result.stdout.strip())

        # The vendor build hides several FxHost/FxView methods as LOCAL ELF
        # symbols. Include them because render-thread camera/surface setup
        # is not necessarily exported from libmode10fx.so.
        host_symbol_lines = []
        host_disassembly = []
        host_class = re.compile(r"FxHost|FxView|FxScene|FxWorkspace|FxSceneContainer")
        host_method = re.compile(r"Setup|Render|Create|Load|Process|Update|Camera|Surface|View|Initialize|Attach|OnLoad|InitScene")
        seen_addresses = set()
        for line in symbols.splitlines():
            entry = line.split()
            if len(entry) < 8 or "FUNC" not in entry or not host_class.search(entry[-1]):
                continue
            if not host_method.search(entry[-1]) or "GetTypeIdStatic" in entry[-1]:
                continue
            address = int(entry[1], 16) & ~1
            size = int(entry[2], 10)
            if size <= 0 or size > 6000 or address in seen_addresses:
                continue
            seen_addresses.add(address)
            host_symbol_lines.append(line)
            if len(host_disassembly) >= 160:
                continue
            result = subprocess.run(
                ["arm-linux-gnueabi-objdump", "-d", "-C", "-M", "force-thumb",
                 f"--start-address=0x{address:x}",
                 f"--stop-address=0x{address + size:x}", str(lib)],
                text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, check=False
            )
            host_disassembly.append(
                "### " + entry[-1] + f" (0x{address:x}, {size} bytes; {entry[4]} binding)\\n"
                + result.stdout.strip()
            )
    sym_lines = [line for line in symbols.splitlines()
                 if "GLOBAL" in line or "WEAK" in line or "JNI_OnLoad" in line]
    key_strings = [line for line in strings.splitlines() if KEYWORDS.search(line)]
    report = [
        "# mode10fx native runtime: static inventory and control type IDs",
        "",
        "Reference: MiCode/patchrom_sensation, commit 9ab16c8fad4a599ca4cd158b41cf1689762117a3, path stockrom/system/lib/libmode10fx.so.",
        f"Git blob SHA-1: {git_blob}",
        f"SHA-256: {sha256}",
        f"Size: {len(data)} bytes",
        "",
        "This is read-only static analysis. The reference library is downloaded into a temporary CI directory, not committed or packaged into the Android app.",
        "",
        "## ELF header",
        header.strip(),
        "",
        "## Dynamic dependencies",
        dynamic.strip(),
        "",
        "## Exported/global symbols",
        "\n".join(sym_lines[:500]),
        "",
        "## GUIDs returned by original Fusion controls",
        "\n".join(type_guid_lines),
        "",
        "## Control type-ID and property-loading routines",
        "\n\n".join(disassembly),
        "",
        "## Local and exported FxHost/FxView/FxScene render-path symbols",
        "\\n".join(host_symbol_lines),
        "",
        "## Full host/view/scene render-path disassembly (including LOCAL symbols)",
        "\\n\\n".join(host_disassembly),
        "",
        "## Strings matching M10/Fusion parser terms",
        "\n".join(key_strings[:1000]),
        "",
    ]
    Path("docs/MODE10FX_NATIVE_RUNTIME_REPORT.md").write_text("\n".join(report), encoding="utf-8")
    print(f"mode10fx verified: {len(data)} bytes, sha256={sha256}; exported/global symbols={len(sym_lines)}, keyword strings={len(key_strings)}")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
