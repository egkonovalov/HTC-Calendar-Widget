#!/usr/bin/env python3
"""Extract byte-identical HTC calendar art and Fusion scene files from source APK.

The proprietary M10 payloads are retained both as build inputs inside the APK
and as analysis copies under docs/original-scenes/extracted. They are not
decoded or rewritten by this script.
"""
from __future__ import annotations
import hashlib
import sys
import zipfile
from pathlib import Path

APK_ASSETS = {
    "res/drawable-hdpi/icon.png": "app/src/main/res/drawable-nodpi/htc_calendar_icon.png",
    "res/drawable-hdpi/calendar_day_focus.png": "app/src/main/res/drawable-nodpi/htc_calendar_day_focus.png",
    "res/drawable-hdpi/calendar_day_press.png": "app/src/main/res/drawable-nodpi/htc_calendar_day_press.png",
    "res/drawable-hdpi/calendar_today.png": "app/src/main/res/drawable-nodpi/htc_calendar_today.png",
    "res/drawable-hdpi/calendar_green_indicator.png": "app/src/main/res/drawable-nodpi/htc_calendar_green_indicator.png",
    "res/drawable-hdpi/calendar_grey_indicator.png": "app/src/main/res/drawable-nodpi/htc_calendar_grey_indicator.png",
}
SCENES = (
    "assets/scenes/qhd/Agenda_Header_ListItem.m10",
    "assets/scenes/qhd/Agenda_Header_ListItem.r10",
    "assets/scenes/qhd/Agenda_ListItem.m10",
    "assets/scenes/qhd/Agenda_ListItem.r10",
    "assets/scenes/qhd/port/Calendar_4x4_ListView.m10",
    "assets/scenes/qhd/port/Calendar_4x4_ListItem.m10",
    "assets/scenes/qhd/port/Calendar_Grid_ListItem.m10",
    "assets/scenes/qhd/port/Calendar_4x1.m10",
    "assets/scenes/qhd/port/Agenda_ListView.m10",
    "assets/scenes/qhd/port/Calendar_4x4_ListView.r10",
    "assets/scenes/qhd/port/Calendar_4x4_ListItem.r10",
    "assets/scenes/qhd/port/Calendar_Grid_ListItem.r10",
    "assets/scenes/qhd/port/Calendar_4x1.r10",
    "assets/scenes/qhd/port/Agenda_ListView.r10",
)

def write_bytes(destination: Path, data: bytes, source: str) -> None:
    destination.parent.mkdir(parents=True, exist_ok=True)
    destination.write_bytes(data)
    digest = hashlib.sha256(data).hexdigest()
    print(f"{source} -> {destination} ({len(data)} bytes, sha256={digest})")

def main() -> int:
    if len(sys.argv) != 2:
        print("Usage: extract_original_htc_assets.py SOURCE.apk", file=sys.stderr)
        return 2
    apk = Path(sys.argv[1])
    if not apk.is_file():
        print(f"APK not found: {apk}", file=sys.stderr)
        return 2
    with zipfile.ZipFile(apk) as archive:
        names = set(archive.namelist())
        missing = [name for name in (*APK_ASSETS, *SCENES) if name not in names]
        if missing:
            print("Source APK is missing expected entries:", *missing, sep="\n", file=sys.stderr)
            return 1
        for source, destination in APK_ASSETS.items():
            write_bytes(Path(destination), archive.read(source), source)
        for source in SCENES:
            data = archive.read(source)
            # Preserve the full original relative path in the APK to avoid collisions.
            apk_destination = Path("app/src/main/assets/original-scenes") / source.removeprefix("assets/scenes/")
            write_bytes(apk_destination, data, source)
            docs_destination = Path("docs/original-scenes/extracted") / Path(source).name
            write_bytes(docs_destination, data, source)
            if source.endswith(".m10"):
                if not data.startswith(b"!01m") or len(data) < 16:
                    raise ValueError(f"Unexpected M10 header: {source}")
                declared = int.from_bytes(data[8:12], "little")
                if declared + 16 != len(data):
                    raise ValueError(f"M10 payload length mismatch: {source}: {declared} vs {len(data)-16}")
    print("Original HTC raster resources and M10/R10 scene files extracted byte-for-byte.")
    print("M10 files are packaged for future runtime/parser work; they remain proprietary binary scenes.")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
