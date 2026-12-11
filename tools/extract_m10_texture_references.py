#!/usr/bin/env python3
"""Inventory image filenames referenced by HTC M10 scenes and extract APK matches."""
from __future__ import annotations
import argparse
import hashlib
import re
import zipfile
from collections import Counter, defaultdict
from pathlib import Path

STRING_RE = re.compile(rb"(?:[\x20-\x7e]\x00){3,}")
IMAGE_EXTENSIONS = (".png", ".jpg", ".jpeg", ".bmp", ".webp")

def extract_image_references(data: bytes) -> list[tuple[int, str]]:
    refs = []
    for match in STRING_RE.finditer(data):
        try:
            value = match.group().decode("utf-16le").rstrip("\x00")
        except UnicodeDecodeError:
            continue
        value = value.strip()
        if value.lower().endswith(IMAGE_EXTENSIONS) and "/" not in value and "\\" not in value:
            refs.append((match.start(), value))
    return refs

def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("apk", type=Path)
    ap.add_argument("--scenes", type=Path, default=Path("app/src/main/assets/original-scenes"))
    ap.add_argument("--output", type=Path, default=Path("app/src/main/assets/original-textures"))
    ap.add_argument("--report", type=Path, default=Path("docs/ORIGINAL_TEXTURE_REFERENCE_INVENTORY.md"))
    args = ap.parse_args()
    scenes = sorted(args.scenes.rglob("*.m10"))
    if not scenes:
        ap.error(f"no M10 scenes found under {args.scenes}")
    refs: dict[str, list[tuple[str, int]]] = defaultdict(list)
    for scene in scenes:
        for offset, name in extract_image_references(scene.read_bytes()):
            refs[name].append((scene.name, offset))
    args.output.mkdir(parents=True, exist_ok=True)
    extracted = {}
    missing = []
    with zipfile.ZipFile(args.apk) as apk:
        entries = defaultdict(list)
        for name in apk.namelist():
            entries[Path(name).name.lower()].append(name)
        for basename in sorted(refs, key=str.lower):
            candidates = entries.get(basename.lower(), [])
            if not candidates:
                missing.append(basename)
                continue
            candidates.sort(key=lambda x: (not x.startswith("res/"), len(x), x))
            chosen = candidates[0]
            payload = apk.read(chosen)
            target = args.output / basename
            target.write_bytes(payload)
            extracted[basename] = (chosen, len(payload), hashlib.sha256(payload).hexdigest())
    lines = [
        "# Original HTC scene texture reference inventory", "",
        f"Scanned {len(scenes)} original M10 scenes and found {len(refs)} distinct image filenames.",
        f"Extracted {len(extracted)} matching images byte-for-byte into {args.output}.",
        "", "| Scene image name | APK source | Bytes | SHA-256 | Referenced by |", "|---|---|---:|---|---|"
    ]
    for name, (source, size, digest) in sorted(extracted.items()):
        locations = ", ".join(f"{scene}@0x{offset:x}" for scene, offset in refs[name][:5])
        if len(refs[name]) > 5:
            locations += f", … ({len(refs[name])} refs)"
        lines.append(f"| {name} | {source} | {size} | {digest} | {locations} |")
    lines += ["", "## Unresolved scene image names", ""]
    for name in missing:
        scene_counts = Counter(scene for scene, _ in refs[name])
        locations = ", ".join(f"{scene} x{count}" for scene, count in sorted(scene_counts.items()))
        lines.append(f"- {name} ({len(refs[name])} references; {locations})")
    if not missing:
        lines.append("None.")
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"scene_image_names={len(refs)} extracted={len(extracted)} missing={len(missing)}")
    for name in missing:
        print(f"UNRESOLVED: {name}")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
