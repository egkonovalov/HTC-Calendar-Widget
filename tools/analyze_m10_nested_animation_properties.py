#!/usr/bin/env python3
"""Inventory every nested M10 property record, including non-control timeline nodes.

This deliberately reports structure and raw bytes; it does not guess the meaning
of undocumented animation payloads.
"""
from __future__ import annotations
import argparse
import json
import struct
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from tools.decode_m10_transform_properties import PROPERTY_ID_NAMES
from tools.extract_m10_control_hierarchy import records, flatten, PROPERTY_TAG, decode_property_bag

PROPERTY_ENTRY_TAG = 0x22c58b2a
PROPERTY_ID_TAG = 0x7c898026
VALUE_TAG = 0x0e4a4722
ANIMATION_NAMES = {
    "Keyframes", "InFrame", "Duration", "TimelineInFrame", "TimelineDuration",
    "PlaybackSpeed", "PlaybackMode", "PlaybackState", "FramesPerSecond", "Markers",
}

def inspect(path: Path):
    data = path.read_bytes()
    tree = records(data, 16, len(data))
    nodes = list(flatten(tree))
    control_names = {}
    for node in nodes:
        if node["tag"] == PROPERTY_TAG and node["flags"] == 2:
            bag = decode_property_bag(data[node["payload_start"]:node["payload_end"]])
            if bag and "Control Name" in bag["properties"]:
                control_names[node["parent"]["offset"]] = bag["properties"]["Control Name"]

    entries = []
    for parent in nodes:
        for entry in parent["children"]:
            if entry["tag"] != PROPERTY_ENTRY_TAG or entry["flags"] != 1:
                continue
            id_node = next((x for x in entry["children"]
                            if x["tag"] == PROPERTY_ID_TAG and x["size"] == 4), None)
            value_node = next((x for x in entry["children"]
                               if x is not id_node and x["tag"] == VALUE_TAG), None)
            if id_node is None:
                continue
            pid = struct.unpack_from("<I", data, id_node["payload_start"])[0]
            name = PROPERTY_ID_NAMES.get(pid)
            if name not in ANIMATION_NAMES:
                continue
            raw = (data[value_node["payload_start"]:value_node["payload_end"]]
                   if value_node else b"")
            ancestors = []
            cur = parent
            owner = None
            while cur is not None:
                ancestors.append({"tag": "0x%08x" % cur["tag"],
                                  "flags": cur["flags"], "size": cur["size"],
                                  "offset": "0x%x" % cur["offset"]})
                if cur["offset"] in control_names and owner is None:
                    owner = control_names[cur["offset"]]
                cur = cur["parent"]
            entries.append({
                "property": name, "property_id": "0x%08x" % pid,
                "owner_control": owner, "parent_offset": "0x%x" % parent["offset"],
                "entry_offset": "0x%x" % entry["offset"],
                "value_tag": "0x%08x" % value_node["tag"] if value_node else None,
                "value_flags": value_node["flags"] if value_node else None,
                "value_size": len(raw), "raw_hex": raw.hex(),
                "ancestor_chain": ancestors,
            })
    return {"scene": path.name, "entries": entries,
            "animation_property_count": len(entries)}

def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("paths", nargs="+", type=Path)
    p.add_argument("--json", type=Path, required=True)
    p.add_argument("--report", type=Path, required=True)
    args = p.parse_args()
    files = []
    for path in args.paths:
        files.extend(sorted(path.rglob("*.m10")) if path.is_dir() else [path])
    results = [inspect(x) for x in files]
    args.json.parent.mkdir(parents=True, exist_ok=True)
    args.json.write_text(json.dumps(results, indent=2), encoding="utf-8")
    lines = ["# Nested M10 animation-property inventory", "",
             "All nested property records with animation-related property IDs are listed. Raw values are preserved; unknown codecs and interpolation are not inferred.", ""]
    for scene in results:
        lines += [f'## {scene["scene"]}', "",
                  f'- Animation-related property records: {scene["animation_property_count"]}', ""]
        for item in scene["entries"]:
            lines += [f'### {item["property"]} — {item["owner_control"] or "unresolved owner"}', "",
                      f'- Entry: {item["entry_offset"]}; parent: {item["parent_offset"]}',
                      f'- Value bytes: {item["value_size"]}; tag: {item["value_tag"]}',
                      f'- Raw hex: {item["raw_hex"]}',
                      f'- Ancestors: {" / ".join(x["tag"] for x in item["ancestor_chain"])}', ""]
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text("\n".join(lines), encoding="utf-8")
    print("scenes=%d animation_property_records=%d" %
          (len(results), sum(x["animation_property_count"] for x in results)))

if __name__ == "__main__":
    main()
