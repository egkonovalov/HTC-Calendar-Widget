#!/usr/bin/env python3
"""Focused inventory of the original HTC 3D clock/weather M10 scenes."""
from __future__ import annotations
import argparse
import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from tools.extract_m10_control_hierarchy import inspect

# M10 stores these resource names as UTF-16LE ASCII strings.
IMAGE_RE = re.compile(rb"(?:[\x20-\x7e]\x00){3,}")
IMAGE_EXTENSIONS = (".png", ".jpg", ".jpeg", ".bmp", ".webp")


def image_refs(path: Path):
    data = path.read_bytes()
    result = []
    for match in IMAGE_RE.finditer(data):
        try:
            value = match.group().decode("utf-16le").rstrip("\x00")
        except UnicodeDecodeError:
            continue
        value = value.strip()
        if value.lower().endswith(IMAGE_EXTENSIONS) and "/" not in value and "\\" not in value:
            result.append({"offset": match.start(), "name": value})
    return result


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("scenes", nargs="+", type=Path)
    ap.add_argument("--json", type=Path)
    ap.add_argument("--report", type=Path)
    args = ap.parse_args()
    results = []
    for path in args.scenes:
        item = inspect(path)
        item["image_references"] = image_refs(path)
        item["timeline_names"] = sorted({
            x["properties"].get("Control Name", "")
            for x in item["controls"] if x["native_class"] == "FxTimelineControl"
        })
        item["text_labels"] = [
            x["properties"].get("Control Name", "")
            for x in item["controls"] if x["native_class"] == "FxTextLabel"
        ]
        item["hitboxes"] = [
            x["properties"].get("Control Name", "")
            for x in item["controls"] if x["native_class"] == "FxHitbox"
        ]
        results.append(item)

    if args.json:
        args.json.parent.mkdir(parents=True, exist_ok=True)
        args.json.write_text(json.dumps(results, ensure_ascii=False, indent=2) + "\n",
                             encoding="utf-8")

    lines = [
        "# Original HTC clock/weather M10 inventory", "",
        "Generated with the validated HTC M10 record/property-bag parser. "
        "Control names are decoded from original scene bytes; image references "
        "are UTF-16LE strings embedded in the scene. This is structural "
        "extraction, not a renderer or animation decoder.", ""
    ]
    for item in results:
        timeline_controls = sum(
            1 for control in item["controls"]
            if control["native_class"] == "FxTimelineControl"
        )
        lines += [
            f'## {item["file"]}', "",
            f'- Bytes: {item["file_size"]:,}',
            f'- Property bags: {item["property_bag_count"]:,}',
            f'- Named controls: {item["control_count"]:,}',
            f'- Timeline controls: {timeline_controls:,}',
            f'- Unique timeline names: {len(item["timeline_names"]):,}',
            f'- Text labels: {len(item["text_labels"]):,}',
            f'- Hitboxes: {len(item["hitboxes"]):,}', "",
            "### Text labels", ""
        ]
        lines += [f'- `{name}`' for name in item["text_labels"]]
        lines += ["", "### Hitboxes", ""]
        lines += [f'- `{name}`' for name in item["hitboxes"]]
        lines += ["", "### Timeline names", ""]
        lines += [f'- `{name}`' for name in item["timeline_names"]]
        lines += ["", "### Embedded image references", ""]
        lines += [
            f'- `{ref["name"]}` at 0x{ref["offset"]:x}'
            for ref in item["image_references"]
        ]
        lines.append("")

    report = "\n".join(lines)
    print(report)
    if args.report:
        args.report.parent.mkdir(parents=True, exist_ok=True)
        args.report.write_text(report + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
