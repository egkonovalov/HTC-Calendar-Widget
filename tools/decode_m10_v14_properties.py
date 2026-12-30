#!/usr/bin/env python3
"""Decode HTC Fusion M10 v14 control property bags and transform values."""
from __future__ import annotations
import argparse, json, math, struct, uuid
from pathlib import Path
from typing import Any
try:
    from .m10_v14_reader import inspect, flatten
except ImportError:
    from m10_v14_reader import inspect, flatten

PROPERTY_BAG_TAG = 0x7481DD6C
STRING_MARKER = 0x0E4A4722
VERTEX_QUAD_MARKER = 0x44B4DE9A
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
PROPERTY_NAMES = [
    "Name", "Enabled", "InFrame", "Duration", "Layer", "LayerParent", "Position",
    "Rotation", "Scale", "Opacity", "Visible", "Pivot", "PivotPosition",
    "PivotRotation", "PivotScale", "TwoDimension", "Highlight", "Ortho",
    "HorizontalFOV", "VerticalFOV", "NearClip", "FarClip", "Viewport", "Ambient",
    "Diffuse", "Specular", "SpotCutoff", "SpotExponent", "Direction",
    "ConstantAttenuation", "LinearAttenuation", "QuadraticAttenuation", "Mode",
    "Type", "Keyframes", "MaskVertices", "MaskNormals", "MaskPlanes", "Magnitude",
    "BlurAmount", "Vertices", "TextureCoords", "WireframeColor", "MaterialName",
    "Volume", "SoundClipID", "Size", "HorzAlignment", "VertAlignment", "FontID",
    "LineHeight", "Ellipsis", "FadingDirection", "FadingEdgeStrength", "Multiline",
    "Shadow", "ShadowDirection", "ShadowDistance", "ShadowColor", "ShadowOpacity",
    "StyleID", "LabelHeightMode", "MaxLineCount", "LineHeightMode",
    "EnableBackGround", "TimelineInFrame", "TimelineDuration", "PlaybackSpeed",
    "PlaybackMode", "FramesPerSecond", "PlaybackState", "Dimensions", "Markers",
    "DepthTest", "DepthSort", "DepthSortLevel", "Frozen", "String", "StringID",
    "Color", "DiffuseColor", "DiffuseMap", "BlendMode", "AntiAliased",
]
def property_id(name: str) -> int:
    value = 5381
    for byte in name.encode("ascii"):
        value = ((value << 5) + value + byte) & 0xFFFFFFFF
    return value & 0x7FFFFFFF
PROPERTY_ID_NAMES = {property_id(name): name for name in PROPERTY_NAMES}

def decode_property_bag(payload: bytes) -> dict[str, Any] | None:
    if len(payload) < 26:
        return None
    bag_uuid = str(uuid.UUID(bytes_le=payload[:16]))
    auxiliary_word = struct.unpack_from("<I", payload, 16)[0]
    pair_count = int.from_bytes(payload[20:24], "big")
    if not 1 <= pair_count <= 64:
        return None
    pos, pairs, truncated = 24, [], False
    for _ in range(pair_count * 2):
        if pos + 2 > len(payload):
            truncated = True
            break
        char_count = int.from_bytes(payload[pos:pos + 2], "big")
        pos += 2
        if not 1 <= char_count <= 2048:
            return None
        byte_count = char_count * 2
        available = min(byte_count, len(payload) - pos)
        raw = payload[pos:pos + available]
        value = raw[:len(raw) & ~1].decode("utf-16be", errors="replace")
        item_truncated = available < byte_count
        pairs.append({"declared_chars": char_count, "value": value, "truncated": item_truncated})
        pos += available
        if item_truncated:
            truncated = True
            break
    properties = {}
    for index in range(0, len(pairs) - 1, 2):
        properties[pairs[index]["value"]] = pairs[index + 1]["value"]
    class_guid = properties.get("ControlTypeId", "").strip("{}").lower()
    return {
        "bag_uuid": bag_uuid, "auxiliary_word": "0x%08x" % auxiliary_word,
        "pair_count": pair_count, "properties": properties,
        "truncated": truncated or len(pairs) != pair_count * 2,
        "native_class": NATIVE_TYPE_NAMES.get(class_guid, "unmapped"),
        "class_guid": class_guid or None,
    }

