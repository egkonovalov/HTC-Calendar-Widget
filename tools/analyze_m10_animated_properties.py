#!/usr/bin/env python3
"""Decode animated transform-property payloads embedded in original HTC M10 scenes.

The outer property wrapper and keyframe record layout are validated against the
original scenes. The second 32-bit word is a frame span: non-final spans reach
the next keyframe, and the final span reaches the owning timeline's TimelineDuration.
"""
from __future__ import annotations

import argparse
import json
import math
import struct
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from tools.decode_m10_transform_properties import inspect_scene

RECORD_TAGS = (0x7c8d30e7, 0x2da8231e, 0x7c8c61c0, 0x6319673a)
PROPERTY_COMPONENTS = {
    "Position": 3, "Scale": 3, "Rotation": 4, "Opacity": 1,
    "Size": 2, "Color": 4, "ShadowColor": 4, "Highlight": 4,
    "PivotPosition": 3, "PivotScale": 3, "PivotRotation": 4,
}

def parse_record_stream(raw: bytes):
    records = []
    pos = 0
    while pos < len(raw):
        if pos + 8 > len(raw):
            raise ValueError("truncated record header")
        word, tag = struct.unpack_from("<II", raw, pos)
        size, flags = word >> 4, word & 0xF
        payload_start = pos + 8
        payload_end = payload_start + size
        next_pos = payload_start + ((size + 3) & ~3)
        if flags != 2 or next_pos > len(raw):
            raise ValueError("unexpected animated-property wrapper record")
        records.append((tag, raw[payload_start:payload_end]))
        pos = next_pos
    return records

def decode_animated_property(name: str, raw_hex: str, expected_duration: float | None = None):
    raw = bytes.fromhex(raw_hex)
    records = parse_record_stream(raw)
    if len(records) != 4 or tuple(tag for tag, _ in records) != RECORD_TAGS:
        raise ValueError("unrecognized animated-property wrapper")
    if any(len(payload) != 4 for _, payload in records[:3]):
        raise ValueError("invalid animated-property header")
    count_flags = struct.unpack("<I", records[2][1])[0]
    count = count_flags & 0x7fffffff
    payload = records[3][1]
    if count < 1 or len(payload) % count:
        raise ValueError("keyframe count does not match payload length")
    stride = len(payload) // count
    if stride < 12 or (stride - 8) % 4:
        raise ValueError("invalid keyframe stride")
    components = (stride - 8) // 4
    expected = PROPERTY_COMPONENTS.get(name)
    if expected is not None and components != expected:
        raise ValueError(f"{name}: expected {expected} components, found {components}")
    frames = []
    for i in range(count):
        item = payload[i * stride:(i + 1) * stride]
        frame, span_frames = struct.unpack_from("<ii", item)
        values = struct.unpack_from("<" + "f" * components, item, 8)
        if not all(math.isfinite(x) for x in values):
            raise ValueError("non-finite keyframe value")
        frames.append({"frame": frame, "span_frames": span_frames,
                       "value": list(values)})
    if [x["frame"] for x in frames] != sorted(x["frame"] for x in frames):
        raise ValueError("keyframe frames are not monotonic")
    for current, following in zip(frames, frames[1:]):
        if current["frame"] + current["span_frames"] != following["frame"]:
            raise ValueError("keyframe span does not reach the next keyframe")
    terminal_frame = frames[-1]["frame"] + frames[-1]["span_frames"]
    if expected_duration is not None and not math.isclose(terminal_frame, expected_duration, abs_tol=1e-4):
        raise ValueError(f"final keyframe span ends at {terminal_frame}, expected {expected_duration}")
    return {
        "wrapper_type_id": records[0][1].hex(),
        "wrapper_auxiliary": struct.unpack("<I", records[1][1])[0],
        "count_flags": count_flags,
        "keyframe_count": count,
        "record_stride": stride,
        "value_components": components,
        "terminal_frame": terminal_frame,
        "keyframes": frames,
    }

def inspect(path: Path):
    scene = inspect_scene(path)
    animated = []
    for control in scene["controls"]:
        timeline_duration = control["transform_properties"].get("TimelineDuration")
        for name, value in control["transform_properties"].items():
            if not isinstance(value, dict) or "raw_hex" not in value:
                continue
            try:
                decoded = decode_animated_property(name, value["raw_hex"], timeline_duration)
            except ValueError:
                continue
            animated.append({
                "control_name": control["control_name"],
                "native_class": control["native_class"],
                "property": name,
                "node_offset": control["node_offset"],
                "timeline_duration": timeline_duration,
                **decoded,
            })
    return {"scene": path.name, "animated_property_count": len(animated),
            "animated_properties": animated}

def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("paths", nargs="+", type=Path)
    p.add_argument("--report", type=Path, required=True)
    p.add_argument("--json", type=Path, required=True)
    args = p.parse_args()
    files = []
    for path in args.paths:
        files.extend(sorted(path.rglob("*.m10")) if path.is_dir() else [path])
    results = [inspect(path) for path in files]
    args.json.parent.mkdir(parents=True, exist_ok=True)
    args.json.write_text(json.dumps(results, indent=2), encoding="utf-8")
    lines = [
        "# Original HTC M10 animated transform properties", "",
        "Decoded keyframe records embedded in animated transform properties. "
        "The second 32-bit word is interpreted as the span in frames. Every "
        "non-final span reaches the next keyframe. The final span is checked "
        "against TimelineDuration on the owning control when that value exists.", ""
    ]
    for scene in results:
        lines += [f'## {scene["scene"]}', "",
                  f'- Animated properties decoded: {scene["animated_property_count"]}', ""]
        for item in scene["animated_properties"]:
            keys = item["keyframes"]
            lines += [
                f'### {item["control_name"]} — {item["property"]}', "",
                f'- Native class: {item["native_class"]}; node: {item["node_offset"]}',
                f'- Keyframes: {item["keyframe_count"]}; stride: {item["record_stride"]} bytes; '
                f'value components: {item["value_components"]}',
                f'- Timeline duration: {item["timeline_duration"]}; keyframe spans (frames): {sorted(set(k["span_frames"] for k in keys))}; terminal frame: {item["terminal_frame"]}',
                f'- Frame range: {keys[0]["frame"]}–{keys[-1]["frame"]}',
                f'- First value: {keys[0]["value"]}',
                f'- Last value: {keys[-1]["value"]}', ""
            ]
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text("\n".join(lines), encoding="utf-8")
    print("scenes=%d animated_properties=%d" %
          (len(results), sum(x["animated_property_count"] for x in results)))

if __name__ == "__main__":
    main()
