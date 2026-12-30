#!/usr/bin/env python3
"""Focused inventory of the original HTC 3D clock/weather M10 scenes."""
from __future__ import annotations
import argparse, json, re, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from tools.extract_m10_control_hierarchy import inspect

IMAGE_RE = re.compile(rb"(?:[\\x20-\\x7e]\\x00){3,}")

def image_refs(path: Path):
    data = path.read_bytes()
    result = []
    for match in IMAGE_RE.finditer(data):
        try: value = match.group().decode("utf-16le").rstrip("\\x00")
        except UnicodeDecodeError: continue
        if value.lower().endswith((".png", ".jpg", ".jpeg", ".bmp", ".webp")):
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
        item["timeline_names"] = sorted({x["properties"].get("Control Name","")
            for x in item["controls"] if x["native_class"] == "FxTimelineControl"})
        item["text_labels"] = [x["properties"].get("Control Name","")
            for x in item["controls"] if x["native_class"] == "FxTextLabel"]
        item["hitboxes"] = [x["properties"].get("Control Name","")
            for x in item["controls"] if x["native_class"] == "FxHitbox"]
        results.append(item)
    if args.json:
        args.json.parent.mkdir(parents=True, exist_ok=True)
        args.json.write_text(json.dumps(results, ensure_ascii=False, indent=2)+"\\n", encoding="utf-8")
    lines = ["# Original HTC clock/weather M10 inventory", "",
        "Generated with the validated HTC M10 record/property-bag parser. Control names are decoded from original scene bytes; image references are UTF-16LE strings embedded in the scene. This is structural extraction, not a renderer or animation decoder.", ""]
    for x in results:
        lines += [f'## {x["file"]}', "",
            f'- Bytes: {x["file_size"]}', f'- Structural records: {x["control_count"] and x["property_bag_count"]}', 
            f'- Named controls: {x["control_count"]}', f'- Timeline controls: {len(x["timeline_names"])} unique names',
            f'- Text labels: {len(x["text_labels"])}', f'- Hitboxes: {len(x["hitboxes"])}', "",
            "### Text labels", ""]
        lines += [f'- `{n}`' for n in x["text_labels"]]
        lines += ["", "### Hitboxes", ""]
        lines += [f'- `{n}`' for n in x["hitboxes"]]
        lines += ["", "### Timeline names", ""]
        lines += [f'- `{n}`' for n in x["timeline_names"]]
        lines += ["", "### Embedded image references", ""]
        lines += [f'- `{r["name"]}` at 0x{r["offset"]:x}' for r in x["image_references"]]
        lines.append("")
    report = "\\n".join(lines)
    print(report)
    if args.report:
        args.report.parent.mkdir(parents=True, exist_ok=True)
        args.report.write_text(report+"\\n", encoding="utf-8")
if __name__ == "__main__":
    main()