def decode_quad_vertices(raw: bytes):
    """Decode the observed 48-byte v14 quad layout.

    The payload begins with a constant 32-bit marker, then 11 float32 values:
    three XYZ vertices followed by the final XY vertex. Across all four
    original target scenes the final Z coordinate is consistently zero.
    """
    if len(raw) != 48 or struct.unpack_from("<I", raw)[0] != VERTEX_QUAD_MARKER:
        return None
    values = struct.unpack_from("<11f", raw, 4)
    if not all(math.isfinite(value) for value in values):
        return None
    return [
        [values[0], values[1], values[2]],
        [values[3], values[4], values[5]],
        [values[6], values[7], values[8]],
        [values[9], values[10], 0.0],
    ]


def decode_layer_wrapper_value(name: str, wrapper_tag: int):
    """Decode the scalar stored in the M10 property wrapper tag for layer fields."""
    if name == "Layer":
        value = struct.unpack("<f", struct.pack("<I", wrapper_tag & 0xFFFFFFFF))[0]
        return value if math.isfinite(value) else None
    if name == "LayerParent":
        return -1 if wrapper_tag == 0xFFFFFFFF else int(wrapper_tag)
    return None


def decode_mask_vector_list(name: str, raw: bytes, wrapper_tag: int):
    """Decode one mask Vector3-list instance.

    Each repeated MaskVertices property wrapper supplies one inner list for a
    keyframe; callers must preserve and aggregate all instances rather than
    treating the property as one flat list.
    """
    if name not in {"MaskVertices", "MaskNormals", "MaskPlanes"} or len(raw) < 12:
        return None
    if struct.unpack_from("<I", raw)[0] != STRING_MARKER:
        return None
    record_word, record_tag = struct.unpack_from("<II", raw, 4)
    payload_size, flags = record_word >> 4, record_word & 0x0F
    if flags != 2 or record_tag != 0x7C989E34:
        return None
    payload = raw[12:] + struct.pack("<I", wrapper_tag)
    if payload_size == 0 or payload_size % 12 != 0 or len(payload) != payload_size:
        return None
    values = struct.unpack("<" + "f" * (payload_size // 4), payload)
    if not all(math.isfinite(value) for value in values):
        return None
    return [list(values[index:index + 3])
            for index in range(0, len(values), 3)]


def decode_diffuse_color(raw: bytes, wrapper_tag: int):
    """Decode Sprite::DiffuseColor as RGB payload plus byte alpha wrapper."""
    rgb = decode_marked_vector(raw, 3)
    if rgb is None or not 0 <= wrapper_tag <= 255:
        return None
    return rgb + [wrapper_tag / 255.0]


def decode_anti_aliased(wrapper_tag: int):
    """AntiAliased is a boolean stored in the Sprite property wrapper word."""
    return wrapper_tag != 0


def decode_marked_string(raw: bytes):
    if len(raw) < 4 or struct.unpack_from("<I", raw)[0] != STRING_MARKER:
        return None
    if (len(raw) - 4) % 2:
        return None
    return raw[4:].decode("utf-16le", errors="replace").rstrip(chr(0))


def decode_marked_vector(raw: bytes, components: int):
    if len(raw) != 4 + components * 4 or struct.unpack_from("<I", raw)[0] != STRING_MARKER:
        return None
    values = list(struct.unpack_from("<" + "f" * components, raw, 4))
    return values if all(math.isfinite(x) for x in values) else None

def decode_vector_track(raw: bytes):
    """Decode observed animated Position/Scale payloads.

    Layout validated in both clock scene variants:
      48-byte typed header;
      zero or more 20-byte samples: uint32 frame, uint32 frame_delta_to_next, float32 x/y/z;
      16-byte terminal sample: uint32 frame, uint32 terminal_word, float32 x/y.
    The second word is preserved as an integer; its observed value is the frame distance to the next sample.
    """
    signature = [
        (0, "e9a3153e"), (4, "42000000"), (8, "e7308d7c"),
        (12, "e7299450"), (16, "42000000"), (20, "1e23a82d"),
        (24, "00000000"), (28, "42000000"), (32, "c0618c7c"),
        (44, "3a671963"),
    ]
    if len(raw) < 64:
        return None
    if any(raw[offset:offset + 4] != bytes.fromhex(value) for offset, value in signature):
        return None
    body_size = len(raw) - 48
    if body_size < 16 or (body_size - 16) % 20:
        return None
    sample_count = (body_size - 16) // 20
    if struct.unpack_from("<I", raw, 36)[0] != (0x80000000 | (sample_count + 1)):
        return None
    samples = []
    for index in range(sample_count):
        offset = 48 + index * 20
        frame, mode = struct.unpack_from("<II", raw, offset)
        values = struct.unpack_from("<fff", raw, offset + 8)
        if not all(math.isfinite(value) for value in values):
            return None
        samples.append({"frame": frame, "frame_delta_to_next": mode, "value_xyz": list(values)})
    terminal_offset = 48 + sample_count * 20
    terminal_frame, terminal_mode = struct.unpack_from("<II", raw, terminal_offset)
    terminal_xy = struct.unpack_from("<ff", raw, terminal_offset + 8)
    if not all(math.isfinite(value) for value in terminal_xy):
        return None
    next_frames = [sample["frame"] for sample in samples[1:]] + [terminal_frame]
    if any(sample["frame_delta_to_next"] != next_frame - sample["frame"]
           for sample, next_frame in zip(samples, next_frames)):
        return None
    return {
        "header_hex": raw[:48].hex(),
        "samples": samples,
        "terminal": {"frame": terminal_frame, "terminal_word": terminal_mode,
                     "value_xy": list(terminal_xy)},
    }

def decode_scalar_track(raw: bytes):
    """Decode observed animated Opacity payloads: 48-byte header, 12-byte
    samples (frame, frame_delta_to_next, float32 value), then an 8-byte terminal pair.
    The terminal pair is retained as metadata; it is not treated as a value.
    """
    signature = [
        (0, "e9a3153e"), (4, "42000000"), (8, "e7308d7c"),
        (12, "e7299450"), (16, "42000000"), (20, "1e23a82d"),
        (24, "00000000"), (28, "42000000"), (32, "c0618c7c"),
        (44, "3a671963"),
    ]
    if len(raw) < 56:
        return None
    if any(raw[offset:offset + 4] != bytes.fromhex(value) for offset, value in signature):
        return None
    body_size = len(raw) - 48
    if body_size < 8 or (body_size - 8) % 12:
        return None
    sample_count = (body_size - 8) // 12
    if struct.unpack_from("<I", raw, 36)[0] != (0x80000000 | (sample_count + 1)):
        return None
    samples = []
    for index in range(sample_count):
        offset = 48 + index * 12
        frame, mode = struct.unpack_from("<II", raw, offset)
        value = struct.unpack_from("<f", raw, offset + 8)[0]
        if not math.isfinite(value):
            return None
        samples.append({"frame": frame, "frame_delta_to_next": mode, "value": value})
    terminal_offset = 48 + sample_count * 12
    terminal = struct.unpack_from("<II", raw, terminal_offset)
    next_frames = [sample["frame"] for sample in samples[1:]] + [terminal[0]]
    if any(sample["frame_delta_to_next"] != next_frame - sample["frame"]
           for sample, next_frame in zip(samples, next_frames)):
        return None
    return {
        "header_hex": raw[:48].hex(),
        "samples": samples,
        "terminal": {"frame": terminal[0], "terminal_word": terminal[1]},
    }

def decode_rotation_track(raw: bytes):
    """Decode observed animated Rotation payloads.

    Each 24-byte sample is frame, frame_delta_to_next, quaternion x/y/z/w.
    The final 20 bytes are frame, terminal_word and three float32 values only;
    retain these as terminal metadata rather than inventing a fourth component.
    """
    signature = [
        (0, "e9a3153e"), (4, "42000000"), (8, "e7308d7c"),
        (12, "e7299450"), (16, "42000000"), (20, "1e23a82d"),
        (24, "00000000"), (28, "42000000"), (32, "c0618c7c"),
        (44, "3a671963"),
    ]
    if len(raw) < 68:
        return None
    if any(raw[offset:offset + 4] != bytes.fromhex(value) for offset, value in signature):
        return None
    body_size = len(raw) - 48
    if body_size < 20 or (body_size - 20) % 24:
        return None
    sample_count = (body_size - 20) // 24
    if struct.unpack_from("<I", raw, 36)[0] != (0x80000000 | (sample_count + 1)):
        return None
    samples = []
    for index in range(sample_count):
        offset = 48 + index * 24
        frame, mode = struct.unpack_from("<II", raw, offset)
        quaternion = struct.unpack_from("<ffff", raw, offset + 8)
        if not all(math.isfinite(value) for value in quaternion):
            return None
        samples.append({"frame": frame, "frame_delta_to_next": mode,
                        "quaternion_xyzw": list(quaternion)})
    terminal_offset = 48 + sample_count * 24
    terminal_frame, terminal_mode = struct.unpack_from("<II", raw, terminal_offset)
    terminal_values = struct.unpack_from("<fff", raw, terminal_offset + 8)
    if not all(math.isfinite(value) for value in terminal_values):
        return None
    next_frames = [sample["frame"] for sample in samples[1:]] + [terminal_frame]
    if any(sample["frame_delta_to_next"] != next_frame - sample["frame"]
           for sample, next_frame in zip(samples, next_frames)):
        return None
    return {
        "header_hex": raw[:48].hex(),
        "samples": samples,
        "terminal": {"frame": terminal_frame, "terminal_word": terminal_mode,
                     "value_xyz": list(terminal_values)},
    }

def decode_markers(raw: bytes):
    """Decode marker arrays, preserving a truncated final UTF-16LE name.

    Some source scenes declare a final marker name longer than the remaining
    payload. Earlier complete markers remain valid; the last name is decoded
    from available whole UTF-16 code units and marked truncated. A truncated
    non-final marker is not resynchronized because its next boundary is unknown.
    """
    if len(raw) < 8 or struct.unpack_from("<I", raw)[0] != STRING_MARKER:
        return None
    count = struct.unpack_from("<I", raw, 4)[0]
    if count > 256:
        return None
    pos, markers = 8, []
    for index in range(count):
        if pos + 12 > len(raw):
            return None
        frame, marker_type, char_count = struct.unpack_from("<III", raw, pos)
        pos += 12
        if char_count > 2048:
            return None
        byte_count = char_count * 2
        available = min(byte_count, len(raw) - pos)
        available &= ~1
        name = raw[pos:pos + available].decode("utf-16le", errors="replace")
        pos += available
        item = {"frame": frame, "type": marker_type, "name": name}
        if available < byte_count:
            item["declared_chars"] = char_count
            item["truncated"] = True
            markers.append(item)
            if index != count - 1 or pos != len(raw):
                return None
            return markers
        markers.append(item)
    return markers if pos == len(raw) else None

def decode_mask_keyframes(raw: bytes):
    """Decode the mask's marked float32 keyframe list."""
    if len(raw) < 8 or struct.unpack_from("<I", raw)[0] != STRING_MARKER:
        return None
    payload = raw[4:]
    if len(payload) % 4:
        return None
    values = list(struct.unpack("<" + "f" * (len(payload) // 4), payload))
    return values if values and all(math.isfinite(value) for value in values) else None


def inspect_scene(path: Path) -> dict[str, Any]:
    result = inspect(path)
    data = path.read_bytes()
    controls = []
    for parent, _depth in flatten(result["tree"]):
        bag_node = next((n for n in parent["children"]
                         if n["tag"] == PROPERTY_BAG_TAG and n["flags"] == 2), None)
        bag = (decode_property_bag(data[bag_node["payload_start"]:bag_node["payload_end"]])
               if bag_node is not None else None)
        properties = {}
        mask_property_instances = {}
        mask_property_headers = []
        unknown_properties = []
        for wrapper in parent["children"]:
            children = wrapper["children"]
            if len(children) < 2 or children[0]["tag"] != 0x22C58B2A:
                continue
            value_node = children[1]
            name = PROPERTY_ID_NAMES.get(value_node["tag"])
            if name is None:
                raw = data[value_node["payload_start"]:value_node["payload_end"]]
                unknown_properties.append({
                    "property_id": "0x%08x" % value_node["tag"],
                    "wrapper_tag": "0x%08x" % wrapper["tag"],
                    "payload_size": len(raw),
                    "payload_hex": raw.hex(),
                })
                continue

            if name == "MaskVertices":
                header_raw = data[value_node["payload_start"]:value_node["payload_end"]]
                mask_property_headers.append({
                    "name": name,
                    "wrapper_tag": "0x%08x" % wrapper["tag"],
                    "value_tag": "0x%08x" % value_node["tag"],
                    "payload_size": len(header_raw),
                    "payload_hex": header_raw.hex(),
                })
                # Native ListProperty<List<Vector3>> reads the zero-tag
                # sibling records as the per-keyframe inner Vector3 lists.
                frame_nodes = [child for child in children[2:]
                               if child["tag"] == 0 and child["flags"] == 1]
                if not frame_nodes:
                    frame_nodes = [value_node]
                instances = mask_property_instances.setdefault(name, [])
                for frame_index, frame_node in enumerate(frame_nodes):
                    frame_raw = data[frame_node["payload_start"]:frame_node["payload_end"]]
                    frame_wrapper_word = (wrapper["tag"] if frame_node is value_node
                                          else frame_node["tag"])
                    frame_entry = {
                        "wrapper_tag": "0x%08x" % frame_wrapper_word,
                        "value_tag": "0x%08x" % frame_node["tag"],
                        "payload_size": len(frame_raw),
                        "payload_hex": frame_raw.hex(),
                        "frame_index": len(instances),
                    }
                    decoded = decode_mask_vector_list(name, frame_raw, frame_wrapper_word)
                    if decoded is not None:
                        frame_entry["decoded_vectors"] = decoded
                    instances.append(frame_entry)
                properties[name] = {
                    "wrapper_tag": "0x%08x" % wrapper["tag"],
                    "value_tag": "0x%08x" % value_node["tag"],
                    "payload_size": len(header_raw),
                    "payload_hex": header_raw.hex(),
                    "encoding": "nested per-keyframe Vector3 lists",
                }
                continue

            raw = data[value_node["payload_start"]:value_node["payload_end"]]
            entry = {"wrapper_tag": "0x%08x" % wrapper["tag"],
                     "value_tag": "0x%08x" % value_node["tag"],
                     "payload_size": len(raw), "payload_hex": raw.hex()}
            if name in ("Layer", "LayerParent"):
                decoded = decode_layer_wrapper_value(name, wrapper["tag"])
                if decoded is not None:
                    entry["decoded"] = decoded
            if name == "DiffuseColor":
                decoded = decode_diffuse_color(raw, wrapper["tag"])
                if decoded is not None:
                    entry["decoded"] = decoded
            if name in ("MaskNormals", "MaskPlanes"):
                decoded = decode_mask_vector_list(name, raw, wrapper["tag"])
                if decoded is not None:
                    entry["decoded_vectors"] = decoded
                mask_property_instances.setdefault(name, []).append(entry)
            if name == "Type":
                entry["decoded"] = int(wrapper["tag"])
            if name == "Keyframes":
                decoded = decode_mask_keyframes(raw)
                if decoded is not None:
                    entry["decoded"] = decoded
            if name == "AntiAliased":
                entry["decoded"] = decode_anti_aliased(wrapper["tag"])
            if name == "Markers":
                decoded = decode_markers(raw)
                if decoded is not None:
                    entry["decoded"] = decoded
            if name == "Vertices":
                decoded = decode_quad_vertices(raw)
                if decoded is not None:
                    entry["decoded"] = decoded
                elif len(raw) > 12:
                    entry["encoding"] = "unclassified vertex payload; raw retained"
            if name == "Opacity":
                track = decode_scalar_track(raw)
                if track is not None:
                    entry["decoded_track"] = track
            if name in ("Position", "Scale"):
                decoded = decode_marked_vector(raw, 2)
                if decoded is not None:
                    entry["decoded"] = decoded
                else:
                    track = decode_vector_track(raw)
                    if track is not None:
                        entry["decoded_track"] = track
                    elif len(raw) > 12:
                        entry["encoding"] = "unclassified complex payload; raw retained"
            elif name in ("PivotPosition", "Size"):
                decoded = decode_marked_vector(raw, 2)
                if decoded is not None:
                    entry["decoded"] = decoded
                elif len(raw) > 12:
                    entry["encoding"] = "complex payload; raw retained"
            elif name in ("Rotation", "PivotRotation"):
                decoded = decode_marked_vector(raw, 3)
                if decoded is not None:
                    entry["decoded"] = decoded
                else:
                    track = decode_rotation_track(raw)
                    if track is not None:
                        entry["decoded_track"] = track
                    elif len(raw) > 12:
                        entry["encoding"] = "unclassified complex payload; raw retained"
            elif name in ("Name", "String", "MaterialName", "FontID") and len(raw) >= 4:
                decoded = decode_marked_string(raw)
                if decoded is not None:
                    entry["decoded"] = decoded
            properties[name] = entry
        if bag is None and not properties:
            continue
        bag_properties = bag["properties"] if bag else {}
        name_entry = properties.get("Name", {})
        control_name = (bag_properties.get("Control Name") or bag_properties.get("Name")
                        or name_entry.get("decoded"))
        controls.append({
            "offset": "0x%x" % parent["offset"], "control_name": control_name,
            "native_class": bag["native_class"] if bag else "unmapped",
            "class_guid": bag["class_guid"] if bag else None,
            "bag_uuid": bag["bag_uuid"] if bag else None,
            "auxiliary_word": bag["auxiliary_word"] if bag else None,
            "bag_truncated": bag["truncated"] if bag else False,
            "bag_properties": bag_properties,
            "scene_properties": properties,
            "mask_property_instances": mask_property_instances,
            "mask_property_headers": mask_property_headers,
            "unknown_properties": unknown_properties,
        })
    counts = {}
    for control in controls:
        key = control["native_class"]
        counts[key] = counts.get(key, 0) + 1
    property_bag_count = sum(1 for control in controls if control["bag_uuid"] is not None)
    return {"file": path.name, "property_bag_count": property_bag_count,
            "control_count": len(controls),
            "native_class_counts": dict(sorted(counts.items())), "controls": controls}

def render_report(results: list[dict[str, Any]]) -> str:
    lines = [
        "# HTC M10 v14 — расшифровка узлов сцены и пакетов свойств",
        "",
        "Пакеты распознаются по листовому тегу 0x7481dd6c. Формат: UUID (16 байт, little-endian), вспомогательное 32-битное поле, число пар (big-endian), затем UTF-16BE ключи и значения с длиной в символах (big-endian). Семантика вспомогательного поля пока не назначается.",
        "",
        "GUID классов сопоставляются только с уже известной картой. Неизвестные GUID остаются unmapped.",
        "",
        "| Сцена | Пакеты свойств | Узлы | Классы |", "|---|---:|---:|---|",
    ]
    for item in results:
        counts = ", ".join("%s: %s" % (k, v) for k, v in item["native_class_counts"].items())
        lines.append("| %s | %s | %s | %s |" % (
            item["file"], item["property_bag_count"], item.get("control_count", item["property_bag_count"]),
            counts or "none"))
    for item in results:
        lines += ["", "## " + item["file"], "",
                  "| Смещение | Имя контрола | Класс | ControlTypeId | Пар свойств |",
                  "|---:|---|---|---|---:|"]
        for c in item["controls"]:
            lines.append("| %s | %s | %s | %s | %s |" %
                         (c["offset"], c["control_name"] or "—", c["native_class"],
                          c["class_guid"] or "—", len(c["bag_properties"])))
        lines += ["", "### Восстановленные трансформации", "",
                  "| Контрол | Свойство | Значение / статус |", "|---|---|---|"]
        for c in item["controls"]:
            for name, entry in c["scene_properties"].items():
                if "decoded_track" in entry:
                    track = entry["decoded_track"]
                    summary = "samples=%d, first=%s, last=%s, terminal=%s" % (
                        len(track["samples"]),
                        track["samples"][0] if track["samples"] else "none",
                        track["samples"][-1] if track["samples"] else "none",
                        track["terminal"],
                    )
                    lines.append("| %s | %s | %s |" % (c["control_name"] or c["offset"], name, summary))
                elif "decoded" in entry or "encoding" in entry:
                    value = entry.get("decoded", entry.get("encoding"))
                    lines.append("| %s | %s | %s |" % (c["control_name"] or c["offset"], name, value))
    return "\n".join(lines) + "\n"

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("paths", nargs="+", type=Path)
    parser.add_argument("--json", type=Path)
    parser.add_argument("--report", type=Path)
    args = parser.parse_args()
    paths = []
    for path in args.paths:
        paths.extend(sorted(path.rglob("*.m10")) if path.is_dir() else [path])
    results = [inspect_scene(path) for path in paths]
    rendered = render_report(results)
    print(rendered)
    if args.json:
        args.json.parent.mkdir(parents=True, exist_ok=True)
        args.json.write_text(json.dumps(results, indent=2, ensure_ascii=False), encoding="utf-8")
    if args.report:
        args.report.parent.mkdir(parents=True, exist_ok=True)
        args.report.write_text(rendered, encoding="utf-8")

if __name__ == "__main__":
    main()
