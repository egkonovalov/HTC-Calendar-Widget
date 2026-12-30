#!/usr/bin/env python3
"""Validate and inventory New Desire Launcher's layered AClock JSON assets."""
from __future__ import annotations

import argparse
import json
from collections import Counter
from pathlib import Path

KNOWN_KINDS = {
    "static", "fixed", "day", "night", "hour", "minute", "second", "rings", "ringm"
}
REQUIRED_LAYER_FIELDS = {"tex", "kind", "s", "x", "y", "layer"}


def inspect(root: Path) -> dict:
    scene_files = sorted(root.glob("clock_*.json"))
    if not scene_files:
        raise ValueError(f"No clock_*.json scenes found in {root}")

    scenes = []
    kinds = Counter()
    textures = set()
    total_layers = 0
    missing = []
    unknown_kinds = []
    for path in scene_files:
        data = json.loads(path.read_text(encoding="utf-8-sig"))
        layers = data.get("layers")
        if not isinstance(layers, list):
            raise ValueError(f"{path.name}: layers must be an array")
        scene_kinds = Counter()
        for index, layer in enumerate(layers):
            if not isinstance(layer, dict):
                raise ValueError(f"{path.name}: layer {index} is not an object")
            absent = REQUIRED_LAYER_FIELDS - set(layer)
            if absent:
                raise ValueError(f"{path.name}: layer {index} missing {sorted(absent)}")
            kind = str(layer["kind"])
            kinds[kind] += 1
            scene_kinds[kind] += 1
            if kind not in KNOWN_KINDS:
                unknown_kinds.append({"scene": path.name, "index": index, "kind": kind})
            filename = str(layer.get("layer") or (str(layer["tex"]) + ".png"))
            if "/" in filename or "\\" in filename:
                raise ValueError(f"{path.name}: unsafe texture filename {filename!r}")
            textures.add(filename)
            if not (root / filename).is_file():
                missing.append({"scene": path.name, "index": index, "texture": filename})
        total_layers += len(layers)
        scenes.append({
            "file": path.name,
            "scene": data.get("scene"),
            "tilt": data.get("tilt"),
            "center": [data.get("cx"), data.get("cy")],
            "layer_count": len(layers),
            "kinds": dict(sorted(scene_kinds.items())),
        })

    if missing:
        raise ValueError("Missing texture files: " + json.dumps(missing, ensure_ascii=False))
    default = next((item for item in scenes if item["file"] == "clock_08.json"), None)
    if default is None:
        raise ValueError("Default clock_08.json scene is missing")
    return {
        "scene_count": len(scenes),
        "layer_count": total_layers,
        "unique_texture_count": len(textures),
        "kind_counts": dict(sorted(kinds.items())),
        "unknown_kinds": unknown_kinds,
        "scenes": scenes,
    }


def render(report: dict) -> str:
    lines = [
        "# New Desire AClock asset validation",
        "",
        f"- Scenes: {report['scene_count']}",
        f"- Ordered layers: {report['layer_count']}",
        f"- Unique referenced textures: {report['unique_texture_count']}",
        "- Missing textures: 0",
        "",
        "## Layer kinds",
        "",
        "| Kind | Count |",
        "|---|---:|",
    ]
    for kind, count in report["kind_counts"].items():
        lines.append(f"| {kind} | {count} |")
    lines += ["", "## Scenes", "", "| File | Layers | Tilt | Center | Layer kinds |", "|---|---:|---:|---|---|"]
    for scene in report["scenes"]:
        kinds = ", ".join(f"{k}: {v}" for k, v in scene["kinds"].items())
        lines.append(
            f"| {scene['file']} | {scene['layer_count']} | {scene['tilt']} | "
            f"{scene['center']} | {kinds} |"
        )
    lines += ["", "Unknown layer kinds: " + (json.dumps(report["unknown_kinds"]) if report["unknown_kinds"] else "none"), ""]
    return "\n".join(lines)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("root", type=Path)
    parser.add_argument("--json", type=Path)
    parser.add_argument("--report", type=Path)
    args = parser.parse_args()
    result = inspect(args.root)
    rendered = render(result)
    print(rendered)
    if args.json:
        args.json.parent.mkdir(parents=True, exist_ok=True)
        args.json.write_text(json.dumps(result, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    if args.report:
        args.report.parent.mkdir(parents=True, exist_ok=True)
        args.report.write_text(rendered, encoding="utf-8")


if __name__ == "__main__":
    main()
