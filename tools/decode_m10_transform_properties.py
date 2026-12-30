#!/usr/bin/env python3
"""Decode original HTC M10 node transforms using verified DJB2 property IDs."""
from __future__ import annotations
import argparse
import json
import math
import re
import struct
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from tools.extract_m10_control_hierarchy import (
    PROPERTY_TAG, records, flatten, decode_property_bag
)

PROPERTY_NAMES = [
    "Name", "Enabled", "InFrame", "Duration", "Layer", "LayerParent",
    "Position", "Rotation", "Scale", "Opacity", "Visible", "Pivot",
    "PivotPosition", "PivotRotation", "PivotScale", "TwoDimension",
    "Highlight", "Ortho", "HorizontalFOV", "VerticalFOV", "NearClip",
    "FarClip", "Viewport", "Ambient", "Diffuse", "Specular", "SpotCutoff",
    "SpotExponent", "Direction", "ConstantAttenuation", "LinearAttenuation",
    "QuadraticAttenuation", "Mode", "Type", "Keyframes", "MaskVertices",
    "MaskNormals", "MaskPlanes", "Magnitude", "BlurAmount", "Vertices",
    "TextureCoords", "WireframeColor", "MaterialName", "Volume", "SoundClipID",
    "Size", "HorzAlignment", "VertAlignment", "FontID", "LineHeight",
    "Ellipsis", "FadingDirection", "FadingEdgeStrength", "Multiline",
    "Shadow", "ShadowDirection", "ShadowDistance", "ShadowColor",
    "ShadowOpacity", "StyleID", "LabelHeightMode", "MaxLineCount",
    "LineHeightMode", "EnableBackGround", "TimelineInFrame",
    "TimelineDuration", "PlaybackSpeed", "PlaybackMode", "FramesPerSecond",
    "PlaybackState", "Dimensions", "Markers", "DepthTest", "DepthSort",
    "DepthSortLevel", "Frozen", "String", "StringID", "Color",
]
IMAGE_STRING_RE = re.compile(rb"(?:[\x20-\x7e]\x00){3,}")
IMAGE_EXTENSIONS = (".png", ".jpg", ".jpeg", ".bmp", ".webp")

PROPERTY_ID_NAMES = {}

def property_id(name: str) -> int:
    value = 5381
    for byte in name.encode("ascii"):
        value = ((value << 5) + value + byte) & 0xffffffff
    return value & 0x7fffffff

for name in PROPERTY_NAMES:
    PROPERTY_ID_NAMES[property_id(name)] = name

FLOAT_SCALARS = {
    "InFrame", "Duration", "Opacity", "HorizontalFOV", "VerticalFOV",
    "NearClip", "FarClip", "SpotCutoff", "SpotExponent",
    "ConstantAttenuation", "LinearAttenuation", "QuadraticAttenuation",
    "LineHeight", "FadingEdgeStrength", "ShadowDistance", "ShadowOpacity",
    "Volume", "Magnitude", "BlurAmount", "TimelineInFrame", "TimelineDuration",
    "PlaybackSpeed", "FramesPerSecond",
}
INT_SCALARS = {"Layer", "LayerParent"}
BOOL_SCALARS = {"Enabled", "Visible", "Pivot", "TwoDimension", "Ellipsis", "Multiline", "Shadow", "EnableBackGround", "DepthTest", "DepthSort", "Frozen", "Ortho"}
VEC3 = {"Position", "Scale", "PivotPosition", "PivotScale", "Direction"}
VEC4 = {"Rotation", "PivotRotation", "Highlight", "Viewport", "ShadowColor", "WireframeColor", "Ambient", "Diffuse", "Specular", "Color"}
VEC2 = {"Size", "ShadowDirection"}
INT_PROPERTIES = {"HorzAlignment", "VertAlignment", "FontID", "FadingDirection", "StyleID", "LabelHeightMode", "MaxLineCount", "LineHeightMode", "PlaybackMode", "PlaybackState", "DepthSortLevel", "SoundClipID", "Mode", "Type", "StringID"}

