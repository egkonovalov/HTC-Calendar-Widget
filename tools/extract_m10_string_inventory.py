#!/usr/bin/env python3
"""Extract length-prefixed UTF-16 strings and scene control names from M10 files."""
from __future__ import annotations
import collections
import re
import struct
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path("app/src/main/assets/original-scenes")

def records(data: bytes):
    found = []
    for off in range(len(data) - 2):
        n = struct.unpack_from("<H", data, off)[0]
        if not 1 <= n <= 300:
            continue
        end = off + 2 + 2 * n
        if end > len(data):
            continue
        raw = data[off + 2:end]
        chars = []
        valid = True
        for i in range(0, len(raw), 2):
            lo, hi = raw[i], raw[i + 1]
            if hi != 0 or not (32 <= lo <= 126 or lo in (9, 10, 13)):
                valid = False
                break
            chars.append(chr(lo))
        if valid:
            found.append((off, "".join(chars), end))
    chosen = []
    last_end = -1
    for rec in found:
        if rec[0] >= last_end:
            chosen.append(rec)
            last_end = rec[2]
    return chosen

def paired_values(recs, key):
    out = []
    for i, rec in enumerate(recs[:-1]):
        if rec[1] == key and recs[i + 1][0] == rec[2]:
            out.append(recs[i + 1][1])
    return out

def main():
    lines = ["# M10 embedded text and control inventory", "",
             "This is a read-only extraction of UTF-16 text embedded in the original M10 scene binaries. It does not yet decode transforms, geometry, animation curves, or textures.", ""]
    for path in sorted(ROOT.rglob("*.m10")):
        data = path.read_bytes()
        recs = records(data)
        names = paired_values(recs, "Control Name")
        type_ids = paired_values(recs, "ControlTypeId")
        size_word = struct.unpack_from("<I", data, 8)[0] if len(data) >= 12 else 0
        lines.extend([f"## {path.name}", "",
                      f"- File bytes: {len(data)}",
                      f"- Encoded payload length: {size_word >> 4} (matches file length minus 16: {(size_word >> 4) == len(data)-16})",
                      f"- Length-prefixed UTF-16 records: {len(recs)}",
                      f"- Control Name entries: {len(names)}",
                      f"- ControlTypeId entries: {len(type_ids)}"])
        if names:
            counts = collections.Counter(names)
            lines.append("- Unique controls: " + str(len(counts)))
            lines.append("- Controls in scene order:")
            lines.extend([f"  - {name}" for name in names])
        if type_ids:
            lines.append("- Control type GUIDs: " + ", ".join(sorted(set(type_ids))))
        lines.append("")
    main_scene = ROOT / "qhd/port/Calendar_4x4_ListItem.m10"
    sidecar = ROOT / "qhd/port/Calendar_4x4_ListItem.r10"
    if main_scene.exists() and sidecar.exists():
        data = main_scene.read_bytes()
        names = paired_values(records(data), "Control Name")
        cells = [name for name in names if re.fullmatch(r"Calendar_Item_\d{2}", name)]
        cell_children = collections.Counter()
        for i, name in enumerate(names):
            if re.fullmatch(r"Calendar_Item_\d{2}", name):
                for child in names[i + 1:i + 9]:
                    cell_children[child] += 1
        xml = ET.parse(sidecar).getroot()
        values = [(e.attrib.get("name", ""), e.text or "") for e in xml.findall("string")]
        lines.extend(["## Calendar grid resource correlation", "",
                      f"- Parent date-cell controls: {len(cells)}",
                      f"- First/last parent: {cells[0] if cells else 'none'} / {cells[-1] if cells else 'none'}",
                      f"- Original R10 string entries: {len(values)}",
                      "- R10 value distribution: " + str(collections.Counter(v for _, v in values)),
                      "- First 12 R10 entries: " + ", ".join(f"{k}={v}" for k, v in values[:12]),
                      "- Repeated child-control counts: " + ", ".join(f"{k}×{v}" for k, v in cell_children.items()),
                      ""])
    Path("docs/M10_STRING_INVENTORY.md").write_text("\n".join(lines), encoding="utf-8")
    print("M10 string inventory written: docs/M10_STRING_INVENTORY.md")

if __name__ == "__main__":
    main()
