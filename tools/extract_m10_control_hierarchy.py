#!/usr/bin/env python3
"""Extract original HTC M10 control names with their validated structural ancestry."""
from __future__ import annotations
import argparse
import json
import struct
from pathlib import Path

class DecodeError(ValueError):
    pass

def records(data: bytes, start: int, end: int, parent=None, out=None):
    if out is None:
        out = []
    pos = start
    while pos < end:
        if pos + 8 > end:
            raise DecodeError(f"truncated record header at 0x{pos:x}")
        word, tag = struct.unpack_from("<II", data, pos)
        size, flags = word >> 4, word & 0xF
        payload_start = pos + 8
        payload_end = payload_start + size
        next_pos = payload_start + ((size + 3) & ~3)
        if next_pos <= pos or next_pos > end:
            raise DecodeError(f"record at 0x{pos:x} exceeds parent")
        node = {"offset": pos, "payload_start": payload_start,
                "payload_end": payload_end, "next_offset": next_pos,
                "size": size, "flags": flags, "tag": tag,
                "parent": parent, "children": []}
        out.append(node)
        if flags == 1 and size >= 8:
            child_nodes = []
            try:
                records(data, payload_start, payload_end, node, child_nodes)
            except DecodeError:
                child_nodes = []
            if child_nodes:
                node["children"] = child_nodes
        pos = next_pos
    if pos != end:
        raise DecodeError("record sequence does not consume exact parent boundary")
    return out

def embedded_strings(data: bytes):
    found = []
    for offset in range(len(data) - 2):
        length = struct.unpack_from("<H", data, offset)[0]
        if not 1 <= length <= 300:
            continue
        end = offset + 2 + length * 2
        if end > len(data):
            continue
        try:
            value = data[offset + 2:end].decode("utf-16le")
        except UnicodeDecodeError:
            continue
        if value and all(32 <= ord(ch) <= 126 or ch in "\t\n\r" for ch in value):
            found.append((offset, value, end))
    chosen, last_end = [], -1
    for item in found:
        if item[0] >= last_end:
            chosen.append(item)
            last_end = item[2]
    return chosen

def flatten(nodes):
    for node in nodes:
        yield node
        yield from flatten(node["children"])

def nearest_node(nodes, start, end):
    containing = [node for node in flatten(nodes)
                  if node["offset"] <= start and end <= node["payload_end"]]
    return min(containing, key=lambda n: n["payload_end"] - n["offset"]) if containing else None

def ancestry(node):
    result = []
    while node is not None:
        result.append({"tag": "0x%08x" % node["tag"],
                       "flags": node["flags"], "size": node["size"],
                       "offset": "0x%x" % node["offset"]})
        node = node["parent"]
    return result

def inspect(path: Path):
    data = path.read_bytes()
    if len(data) < 16 or data[:4] != b"!01m":
        raise DecodeError(f"{path}: invalid M10 header")
    version, root_word, root_tag = struct.unpack_from("<III", data, 4)
    if version != 2 or (root_word >> 4) != len(data) - 16:
        raise DecodeError(f"{path}: unsupported version or invalid root length")
    tree = records(data, 16, len(data))
    strings = embedded_strings(data)
    controls = []
    for index, (offset, key, key_end) in enumerate(strings[:-1]):
        if key not in ("Control Name", "ControlTypeId"):
            continue
        next_offset, value, value_end = strings[index + 1]
        if next_offset != key_end:
            continue
        node = nearest_node(tree, offset, value_end)
        controls.append({"key": key, "value": value, "offset": offset,
                         "node_ancestry": ancestry(node)})
    names = [x["value"] for x in controls if x["key"] == "Control Name"]
    return {"file": path.name, "file_size": len(data),
            "root_tag": "0x%08x" % root_tag, "controls": controls,
            "control_names": names, "unique_control_names": sorted(set(names)),
            "control_count": len(names)}

def markdown(results):
    lines = [
        "# HTC original M10 control hierarchy", "",
        "Control names and ControlTypeId values are extracted from the original scene payloads. Each listed ancestry is a validated M10 record path; numeric tags are not assigned guessed semantic class names.", ""
    ]
    for result in results:
        lines += [f'## {result["file"]}', "",
                  f'- Bytes: {result["file_size"]}',
                  f'- Root tag: {result["root_tag"]}',
                  f'- Control Name entries: {result["control_count"]}',
                  f'- Unique control names: {len(result["unique_control_names"])}',
                  "", "| Control key | Value | Record ancestry (outer → inner) |",
                  "|---|---|---|"]
        for item in result["controls"]:
            path = " → ".join(
                f'{n["tag"]} (flag {n["flags"]}, {n["size"]} B)'
                for n in reversed(item["node_ancestry"]))
            lines.append(f'| {item["key"]} | {item["value"]} | {path} |')
        lines.append("")
    return "\n".join(lines)

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("path", type=Path)
    parser.add_argument("--json", type=Path)
    parser.add_argument("--report", type=Path)
    args = parser.parse_args()
    paths = sorted(args.path.rglob("*.m10")) if args.path.is_dir() else [args.path]
    if not paths:
        raise SystemExit("no .m10 files found")
    results = [inspect(path) for path in paths]
    report = markdown(results)
    print(report)
    if args.json:
        args.json.write_text(json.dumps(results, indent=2), encoding="utf-8")
    if args.report:
        args.report.write_text(report, encoding="utf-8")

if __name__ == "__main__":
    main()
