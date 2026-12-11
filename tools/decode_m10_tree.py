#!/usr/bin/env python3
"""Decode the confirmed outer M10 node-record tree without guessing value types."""
from __future__ import annotations
import argparse
import json
import struct
from collections import Counter
from pathlib import Path

MAGIC = b"!01m"
SUPPORTED_VERSION = 2
HEADER_SIZE = 8
NODE_HEADER_SIZE = 8
MAX_DEPTH = 64
MAX_NODES = 1_000_000

class M10Error(ValueError):
    pass

def u32(data: bytes, offset: int) -> int:
    if offset < 0 or offset + 4 > len(data):
        raise M10Error(f"truncated uint32 at 0x{offset:x}")
    return struct.unpack_from("<I", data, offset)[0]

def parse_records(data: bytes, start: int, end: int, depth: int = 0,
                  budget: list[int] | None = None) -> list[dict]:
    if budget is None:
        budget = [0]
    if depth > MAX_DEPTH:
        raise M10Error("maximum nesting depth exceeded")
    if start < 0 or end < start or end > len(data):
        raise M10Error("record range outside file")
    records = []
    pos = start
    while pos < end:
        if pos + NODE_HEADER_SIZE > end:
            raise M10Error(f"truncated node header at 0x{pos:x}")
        size_flags = u32(data, pos)
        tag = u32(data, pos + 4)
        payload_size = size_flags >> 4
        flags = size_flags & 0xF
        padded_size = (payload_size + 3) & ~3
        payload_start = pos + NODE_HEADER_SIZE
        next_pos = payload_start + padded_size
        if next_pos <= pos or next_pos > end:
            raise M10Error(f"node at 0x{pos:x} exceeds parent boundary")
        budget[0] += 1
        if budget[0] > MAX_NODES:
            raise M10Error("maximum node count exceeded")
        node = {
            "offset": pos,
            "size": payload_size,
            "flags": flags,
            "tag": tag,
            "payload_offset": payload_start,
            "payload_hex": data[payload_start:payload_start + payload_size].hex(),
        }
        if flags == 1 and payload_size >= NODE_HEADER_SIZE:
            trial_budget = [0]
            try:
                children = parse_records(data, payload_start,
                                         payload_start + payload_size,
                                         depth + 1, trial_budget)
            except M10Error:
                children = None
            if children:
                budget[0] += trial_budget[0]
                node["children"] = children
        records.append(node)
        pos = next_pos
    if pos != end:
        raise M10Error("node sequence does not end at parent boundary")
    return records

def decode_file(path: Path) -> dict:
    data = path.read_bytes()
    if len(data) < 16:
        raise M10Error("file shorter than 16-byte M10 header")
    if data[:4] != MAGIC:
        raise M10Error("invalid M10 magic")
    version = u32(data, 4)
    if version != SUPPORTED_VERSION:
        raise M10Error(f"unsupported M10 version {version}")
    root_word = u32(data, 8)
    root_size = root_word >> 4
    root_flags = root_word & 0xF
    root_tag = u32(data, 12)
    root_start = HEADER_SIZE + NODE_HEADER_SIZE
    root_end = root_start + root_size
    if root_end != len(data):
        raise M10Error(f"root payload boundary 0x{root_end:x} != file size 0x{len(data):x}")
    budget = [0]
    children = parse_records(data, root_start, root_end, budget=budget)
    return {
        "file": path.name,
        "file_size": len(data),
        "version": version,
        "root": {
            "offset": HEADER_SIZE,
            "size": root_size,
            "flags": root_flags,
            "tag": root_tag,
            "payload_offset": root_start,
            "children": children,
        },
        "node_count": budget[0],
    }

def flatten(nodes: list[dict]):
    for node in nodes:
        yield node
        yield from flatten(node.get("children", []))

def render_report(results: list[dict]) -> str:
    lines = [
        "# M10 scene tree decode",
        "",
        "The outer header, root boundary, record size/alignment and structural child sequences were validated against the supplied HTC qHD scenes. Tag IDs and payload values are preserved as raw data; this report does not assign semantic names or decode texture codecs.",
        "",
        "| Scene | Bytes | Root tag | Structural records | Flags 1 / 2 / other |",
        "|---|---:|---:|---:|---:|",
    ]
    for result in results:
        nodes = list(flatten(result["root"]["children"]))
        counts = Counter(n["flags"] for n in nodes)
        other = sum(v for k, v in counts.items() if k not in (1, 2))
        lines.append(
            f'| {result["file"]} | {result["file_size"]} | 0x{result["root"]["tag"]:08x} | {len(nodes)} | {counts[1]} / {counts[2]} / {other} |'
        )
    lines += ["", "## Root child records", ""]
    for result in results:
        lines += [f'### {result["file"]}', "", "| Offset | Payload bytes | Flags | Tag ID | Children |",
                  "|---:|---:|---:|---:|---:|"]
        for node in result["root"]["children"]:
            lines.append(
                f'| 0x{node["offset"]:x} | {node["size"]} | {node["flags"]} | 0x{node["tag"]:08x} | {len(node.get("children", []))} |'
            )
        lines.append("")
    return "\n".join(lines)

def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("path", type=Path)
    parser.add_argument("--json", type=Path, help="write full decoded tree JSON")
    parser.add_argument("--report", type=Path, help="write Markdown report")
    args = parser.parse_args()
    paths = sorted(args.path.rglob("*.m10")) if args.path.is_dir() else [args.path]
    if not paths:
        raise SystemExit("no .m10 files found")
    results = [decode_file(path) for path in paths]
    report = render_report(results)
    print(report)
    if args.json:
        args.json.write_text(json.dumps(results, indent=2), encoding="utf-8")
    if args.report:
        args.report.write_text(report, encoding="utf-8")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
