#!/usr/bin/env python3
"""Static inventory and selected disassembly of HTC Sense mode10 native libraries."""
from __future__ import annotations
import hashlib
import re
import subprocess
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
]
KEYWORDS = re.compile(r"m10|mode10|scene|node|tag|texture|control|resource|bitmap|image|load|save|decode|encode|serializer|deserializer|font|inflate|deflate|zlib|fxscene|fxobject", re.I)
TARGETS = [
    "_ZN6fusion12ClassFactory6CreateEj",
    "_ZN6fusion12ClassFactory7AddTypeEPNS_14ClassContainerE",
    "_ZN6fusion6mode1013TransformNode18RegisterPropertiesEv",
    "_ZN6fusion6mode106Camera18RegisterPropertiesEv",
    "_ZN6fusion6mode105Light18RegisterPropertiesEv",
    "_ZN6fusion6mode104Mask18RegisterPropertiesEv",
    "_ZN6fusion6mode1012PropertyList4LoadERNS0_12DeserializerE",
    "_ZN6fusion6mode107Texture4LoadERNS0_12DeserializerE",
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
]

def run(args: list[str], path: str) -> str:
    try:
        p = subprocess.run(args + [path], text=True, stdout=subprocess.PIPE,
                           stderr=subprocess.STDOUT, check=False)
        return p.stdout
    except FileNotFoundError:
        return "[tool unavailable: " + args[0] + "]"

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
        strings = subprocess.run(["strings", "-a", "-n", "4", str(lib)],
                                 text=True, stdout=subprocess.PIPE, check=False).stdout
        disassembly = []
        if item["name"] == "libmode10.so":
            for symbol in TARGETS:
                entry = next((line.split() for line in symbols.splitlines() if line.rstrip().endswith(symbol)), None)
                if not entry or len(entry) < 8:
                    disassembly.append("### " + symbol + "\n[exported symbol not found]")
                    continue
                address = int(entry[1], 16) & ~1
                size = int(entry[2], 10)
                command = ["arm-linux-gnueabi-objdump", "-d", "-C", "-M", "force-thumb",
                           f"--start-address=0x{address:x}", f"--stop-address=0x{address + size:x}", str(lib)]
                result = subprocess.run(command, text=True, stdout=subprocess.PIPE,
                                        stderr=subprocess.STDOUT, check=False)
                disassembly.append("### " + symbol + f" (0x{address:x}, {size} bytes)\n" + result.stdout.strip())
    symbol_lines = [line for line in symbols.splitlines()
                    if "GLOBAL" in line or "WEAK" in line or "UND" in line]
    key_strings = [line for line in strings.splitlines() if KEYWORDS.search(line)]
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
        "### Selected M10 parser/serializer disassembly",
        "\n\n".join(disassembly),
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
