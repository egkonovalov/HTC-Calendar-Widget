#!/usr/bin/env python3
"""Decode HTC M10 property bags and map original control hierarchy."""
from __future__ import annotations
import argparse
import collections
import json
import struct
from pathlib import Path

PROPERTY_TAG = 0x7d51be77
FACTORY_NODE_TAG = 0x7c8d30e7
NATIVE_TYPE_NAMES = {
    "9bced7f9-c2a9-45ea-a279-26e419262303": "FxTextLabel",
    "1e7e16dc-e2f9-4187-a95c-cb51866c53d4": "FxButton",
    "8d3cc306-b12e-40eb-a3e7-5c9c72d37bbf": "FxDynamicImage",
    "f96b71bb-c565-49e7-acad-ed32b6bad46c": "FxSizeBasedListItem",
    "d6efa15d-b529-4539-b8e9-a01b2e4ab6c2": "FxSizeBasedListView",
    "986ec30e-afba-4d18-9b62-5dea9aab18b9": "FxTimeBasedListView",
    "e9a41938-aa62-46aa-ae31-8126c76d3279": "FxTimeBasedListItem",
    "2ea04a69-b2bf-4fe9-bf25-7c5244bcf664": "FxProgressBar",
    "04e4b2cc-3584-4a7a-8dca-e596542aec62": "FxHitbox",
    "8717b6db-0598-42e7-89c8-83eb97e3603d": "FxTimelineControl",
    "add8a1cd-7fc5-4e90-a40f-708e3dffdaa2": "ListItemAnimations",
    "dfe642e7-c66f-4170-bd36-cb5153e60a5f": "FxSceneContainer",
    "6e1188c0-8340-47d3-b6b9-2d4c059d1256": "FxCellSceneContainer",
}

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
                "payload_end": payload_end, "size": size,
                "flags": flags, "tag": tag, "parent": parent,
                "children": []}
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

def flatten(nodes):
    for node in nodes:
        yield node
        yield from flatten(node["children"])

def ancestry(node):
    result = []
    while node is not None:
        result.append({"tag": "0x%08x" % node["tag"],
                       "flags": node["flags"], "size": node["size"],
                       "offset": "0x%x" % node["offset"]})
        node = node["parent"]
    return list(reversed(result))

def format_guid(raw: bytes) -> str:
    value = raw[::-1].hex()
    return "%s-%s-%s-%s-%s" % (
        value[:8], value[8:12], value[12:16], value[16:20], value[20:32])

def decode_property_bag(payload: bytes):
    if len(payload) < 21:
        return None
    pair_count = int.from_bytes(payload[16:20], "big")
    if not 1 <= pair_count <= 64:
        return None
    pos = 21
    values = []
    for index in range(pair_count * 2):
        if pos + 2 > len(payload):
            return None
        char_count = struct.unpack_from("<H", payload, pos)[0]
        pos += 2
        if not 1 <= char_count <= 2048:
            return None
        byte_count = char_count * 2
        raw = payload[pos:pos + byte_count]
        # A small number of original HTC records omit the final UTF-16 high
        # zero byte at the payload boundary; preserve the length and normalize
        # only this final ASCII code unit for text extraction.
        if len(raw) == byte_count - 1 and index == pair_count * 2 - 1:
            raw += b"\x00"
        if len(raw) != byte_count:
            return None
        try:
            value = raw.decode("utf-16le").rstrip("\x00")
        except UnicodeDecodeError:
            return None
        if not value or not all(32 <= ord(ch) <= 126 or ch in "\t\n\r" for ch in value):
            return None
        values.append(value)
        pos += byte_count
    pairs = list(zip(values[::2], values[1::2]))
    if len({key for key, _ in pairs}) != len(pairs):
        return None
    guid = format_guid(payload[:16])
    return {"guid": guid, "native_class": NATIVE_TYPE_NAMES.get(guid.lower(), "unmapped"),
            "pair_count": pair_count, "properties": dict(pairs),
            "property_keys": [key for key, _ in pairs]}

