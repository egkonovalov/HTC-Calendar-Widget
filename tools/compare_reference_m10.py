#!/usr/bin/env python3
"""Compare the user's original HTC M10/R10 scenes with a public Sense ROM dump.

Only downloads reference bytes to the CI workspace; does not package or modify them.
"""
from __future__ import annotations
import hashlib
import urllib.request
from pathlib import Path

BASE = "https://raw.githubusercontent.com/Chairshot215/Harmonia_Evo_V_Decompiled/a974a385cf318e241b507aeb261a44f9adc90618/Decompiled_APKs/htccalendarwidgets3d/assets/Port/"
FILES = (
    "Agenda_Header_ListItem.m10", "Agenda_Header_ListItem.r10",
    "Agenda_ListItem.m10", "Agenda_ListItem.r10",
    "Agenda_ListView.m10", "Agenda_ListView.r10",
    "Calendar_4x1.m10", "Calendar_4x1.r10",
    "Calendar_4x4_ListItem.m10", "Calendar_4x4_ListItem.r10",
    "Calendar_4x4_ListView.m10", "Calendar_4x4_ListView.r10",
    "Calendar_Grid_ListItem.m10", "Calendar_Grid_ListItem.r10",
)

def sha(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()

def main() -> int:
    root = Path("app/src/main/assets/original-scenes")
    mismatches = []
    for name in FILES:
        local = root / ("qhd" if name.startswith(("Agenda_Header", "Agenda_ListItem")) else "qhd/port") / name
        if not local.is_file():
            raise FileNotFoundError(local)
        with urllib.request.urlopen(BASE + name, timeout=30) as response:
            external = response.read()
        original = local.read_bytes()
        same = sha(original) == sha(external)
        print(f"{'BYTE-MATCH' if same else 'DIFFERENT'} {name}: original={len(original)} bytes, ROM={len(external)} bytes, original_sha256={sha(original)}, ROM_sha256={sha(external)}")
        if not same:
            mismatches.append(name)
    print(f"Compared {len(FILES)} scene/sidecar files; exact matches={len(FILES)-len(mismatches)}, different={len(mismatches)}.")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
