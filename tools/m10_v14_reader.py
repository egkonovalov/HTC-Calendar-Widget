#!/usr/bin/env python3
"""Strict reader for HTC Fusion M10 version 14 record trees.

The v14 stream stores each record as: uint32 tag, uint32 packed(size << 4 | flags),
then payload and 4-byte alignment padding. Flag 1 records with payloads >= 8 bytes
contain a nested record stream. The last four file bytes are a trailer outside
the root record stream. This grammar is validated by exact recursive boundaries.
"""
from __future__ import annotations

import argparse
import collections
import json
import struct
from pathlib import Path
from typing import Any

MAGIC = b"!01m"
VERSION = 14
STRING_MARKER = 0x0E4A4722
TRAILER_BYTES = 4


class DecodeError(ValueError):
    pass


def decode_string_payload(payload: bytes) -> str | None:
    if len(payload) < 4:
        return None
    marker = struct.unpack_from("<I", payload, 0)[0]
    if marker != STRING_MARKER:
        return None
    raw = payload[4:]
    if len(raw) % 2:
        return None
    try:
        value = raw.decode("utf-16le").rstrip("\x00")
    except UnicodeDecodeError:
        return None
    if not value or "\ufffd" in value:
        return None
    if not all(ch.isprintable() or ch in "\t\r\n" for ch in value):
        return None
    return value


def parse_region(data: bytes, start: int, end: int, depth: int = 0) -> list[dict[str, Any]]:
    if depth > 64:
        raise DecodeError(f"nesting exceeds 64 levels at 0x{start:x}")
    nodes: list[dict[str, Any]] = []
    pos = start
    while pos < end:
        if pos + 8 > end:
            raise DecodeError(f"truncated record header at 0x{pos:x} (region ends 0x{end:x})")
        tag, packed = struct.unpack_from("<II", data, pos)
        size, flags = packed >> 4, packed & 0xF
        payload_start = pos + 8
        payload_end = payload_start + size
        next_pos = payload_start + ((size + 3) & ~3)
        if next_pos <= pos or payload_end > end or next_pos > end:
            raise DecodeError(
                f"record at 0x{pos:x} (tag 0x{tag:08x}, packed 0x{packed:08x}) "
                f"exceeds region ending 0x{end:x}"
            )
        payload = data[payload_start:payload_end]
        node: dict[str, Any] = {
            "offset": pos,
            "tag": tag,
            "packed": packed,
            "size": size,
            "flags": flags,
            "payload_start": payload_start,
            "payload_end": payload_end,
            "next": next_pos,
            "children": [],
        }
        text_value = decode_string_payload(payload) if flags == 2 else None
        if text_value is not None:
            node["text"] = text_value
        if flags == 1 and size >= 8:
            node["children"] = parse_region(data, payload_start, payload_end, depth + 1)
            node["container_validated"] = True
        nodes.append(node)
        pos = next_pos
    if pos != end:
        raise DecodeError(f"record stream ended at 0x{pos:x}, expected 0x{end:x}")
    return nodes


def flatten(nodes: list[dict[str, Any]], depth: int = 0):
    for node in nodes:
        yield node, depth
        yield from flatten(node["children"], depth + 1)


def inspect(path: Path) -> dict[str, Any]:
    data = path.read_bytes()
    if len(data) < 20 or data[:4] != MAGIC:
        raise DecodeError(f"{path}: invalid or truncated M10 header")
    version, header_word_8, header_word_12 = struct.unpack_from("<III", data, 4)
    if version != VERSION:
        raise DecodeError(f"{path}: expected M10 v{VERSION}, got v{version}")
    if header_word_8 != 1:
        raise DecodeError(f"{path}: unexpected header word @0x08: 0x{header_word_8:08x}")

    # The v14 record stream consistently ends four bytes before EOF in all
    # 175 original scenes checked from Widgets+HTC.zip. Preserve the trailer.
    trailer = data[-TRAILER_BYTES:]
    tree_end = len(data) - TRAILER_BYTES
    tree = parse_region(data, 16, tree_end)
    flat = list(flatten(tree))
    nodes = [node for node, _ in flat]
    strings = [
        {
            "offset": f"0x{node['offset']:x}",
            "tag": f"0x{node['tag']:08x}",
            "value": node["text"],
        }
        for node in nodes if "text" in node
    ]
    tag_counts = collections.Counter(node["tag"] for node in nodes)
    depth_counts = collections.Counter(depth for _, depth in flat)
    return {
        "file": path.name,
        "file_size": len(data),
        "version": version,
        "header_word_8": header_word_8,
        "header_word_12": header_word_12,
        "header_word_12_matches_size_formula": header_word_12 == len(data) * 16 - 319,
        "header_hex": data[:16].hex(),
        "tree_start": 16,
        "tree_end": tree_end,
        "trailer_hex": trailer.hex(),
        "record_count": len(nodes),
        "container_count": sum(bool(node["children"]) for node in nodes),
        "leaf_count": sum(not node["children"] for node in nodes),
        "max_depth": max(depth_counts, default=0),
        "depth_counts": {str(k): v for k, v in sorted(depth_counts.items())},
        "tag_counts": {f"0x{k:08x}": v for k, v in tag_counts.most_common()},
        "strings": strings,
        "tree": tree,
    }


