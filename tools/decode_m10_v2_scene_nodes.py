#!/usr/bin/env python3
"""Decode M10 v2 scene nodes that have property wrappers but no property bag."""
from __future__ import annotations

import argparse
import json
import re
import struct
import sys
from collections import defaultdict
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from tools.extract_m10_control_hierarchy import (
    PROPERTY_TAG, records, flatten, decode_property_bag,
)
from tools.decode_m10_transform_properties import read_property_entries

FACTORY_TAG = 0x7C8D30E7
FACTORY_HINTS = {
    0x19930C9C: ("FxTimelineControl", "same factory ID as typed FxTimelineControl nodes"),
    0x2B4171CE: ("Camera", "native mode10 Camera class ID recovered from libmode10.so"),
    0x51A63A9C: ("FxDynamicImage", "inferred from image-name, Vertices, Size and texture-reference signature"),
}
IMAGE_STRING_RE = re.compile(rb"(?:[\x20-\x7e]\x00){3,}")
IMAGE_EXTENSIONS = (".png", ".jpg", ".jpeg", ".bmp", ".webp")


def should_include_node(name: str, properties: dict, native_class: str) -> bool:
    """Keep named controls, timelines, and unnamed native Camera nodes."""
    return bool(name) or "Markers" in properties or native_class == "Camera"


def factory_id(data: bytes, node: dict) -> int | None:
    child = next((item for item in node["children"]
                  if item["tag"] == FACTORY_TAG and item["flags"] == 2 and item["size"] == 4), None)
    return struct.unpack_from("<I", data, child["payload_start"])[0] if child else None


def build_factory_map(paths: list[Path]) -> dict[int, str]:
    candidates: dict[int, set[str]] = defaultdict(set)
    for path in paths:
        data = path.read_bytes()
        tree = records(data, 16, len(data))
        for node in flatten(tree):
            bags = [item for item in node["children"]
                    if item["tag"] == PROPERTY_TAG and item["flags"] == 2]
            if not bags:
                continue
            for bag_node in bags:
                bag = decode_property_bag(data[bag_node["payload_start"]:bag_node["payload_end"]])
                if bag and bag["native_class"] != "unmapped":
                    fid = factory_id(data, node)
                    if fid is not None:
                        candidates[fid].add(bag["native_class"])
    return {fid: next(iter(classes)) for fid, classes in candidates.items() if len(classes) == 1}


def inspect_scene(path: Path, factory_map: dict[int, str]) -> dict:
    data = path.read_bytes()
    if len(data) < 16 or data[:4] != b"!01m":
        raise ValueError(f"{path}: invalid M10 header")
    version, root_word, root_tag = struct.unpack_from("<III", data, 4)
    if version != 2 or (root_word >> 4) != len(data) - 16:
        raise ValueError(f"{path}: expected valid M10 v2 root boundary")

    tree = records(data, 16, len(data))
    nodes = list(flatten(tree))
    controls = []
    by_offset = {}
    for node in nodes:
        properties, unknown = read_property_entries(data, node)
        fid = factory_id(data, node)
        bags = [item for item in node["children"]
                if item["tag"] == PROPERTY_TAG and item["flags"] == 2]
        bag = None
        if bags:
            bag = decode_property_bag(data[bags[0]["payload_start"]:bags[0]["payload_end"]])
        if not properties and bag is None:
            continue
        bag_props = bag["properties"] if bag else {}
        name = (bag_props.get("Control Name") or bag_props.get("Name")
                or properties.get("Name") or "")
        native_class = bag["native_class"] if bag else factory_map.get(fid, "unmapped")
        if not should_include_node(name, properties, native_class):
            continue
        control = {
            "control_name": name,
            "native_class": native_class,
            "class_guid": bag.get("guid") if bag else None,
            "factory_type_id": "0x%08x" % fid if fid is not None else None,
            "node_offset": "0x%x" % node["offset"],
            "node_tag": "0x%08x" % node["tag"],
            "scene_properties": bag_props,
            "transform_properties": properties,
            "unknown_properties": unknown,
            "parent_control_name": None,
            "parent_control_offset": None,
            "child_control_offsets": [],
        }
        controls.append(control)
        by_offset[node["offset"]] = control

    for node in nodes:
        control = by_offset.get(node["offset"])
        if control is None:
            continue
        ancestor = node.get("parent")
        while ancestor is not None:
            parent_control = by_offset.get(ancestor["offset"])
            if parent_control is not None:
                control["parent_control_name"] = parent_control["control_name"]
                control["parent_control_offset"] = parent_control["node_offset"]
                break
            ancestor = ancestor.get("parent")

    for control in controls:
        parent_offset = control["parent_control_offset"]
        if parent_offset is None:
            continue
        parent = by_offset.get(int(parent_offset, 16))
        if parent is not None:
            parent["child_control_offsets"].append(control["node_offset"])

    image_references = []
    for match in IMAGE_STRING_RE.finditer(data):
        try:
            name = match.group().decode("utf-16le").rstrip("\x00").strip()
        except UnicodeDecodeError:
            continue
        if not name.lower().endswith(IMAGE_EXTENSIONS) or "/" in name or "\\" in name:
            continue
        containing = [node for node in nodes
                      if node["payload_start"] <= match.start() < node["payload_end"]]
        node = min(containing, key=lambda item: item["size"]) if containing else None
        owner = None
        while node is not None:
            owner = by_offset.get(node["offset"])
            if owner is not None:
                break
            node = node.get("parent")
        image_references.append({
            "name": name,
            "offset": "0x%x" % match.start(),
            "owner_control": owner["control_name"] if owner else None,
            "owner_class": owner["native_class"] if owner else None,
        })

    return {
        "file": path.name,
        "file_size": len(data),
        "version": version,
        "root_tag": "0x%08x" % root_tag,
        "control_count": len(controls),
        "controls": controls,
        "image_references": image_references,
    }


