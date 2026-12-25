#!/usr/bin/env python3
"""Forensic dump of opaque M10 Keyframes property payloads.

The outer M10 records and property IDs are decoded by the verified parser.
The Keyframes value codec is not yet known, so this tool preserves exact bytes
and reports aligned IEEE-754 candidates without assigning semantic meaning.
"""
from __future__ import annotations
import argparse, json, math, struct
from pathlib import Path

# When executed as "python tools/analyze_m10_keyframes.py", Python places the
# tools directory (not the repository root package) on sys.path.
from decode_m10_transform_properties import inspect_scene

def float_candidates(raw: bytes):
    found = []
    for offset in range(0, max(0, len(raw) - 3), 4):
        value = struct.unpack_from("<f", raw, offset)[0]
        if math.isfinite(value) and abs(value) <= 100000:
            found.append({"offset": offset, "value": round(value, 7)})
    return found

def inspect(path: Path):
    result = inspect_scene(path)
    records = []
    for control in result["controls"]:
        value = control["transform_properties"].get("Keyframes")
        if not isinstance(value, dict) or "raw_hex" not in value: continue
        raw = bytes.fromhex(value["raw_hex"])
        records.append({"control": control["control_name"], "native_class": control["native_class"],
            "node_offset": control["node_offset"], "size": len(raw), "hex": raw.hex(),
            "float32_aligned_candidates": float_candidates(raw)})
    return {"scene": path.name, "keyframe_payload_count": len(records), "payloads": records}

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("paths", nargs="+", type=Path)
    parser.add_argument("--json", type=Path, required=True)
    parser.add_argument("--report", type=Path, required=True)
    args = parser.parse_args()
    files = []
    for path in args.paths:
        if path.is_dir(): files.extend(sorted(path.rglob("*.m10")))
        elif path.is_file(): files.append(path)
    results = [inspect(path) for path in files]
    args.json.parent.mkdir(parents=True, exist_ok=True)
    args.json.write_text(json.dumps(results, indent=2), encoding="utf-8")
    lines = ["# Original HTC M10 keyframe payload inventory", "",
        "This is a forensic byte inventory, not a decoded animation. M10 Keyframes values are preserved exactly. Aligned float32 values are listed only as candidates; their meaning, interpolation mode, and time/value layout remain unconfirmed.", ""]
    for scene in results:
        lines += [f'## {scene["scene"]}', "", f'- Keyframe payloads: {scene["keyframe_payload_count"]}', ""]
        for item in scene["payloads"]:
            lines += [f'### {item["control"]} ({item["native_class"]})', "",
                f'- Node: {item["node_offset"]}', f'- Bytes: {item["size"]}',
                f'- Raw hex: {item["hex"]}', f'- Aligned float32 candidates: {item["float32_aligned_candidates"]}', ""]
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text("\\n".join(lines), encoding="utf-8")
    print(f'scenes={len(results)} keyframe_payloads={sum(x["keyframe_payload_count"] for x in results)}')
    print(f'wrote {args.report} and {args.json}')

if __name__ == "__main__": main()
