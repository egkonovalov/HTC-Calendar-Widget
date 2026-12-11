#!/usr/bin/env python3
"""Extract unchanged HTC calendar raster assets and scene resources from the source APK.

Usage:
  python3 tools/extract_original_htc_assets.py /path/to/htccalendarwidgets3d.apk

The script deliberately does not decode or rewrite proprietary .m10 files.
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
            data = archive.read(source)
            target = Path(destination)
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(data)
            print(f"{source} -> {destination} ({len(data)} bytes, sha256={hashlib.sha256(data).hexdigest()})")
        scene_root = Path("docs/original-scenes/extracted")
        for source in SCENES:
            data = archive.read(source)
            target = scene_root / Path(source).name
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(data)
            print(f"{source} -> {target} ({len(data)} bytes, sha256={hashlib.sha256(data).hexdigest()})")
    print("Raster assets and original scene files extracted byte-for-byte.")
    print("Note: .m10 files remain proprietary binaries; this script does not decode them.")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