def inspect(path: Path):
    data = path.read_bytes()
    if len(data) < 16 or data[:4] != b"!01m":
        raise DecodeError(f"{path}: invalid M10 header")
    version, root_word, root_tag = struct.unpack_from("<III", data, 4)
    if version != 2 or (root_word >> 4) != len(data) - 16:
        raise DecodeError(f"{path}: unsupported version or invalid root length")
    tree = records(data, 16, len(data))
    property_bags = []
    factory_type_ids = []
    all_nodes = list(flatten(tree))
    for node in all_nodes:
        if node["tag"] == FACTORY_NODE_TAG:
            child = next((x for x in node["children"]
                          if x["tag"] == FACTORY_NODE_TAG and x["flags"] == 2 and x["size"] == 4), None)
            if child is not None:
                type_id = struct.unpack_from("<I", data, child["payload_start"])[0]
                factory_type_ids.append({"type_id": "0x%08x" % type_id,
                                         "node_offset": "0x%x" % node["offset"],
                                         "node_size": node["size"],
                                         "ancestry": ancestry(node)})
    for node in all_nodes:
        if node["tag"] != PROPERTY_TAG or node["flags"] != 2:
            continue
        decoded = decode_property_bag(
            data[node["payload_start"]:node["payload_end"]])
        if decoded is None:
            raise DecodeError(f'{path}: unrecognized property bag at 0x{node["offset"]:x}')
        decoded["offset"] = "0x%x" % node["offset"]
        decoded["node_ancestry"] = ancestry(node)
        property_bags.append(decoded)
    controls = [item for item in property_bags
                if "Control Name" in item["properties"]]
    names = [item["properties"]["Control Name"] for item in controls]
    groups = {}
    for guid in sorted({item["guid"] for item in property_bags}):
        group = [item for item in property_bags if item["guid"] == guid]
        sample = group[0]["properties"]
        groups[guid] = {
            "native_class": group[0]["native_class"],
            "occurrences": len(group),
            "control_names": [x["properties"].get("Control Name", "") for x in group],
            "property_keys": list(sample.keys()),
            "sample_properties": sample,
        }
    return {
        "file": path.name, "file_size": len(data),
        "root_tag": "0x%08x" % root_tag,
        "property_bag_count": len(property_bags),
        "factory_type_ids": factory_type_ids,
        "control_count": len(controls),
        "unique_control_names": sorted(set(names)),
        "controls": controls, "property_type_groups": groups,
    }

def markdown(results):
    lines = [
        "# HTC original M10 control hierarchy and property bags", "",
        "The parser validates each M10 record boundary and decodes the property-bag records tagged 0x7d51be77. Each property bag contains a 16-byte type GUID, a big-endian pair count, and UTF-16LE key/value strings with little-endian character counts. One-byte final UTF-16 truncations in the supplied originals are normalized only for text display; raw scene binaries remain unchanged.", "",
        "Type GUIDs are preserved exactly as stored in the payload (byte order normalized to standard GUID text). They are not assigned guessed HTC class names.", ""
    ]
    for result in results:
        lines += [
            f'## {result["file"]}', "",
            f'- Bytes: {result["file_size"]}',
            f'- Root tag: {result["root_tag"]}',
            f'- Decoded property bags: {result["property_bag_count"]}',
            f'- Named controls: {result["control_count"]}',
            f'- Unique control names: {len(result["unique_control_names"])}',
            f'- Factory type IDs: {", ".join(sorted({x["type_id"] for x in result["factory_type_ids"]})) or "none"}',
            "",
            "| Native class | Property type GUID | Instances | Property keys |",
            "|---|---|---:|---|",
        ]
        for guid, group in result["property_type_groups"].items():
            lines.append(f'| {group["native_class"]} | {guid} | {group["occurrences"]} | {", ".join(group["property_keys"])} |')
        lines += ["", "### Named control instances", "",
                  "| Control name | Native class | Type GUID | Record ancestry |",
                  "|---|---|---|---|"]
        for item in result["controls"]:
            name = item["properties"].get("Control Name", "")
            path = " → ".join(
                f'{n["tag"]} (flag {n["flags"]}, {n["size"]} B)'
                for n in item["node_ancestry"])
            lines.append(f'| {name} | {item["native_class"]} | {item["guid"]} | {path} |')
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