def report(results: list[dict[str, Any]]) -> str:
    lines = [
        "# HTC Fusion M10 v14 — decoded record hierarchy",
        "",
        "The v14 reader uses the observed tag-first record layout: 32-bit tag, "
        "32-bit packed size/flags, payload, then 4-byte alignment. Flag-1 records "
        "with payloads of at least 8 bytes are recursively decoded as child "
        "record streams. Every nested stream must consume its parent payload "
        "exactly; a boundary mismatch aborts the decode.",
        "",
        "The four-byte trailer is preserved separately and is not interpreted. "
        "Tag values remain numeric identifiers; no undocumented class/property "
        "names are guessed. UTF-16LE values are extracted only when their payload "
        "begins with marker 0x0e4a4722.",
        "",
        "| Scene | Bytes | Records | Containers | Max depth | Strings | Trailer |",
        "|---|---:|---:|---:|---:|---:|---|",
    ]
    for item in results:
        lines.append(
            f'| {item["file"]} | {item["file_size"]} | {item["record_count"]} | '
            f'{item["container_count"]} | {item["max_depth"]} | '
            f'{len(item["strings"])} | `{item["trailer_hex"]}` |'
        )
    for item in results:
        lines += [
            "",
            f'## {item["file"]}',
            "",
            f'- Header: `{item["header_hex"]}`',
            f'- Header word @0x0c: `0x{item["header_word_12"]:08x}` '
            f'(matches file-size relation: {item["header_word_12_matches_size_formula"]})',
            f'- Validated tree byte range: `0x{item["tree_start"]:x}–0x{item["tree_end"]:x}`',
            f'- Records: {item["record_count"]}; containers: {item["container_count"]}; '
            f'leaves: {item["leaf_count"]}; max depth: {item["max_depth"]}',
            "",
            "### Root records",
            "",
            "| Offset | Tag | Size | Flags | Children |",
            "|---:|---:|---:|---:|---:|",
        ]
        for node in item["tree"]:
            lines.append(
                f'| 0x{node["offset"]:x} | 0x{node["tag"]:08x} | '
                f'{node["size"]} | {node["flags"]} | {len(node["children"])} |'
            )
        lines += ["", "### Extracted UTF-16LE strings", "",
                  "| Offset | Record tag | Stored value |",
                  "|---:|---:|---|"]
        for entry in item["strings"]:
            value = entry["value"].replace("|", "\\|").replace("\n", " ")
            lines.append(f'| {entry["offset"]} | {entry["tag"]} | {value} |')
        lines += ["", "### Most frequent record tags", "",
                  "| Tag | Count |", "|---:|---:|"]
        for tag, count in list(item["tag_counts"].items())[:30]:
            lines.append(f"| {tag} | {count} |")
    return "\n".join(lines) + "\n"


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("paths", nargs="+", type=Path)
    parser.add_argument("--json", type=Path)
    parser.add_argument("--report", type=Path)
    args = parser.parse_args()
    paths: list[Path] = []
    for path in args.paths:
        paths.extend(sorted(path.rglob("*.m10")) if path.is_dir() else [path])
    if not paths:
        raise SystemExit("no M10 files supplied")
    results = [inspect(path) for path in paths]
    rendered = report(results)
    print(rendered)
    if args.json:
        args.json.parent.mkdir(parents=True, exist_ok=True)
        args.json.write_text(json.dumps(results, indent=2, ensure_ascii=False), encoding="utf-8")
    if args.report:
        args.report.parent.mkdir(parents=True, exist_ok=True)
        args.report.write_text(rendered, encoding="utf-8")


if __name__ == "__main__":
    main()