def render(results: list[dict], factory_map: dict[int, str]) -> str:
    lines = [
        "# HTC M10 v2 scene-node decode",
        "",
        "This report includes named nodes that have property wrappers but no legacy property-bag record. Property-bag mappings are evidence-based; additional factory hints are explicitly documented below and remain provisional where inferred from node signatures.",
        "",
        "## Factory ID map",
        "",
        "| Factory ID | Native class |",
        "|---|---|",
    ]
    for fid, name in sorted(factory_map.items()):
        note = FACTORY_HINTS.get(fid, (name, "mapped from a typed property bag"))[1]
        lines.append(f"| 0x{fid:08x} | {name} ({note}) |")
    for scene in results:
        lines += [
            "",
            f"## {scene['file']}",
            "",
            f"- Bytes: {scene['file_size']}; M10 version: {scene['version']}; root tag: {scene['root_tag']}",
            f"- Named controls: {scene['control_count']}",
            "",
            "| Control | Class | Factory ID | Parent | Markers | Image refs |",
            "|---|---|---|---|---|---:|",
        ]
        refs = defaultdict(int)
        for ref in scene["image_references"]:
            refs[ref["owner_control"]] += 1
        for control in scene["controls"]:
            markers = control["transform_properties"].get("Markers", [])
            if isinstance(markers, list):
                marker_text = "; ".join(
                    f"{m.get('frame')}/{m.get('type')}/{m.get('name')}" for m in markers
                )
            else:
                marker_text = "raw"
            lines.append(
                f"| {control['control_name']} | {control['native_class']} | "
                f"{control['factory_type_id'] or ''} | {control['parent_control_name'] or ''} | "
                f"{marker_text} | {refs.get(control['control_name'], 0)} |"
            )
    return "\n".join(lines) + "\n"


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("paths", nargs="+", type=Path)
    parser.add_argument("--json", type=Path)
    parser.add_argument("--report", type=Path)
    args = parser.parse_args()
    paths = []
    for path in args.paths:
        paths.extend(sorted(path.rglob("*.m10")) if path.is_dir() else [path])
    if not paths:
        raise SystemExit("no M10 v2 scenes supplied")
    factory_map = build_factory_map(paths)
    for fid, (native_class, _note) in FACTORY_HINTS.items():
        factory_map.setdefault(fid, native_class)
    results = [inspect_scene(path, factory_map) for path in paths]
    report = render(results, factory_map)
    print(report)
    if args.json:
        args.json.parent.mkdir(parents=True, exist_ok=True)
        args.json.write_text(json.dumps({"factory_type_map": factory_map, "scenes": results},
                                        indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    if args.report:
        args.report.parent.mkdir(parents=True, exist_ok=True)
        args.report.write_text(report, encoding="utf-8")


if __name__ == "__main__":
    main()