def decode_markers(raw: bytes):
    if len(raw) < 4:
        return {"raw_hex": raw.hex(), "size": len(raw)}
    count = struct.unpack_from("<I", raw, 0)[0]
    if count > 256:
        return {"raw_hex": raw.hex(), "size": len(raw)}
    pos = 4
    markers = []
    for _ in range(count):
        if pos + 12 > len(raw):
            return {"raw_hex": raw.hex(), "size": len(raw)}
        frame, marker_type, char_count = struct.unpack_from("<III", raw, pos)
        pos += 12
        byte_count = char_count * 2
        if char_count > 256 or pos + byte_count > len(raw):
            return {"raw_hex": raw.hex(), "size": len(raw)}
        try:
            name = raw[pos:pos + byte_count].decode("utf-16le")
        except UnicodeDecodeError:
            return {"raw_hex": raw.hex(), "size": len(raw)}
        pos += byte_count
        markers.append({"frame": frame, "type": marker_type, "name": name})
    if pos != len(raw):
        return {"raw_hex": raw.hex(), "size": len(raw)}
    return markers

def decode_m10_v2_animation_track(name: str | None, raw: bytes):
    """Decode the verified M10 v2 dense and sparse transform-track layouts.

    The 44-byte typed header is followed either by dense value-only samples
    (frame index is the sample index), or sparse records containing frame,
    frame-delta and the typed value. All 1,032 raw weather-scene transform tracks audited so far
    match one of these layouts and their sparse frame deltas are internally
    consistent.
    """
    components={"Position":3,"Scale":3,"Rotation":4,"Opacity":1}.get(name)
    if components is None or len(raw)<44:
        return None
    signature={
        0:bytes.fromhex("42000000"),
        4:bytes.fromhex("e7308d7c"),
        8:bytes.fromhex("e7299450"),
        12:bytes.fromhex("42000000"),
        16:bytes.fromhex("1e23a82d"),
        20:bytes.fromhex("00000000"),
        24:bytes.fromhex("42000000"),
        28:bytes.fromhex("c0618c7c"),
        40:bytes.fromhex("3a671963"),
    }
    if any(raw[offset:offset+4]!=value for offset,value in signature.items()):
        return None
    count_word=struct.unpack_from("<I",raw,32)[0]
    sparse=bool(count_word&0x80000000)
    count=count_word&0x7fffffff
    if count<1 or count>10000:
        return None
    component_bytes=components*4
    body=raw[44:]
    dense_size=count*component_bytes
    sparse_size=count*(8+component_bytes)
    if not sparse and len(body)==dense_size:
        mode="dense"
    elif sparse and len(body)==sparse_size:
        mode="sparse"
    else:
        return None
    samples=[]
    previous=-1
    for index in range(count):
        if mode=="dense":
            frame=index
            offset=index*component_bytes
            values=struct.unpack_from("<"+"f"*components,body,offset)
            delta=1
        else:
            offset=index*(8+component_bytes)
            frame,delta=struct.unpack_from("<II",body,offset)
            values=struct.unpack_from("<"+"f"*components,body,offset+8)
        if frame<=previous or not all(math.isfinite(value) for value in values):
            return None
        previous=frame
        if mode=="sparse" and index>0:
            expected=frame-samples[-1]["frame"]
            if samples[-1]["frame_delta_to_next"]!=expected:
                return None
        samples.append({
            "frame":frame,
            "frame_delta_to_next":delta,
            "value":float(values[0]) if components==1 else list(values),
        })
    last=samples[-1]
    terminal={"frame":last["frame"]+(last["frame_delta_to_next"] if mode=="sparse" else 1),
              "sampling_mode":mode}
    if mode=="sparse":
        terminal["terminal_word"]=last["frame_delta_to_next"]
    return {
        "kind":"scalar" if components==1 else "vector3" if components==3 else "quaternion",
        "samples":samples,
        "sampling_mode":mode,
        "header_hex":raw[:44].hex(),
        "wrapper_word":struct.unpack_from("<I",raw,36)[0],
        "terminal":terminal,
    }

