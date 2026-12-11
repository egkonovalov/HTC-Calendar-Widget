#!/usr/bin/env python3
"""Extract byte-identical HTC calendar art, previews and Fusion scenes from source APK.

M10 payloads are retained inside the APK and under docs for analysis. This
script deliberately does not decode or rewrite the proprietary scene format.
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
# Original HTC preview captures are kept as forensic visual references only;
# they are not substituted for decoded scene data or packaged into the app.
PREVIEWS = {
    "res/drawable-port-hdpi/preview_calendar.png": "docs/original-previews/preview_calendar.png",
    "res/drawable-port-hdpi/preview_calendar_4x4.png": "docs/original-previews/preview_calendar_4x4.png",
    "res/drawable-port-hdpi/preview_calendar_agenda.png": "docs/original-previews/preview_calendar_agenda.png",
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
    print(f"{source} -> {destination} ({len(data)} bytes, sha256={hashlib.sha256(data).hexdigest()})")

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
        missing = [name for name in (*APK_ASSETS, *PREVIEWS, *SCENES) if name not in names]
        if missing:
            print("Source APK is missing expected entries:", *missing, sep="\n", file=sys.stderr)
            return 1
        for source, destination in APK_ASSETS.items():
            write_bytes(Path(destination), archive.read(source), source)
        for source, destination in PREVIEWS.items():
            write_bytes(Path(destination), archive.read(source), source)
        for source in SCENES:
            data = archive.read(source)
            if source.endswith(".m10") and not data.startswith(b"!01m"):
                raise ValueError(f"Unexpected M10 signature: {source}")
            relative = Path(source).relative_to("assets/scenes")
            write_bytes(Path("app/src/main/assets/original-scenes") / relative, data, source)
            write_bytes(Path("docs/original-scenes/extracted") / relative, data, source)
    print("Original HTC raster resources, preview references and M10/R10 scene files extracted byte-for-byte.")
    print("Preview images are references, not decoded scene assets; M10 files remain proprietary binary scenes.")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
