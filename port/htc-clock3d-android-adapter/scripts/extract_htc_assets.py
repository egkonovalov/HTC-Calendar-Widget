#!/usr/bin/env python3
"""Extract selected HTC M10 and preview assets from one APK."""
from pathlib import Path
import sys
import zipfile

apk = Path(sys.argv[1])
name = sys.argv[2]
out = Path("/tmp/htc-extract/assets") / name

def wanted(path: str) -> bool:
    if path.startswith("assets/") and path.endswith(".m10"):
        return True
    if not path.startswith("res/drawable"):
        return False
    base = path.rsplit("/", 1)[-1]
    return (
        (base.startswith("preview_") and base.endswith((".jpg", ".png")))
        or (base.startswith("weather_") and base.endswith(".png"))
    )

with zipfile.ZipFile(apk) as archive:
    selected = [path for path in archive.namelist() if wanted(path)]
    for entry in selected:
        target = out / entry
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(archive.read(entry))

print(f"{name}: extracted {len(selected)} matching assets")