def decode_mask_vector_list(name: str, raw: bytes):
    """Decode a well-formed simple mask List<Vector3>; nested MaskVertices is excluded."""
    if name not in {"MaskNormals", "MaskPlanes"} or len(raw) < 8:
        return None
    # Normals and planes are simple List<Vector3> properties. MaskVertices
    # is List<List<Vector3>> (one inner list per keyframe) and must never be
    # accepted by this flat-list decoder.
    if raw[:4] != bytes.fromhex("22474a0e"):
        return None
    record_word, record_tag = struct.unpack_from("<II", raw, 4)
    payload_size, flags = record_word >> 4, record_word & 0x0f
    if flags != 2 or record_tag != 0x7c989e34:
        return None
    if payload_size == 0 or payload_size % 12 != 0 or len(raw) != 12 + payload_size:
        return None
    values = struct.unpack("<" + "f" * (payload_size // 4), raw[12:])
    if not all(math.isfinite(value) for value in values):
        return None
    vectors = [list(values[index:index + 3]) for index in range(0, len(values), 3)]
    return {
        "raw_hex": raw.hex(),
        "size": len(raw),
        "record_tag": "0x%08x" % record_tag,
        "vector_count": len(vectors),
        "decoded_vectors": vectors,
    }

def decode_value(name: str | None, raw: bytes):
    mask_vectors = decode_mask_vector_list(name, raw) if name else None
    if mask_vectors is not None:
        return mask_vectors
    animated=decode_m10_v2_animation_track(name,raw)
    if animated is not None:
        return {"decoded_track":animated}
    if name == "Vertices" and len(raw) == 80:
        # M10 v2 dynamic-image quads store four vertices as XYZUV (five float32 values each).
        values = struct.unpack("<20f", raw)
        if all(math.isfinite(value) for value in values):
            return [list(values[index:index + 5]) for index in range(0, 20, 5)]
        return {"raw_hex": raw.hex(), "size": len(raw)}
    if name == "Keyframes":
        # Codec not confirmed: retain exact payload bytes.
        return {"raw_hex": raw.hex(), "size": len(raw)}
    if name == "Markers":
        return decode_markers(raw)
    if name in ("Name", "String"):
        try:
            return raw.decode("utf-16le").rstrip("\x00") if raw else ""
        except UnicodeDecodeError:
            return {"raw_hex": raw.hex()}
    if name in BOOL_SCALARS and len(raw) == 1:
        return bool(raw[0])
    if name in BOOL_SCALARS and len(raw) == 4:
        return bool(struct.unpack("<I", raw)[0])
    if name in INT_SCALARS and len(raw) == 4:
        return struct.unpack("<i", raw)[0]
    if name in INT_PROPERTIES and len(raw) == 4:
        return struct.unpack("<i", raw)[0]
    if name in FLOAT_SCALARS and len(raw) == 4:
        value = struct.unpack("<f", raw)[0]
        return value if math.isfinite(value) else str(value)
    if name in VEC2 and len(raw) == 8:
        return list(struct.unpack("<2f", raw))
    if name == "Dimensions" and len(raw) in (8, 12):
        # HTC stores Dimensions as unsigned integer scene units, not IEEE-754 floats.
        return list(struct.unpack("<" + ("2I" if len(raw) == 8 else "3I"), raw))
    if name in VEC3 and len(raw) == 12:
        return list(struct.unpack("<3f", raw))
    if name in VEC4 and len(raw) == 16:
        return list(struct.unpack("<4f", raw))
    if name == "Mode" and len(raw) == 4:
        return struct.unpack("<I", raw)[0]
    if name == "Type" and len(raw) == 4:
        return struct.unpack("<I", raw)[0]
    if len(raw) >= 2 and len(raw) % 2 == 0:
        try:
            value = raw.decode("utf-16le").rstrip("\x00")
            if value and all(32 <= ord(ch) <= 126 or ch in "\t\n\r" for ch in value):
                return value
        except UnicodeDecodeError:
            pass
    return {"raw_hex": raw.hex(), "size": len(raw)}

def read_property_entries(data: bytes, parent: dict):
    values = {}
    unknown = []
    for node in parent["children"]:
        if node["tag"] != 0x22c58b2a or node["flags"] != 1:
            continue
        children = node["children"]
        id_node = next((x for x in children
                        if x["tag"] == 0x7c898026 and x["flags"] == 2 and x["size"] == 4), None)
        # Complex values can be container records or use a non-scalar tag.
        # Keep their raw payload rather than silently dropping the property.
        value_node = next((x for x in children
                           if x is not id_node and x["tag"] == 0x0e4a4722), None)
        if value_node is None:
            value_node = next((x for x in children if x is not id_node), None)
        if id_node is None or value_node is None:
            continue
        pid = struct.unpack_from("<I", data, id_node["payload_start"])[0]
        raw = data[value_node["payload_start"]:value_node["payload_end"]]
        name = PROPERTY_ID_NAMES.get(pid)
        decoded = decode_value(name, raw)
        if name in {"MaskVertices", "MaskNormals", "MaskPlanes"} and isinstance(decoded, dict):
            decoded["value_node_size"] = value_node["size"]
            decoded["value_flags"] = value_node["flags"]
            decoded["value_child_count"] = len(value_node["children"])
            decoded["value_children"] = [
                {"tag": "0x%08x" % child["tag"], "flags": child["flags"],
                 "size": child["size"], "offset": "0x%x" % child["offset"],
                 "child_count": len(child["children"])}
                for child in value_node["children"]
            ]
        entry = {"property_id": "0x%08x" % pid,
                 "name": name or "unknown",
                 "value": decoded,
                 "raw_size": len(raw),
                 "value_tag": "0x%08x" % value_node["tag"],
                 "value_flags": value_node["flags"],
                 "value_child_count": len(value_node["children"])}
        if name is None:
            unknown.append(entry)
        else:
            values[name] = decoded
    return values, unknown

def inspect_scene(path: Path):
    data = path.read_bytes()
    if len(data) < 16 or data[:4] != b"!01m":
        raise ValueError(f"{path}: invalid M10 header")
    version, root_word, root_tag = struct.unpack_from("<III", data, 4)
    if version != 2 or (root_word >> 4) != len(data) - 16:
        raise ValueError(f"{path}: invalid M10 version or root boundary")
    tree = records(data, 16, len(data))
    all_nodes = list(flatten(tree))
    controls = []
    unknown_ids = {}
    control_nodes = []
    for parent in all_nodes:
        bags = [node for node in parent["children"]
                if node["tag"] == PROPERTY_TAG and node["flags"] == 2]
        if not bags:
            continue
        for bag_node in bags:
            bag = decode_property_bag(
                data[bag_node["payload_start"]:bag_node["payload_end"]])
            if bag is None:
                continue
            known, unknown = read_property_entries(data, parent)
            for item in unknown:
                unknown_ids[item["property_id"]] = unknown_ids.get(item["property_id"], 0) + 1
            control = {
                "control_name": bag["properties"].get("Control Name", ""),
                "native_class": bag["native_class"],
                "guid": bag["guid"],
                "node_offset": "0x%x" % parent["offset"],
                "node_tag": "0x%08x" % parent["tag"],
                "scene_properties": bag["properties"],
                "transform_properties": known,
                "unknown_properties": unknown,
                "parent_control_name": None,
                "cell_owner_name": None,
                "cell_effective_position": None,
            }
            controls.append(control)
            control_nodes.append((parent, control))
    by_node_offset = {node["offset"]: control for node, control in control_nodes}
    image_references = []
    for match in IMAGE_STRING_RE.finditer(data):
        try:
            image_name = match.group().decode("utf-16le").rstrip("\x00").strip()
        except UnicodeDecodeError:
            continue
        if not image_name.lower().endswith(IMAGE_EXTENSIONS) or "/" in image_name or "\\" in image_name:
            continue
        containing = [node for node in all_nodes
                      if node["payload_start"] <= match.start() < node["payload_end"]]
        node = min(containing, key=lambda item: item["size"]) if containing else None
        owner = None
        while node is not None:
            owner = by_node_offset.get(node["offset"])
            if owner is not None:
                break
            node = node["parent"]
        image_references.append({
            "name": image_name,
            "offset": "0x%x" % match.start(),
            "owner_node_offset": owner["node_offset"] if owner else None,
            "control_name": owner["control_name"] if owner else None,
            "native_class": owner["native_class"] if owner else None,
            "cell_owner_name": owner["cell_owner_name"] if owner else None,
        })
    for node, control in control_nodes:
        ancestor = node["parent"]
        while ancestor is not None:
            owner = by_node_offset.get(ancestor["offset"])
            if owner is not None:
                if control["parent_control_name"] is None:
                    control["parent_control_name"] = owner["control_name"]
                if owner["control_name"].startswith("Calendar_Item_"):
                    control["cell_owner_name"] = owner["control_name"]
                    break
            ancestor = ancestor["parent"]

    cells = [item for item in controls
             if item["control_name"].startswith("Calendar_Item_")]
    anchor_control = next((item for item in cells
                           if item["control_name"] == "Calendar_Item_01"),
                          cells[0] if cells else None)
    anchor = (anchor_control or {}).get("transform_properties", {}).get("Position")
    cells_by_name = {item["control_name"]: item for item in cells}
    if anchor is not None:
        for control in controls:
            owner_name = control["cell_owner_name"] or ""
            if not owner_name.startswith("Calendar_Item_"):
                continue
            owner = cells_by_name.get(owner_name)
            local = control["transform_properties"].get("Position")
            owner_position = (owner or {}).get("transform_properties", {}).get("Position")
            if local is None or owner_position is None:
                continue
            control["cell_effective_position"] = [
                owner_position[i] + local[i] - anchor[i] for i in range(3)
            ]
    for reference in image_references:
        offset = reference["owner_node_offset"]
        owner = by_node_offset.get(int(offset, 16)) if offset else None
        reference["cell_owner_name"] = owner["cell_owner_name"] if owner else None
    return {
        "file": path.name,
        "file_size": len(data),
        "root_tag": "0x%08x" % root_tag,
        "controls": controls,
        "control_count": len(controls),
        "image_references": image_references,
        "cell_template_anchor": anchor,
        "unknown_property_ids": unknown_ids,
    }

def markdown(results):
    lines = [
        "# Original HTC M10 transform and property decode", "",
        "Numeric property IDs are mapped using the verified HTC DJB2 hash: start at 5381, multiply by 33 and add each ASCII byte, then mask to 31 bits. The known names come from native Node, TransformNode, Camera, Light and Mask RegisterProperties routines. Float/vector values are decoded only when the property name and payload size agree; all other values retain raw bytes. Position is a local node coordinate. For repeated Calendar_Item cells, child positions are also normalized against the first cell template anchor to show their effective position within the grid.", ""
    ]
    for result in results:
        lines += [
            f'## {result["file"]}', "",
            f'- Bytes: {result["file_size"]}',
            f'- Root tag: {result["root_tag"]}',
            f'- Controls with property bags: {result["control_count"]}',
            f'- Calendar cell template anchor: {result["cell_template_anchor"]}',
            "",
            "| Control | Parent control | Cell owner | Native class | Local position | Cell-effective position | Scale | Rotation | Opacity | Visible |",
            "|---|---|---|---|---|---|---|---|---:|---|",
        ]
        for control in result["controls"]:
            props = control["transform_properties"]
            if not any(key in props for key in ("Position", "Scale", "Rotation")):
                continue
            lines.append(
                f'| {control["control_name"]} | {control["parent_control_name"] or ""} | '
                f'{control["cell_owner_name"] or ""} | {control["native_class"]} | {props.get("Position", "")} | '
                f'{control["cell_effective_position"] or ""} | {props.get("Scale", "")} | '
                f'{props.get("Rotation", "")} | {props.get("Opacity", "")} | {props.get("Visible", "")} |'
            )
        timeline_controls = [control for control in result["controls"]
                             if isinstance(control["transform_properties"].get("Markers"), list)
                             and control["transform_properties"].get("Markers")]
        if timeline_controls:
            lines += ["", "### Timeline marker names and frames", "",
                      "| Control | Cell owner | Marker frame | Marker type | Marker name |",
                      "|---|---|---:|---:|---|"]
            for control in timeline_controls:
                for marker in control["transform_properties"]["Markers"]:
                    lines.append(
                        f'| {control["control_name"]} | {control["cell_owner_name"] or ""} | '
                        f'{marker["frame"]} | {marker["type"]} | {marker["name"]} |'
                    )
        text_controls = [control for control in result["controls"]
                         if any(key in control["transform_properties"]
                                for key in ("String", "StringID", "FontID", "Color", "Size"))]
        if text_controls:
            lines += ["", "### Original text and style properties", "",
                      "| Control | String | StringID | FontID | Size | H/V alignment | Color | LineHeight |",
                      "|---|---|---:|---:|---|---|---|---:|"]
            for control in text_controls:
                props = control["transform_properties"]
                lines.append(
                    f'| {control["control_name"]} | {props.get("String", "")} | '
                    f'{props.get("StringID", "")} | {props.get("FontID", "")} | '
                    f'{props.get("Size", "")} | {props.get("HorzAlignment", "")}/{props.get("VertAlignment", "")} | '
                    f'{props.get("Color", "")} | {props.get("LineHeight", "")} |'
                )
        image_controls = [control for control in result["controls"]
                          if any(key in control["scene_properties"]
                                 for key in ("Image Stub Name", "Scale Type", "Button Default Size X",
                                             "Button Default Size Y", "Hitbox Control Name"))]
        if image_controls:
            lines += ["", "### Original image and button metadata", "",
                      "| Control | Image Stub Name | Scale Type | Button size X/Y | Hitbox control |",
                      "|---|---|---|---|---|"]
            for control in image_controls:
                props = control["scene_properties"]
                lines.append(
                    f'| {control["control_name"]} | {props.get("Image Stub Name", "")} | '
                    f'{props.get("Scale Type", "")} | '
                    f'{props.get("Button Default Size X", "")}/{props.get("Button Default Size Y", "")} | '
                    f'{props.get("Hitbox Control Name", "")} |'
                )
        if result.get("image_references"):
            lines += ["", "### Image references mapped to owning controls", "",
                      "| Image | Byte offset | Control | Native class | Cell owner |",
                      "|---|---:|---|---|---|"]
            for ref in result["image_references"]:
                lines.append(
                    f'| {ref["name"]} | {ref["offset"]} | {ref["control_name"] or ""} | '
                    f'{ref["native_class"] or ""} | {ref["cell_owner_name"] or ""} |'
                )
        if result["unknown_property_ids"]:
            lines += ["", "### Unmapped property IDs", "",
                      "| ID | Occurrences |", "|---|---:|"]
            for pid, count in sorted(result["unknown_property_ids"].items(),
                                     key=lambda item: -item[1]):
                lines.append(f"| {pid} | {count} |")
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
    results = [inspect_scene(path) for path in paths]
    report = markdown(results)
    print(report)
    if args.json:
        args.json.write_text(json.dumps(results, indent=2), encoding="utf-8")
    if args.report:
        args.report.write_text(report, encoding="utf-8")

if __name__ == "__main__":
    main()
