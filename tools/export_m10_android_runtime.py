#!/usr/bin/env python3
"""Export decoded original M10 scenes to compact Android runtime JSON assets.

Input is the JSON array emitted by decode_m10_v14_properties.py. The output
retains decoded static properties, complete animation keys, incomplete terminal
records as metadata, and timeline markers. It never fills missing components.
"""
from __future__ import annotations
import argparse, json, math
from pathlib import Path

def finite_values(values):
    return isinstance(values, list) and all(
        isinstance(v, (int, float)) and math.isfinite(v) for v in values
    )

def export_scene(scene, tree_scene=None):
    controls = []
    hierarchy = {}
    def canonical_offset(value):
        if value is None:
            return None
        if isinstance(value, int):
            return "0x%x" % value
        try:
            return "0x%x" % int(str(value), 0)
        except (TypeError, ValueError):
            return str(value)
    control_offsets = {
        canonical_offset(control.get("offset"))
        for control in scene.get("controls", []) if control.get("offset") is not None
    }
    def walk(nodes, parent_control=None):
        for node in nodes or []:
            offset = canonical_offset(node.get("offset"))
            next_parent = parent_control
            if offset in control_offsets:
                hierarchy[offset] = {
                    "parent_offset": parent_control,
                    "child_offsets": [],
                }
                if parent_control is not None:
                    hierarchy[parent_control]["child_offsets"].append(offset)
                next_parent = offset
            walk(node.get("children", []), next_parent)
    if tree_scene:
        walk(tree_scene.get("tree", []))
    for control in scene.get("controls", []):
        props = {}
        for name, entry in control.get("scene_properties", {}).items():
            if "decoded_track" in entry:
                track = entry["decoded_track"]
                samples = track.get("samples", [])
                if not samples:
                    continue
                first = samples[0]
                if "value" in first:
                    kind, value_key = "scalar", "value"
                elif "value_xyz" in first:
                    kind, value_key = "vector3", "value_xyz"
                elif "quaternion_xyzw" in first:
                    kind, value_key = "quaternion", "quaternion_xyzw"
                else:
                    continue
                keys = []
                valid = True
                for sample in samples:
                    value = sample.get(value_key)
                    if kind == "scalar":
                        if not isinstance(value, (int, float)) or not math.isfinite(value):
                            valid = False
                            break
                        value = [float(value)]
                    elif not finite_values(value):
                        valid = False
                        break
                    if not isinstance(sample.get("frame"), int):
                        valid = False
                        break
                    if keys and sample["frame"] <= keys[-1]["frame"]:
                        valid = False
                        break
                    keys.append({"frame": sample["frame"], "value": value})
                if not valid:
                    continue
                props[name] = {
                    "kind": kind,
                    "keys": keys,
                    # Incomplete terminal payload is retained, never promoted to a key.
                    "terminal": track.get("terminal"),
                    "header_hex": track.get("header_hex"),
                }
            elif "decoded" in entry:
                props[name] = {"value": entry["decoded"]}
            elif "decoded_vectors" in entry:
                props[name] = {
                    "raw_hex": entry.get("payload_hex", ""),
                    "decoded_vectors": entry["decoded_vectors"],
                }
            elif "payload_hex" in entry:
                props[name] = {"raw_hex": entry["payload_hex"]}
            if name in props and entry.get("wrapper_tag") is not None:
                # The wrapper word may carry the scalar/enum while the child
                # payload is only a type marker (for example one-byte 0x22).
                # Preserve it verbatim; do not infer a field type here.
                props[name]["wrapper_word"] = int(str(entry["wrapper_tag"]), 16)
        bag = control.get("bag_properties", {})
        markers = []
        marker_entry = control.get("scene_properties", {}).get("Markers", {})
        decoded_markers = marker_entry.get("decoded", [])
        if isinstance(decoded_markers, list):
            for marker in decoded_markers:
                markers.append({
                    "frame": marker.get("frame"),
                    "type": marker.get("type"),
                    "name": marker.get("name", ""),
                    "truncated": bool(marker.get("truncated", False)),
                    "declared_chars": marker.get("declared_chars"),
                })
        playback = {}
        for prop in ("Enabled", "TimelineInFrame", "TimelineDuration", "Duration",
                     "PlaybackSpeed", "PlaybackMode", "FramesPerSecond", "PlaybackState", "Frozen"):
            entry = control.get("scene_properties", {}).get(prop)
            if entry is not None:
                word_text = entry.get("wrapper_tag")
                if word_text:
                    import struct
                    word = int(word_text, 16)
                    playback[prop] = {
                        "wrapper_word": word,
                        "float32_view": struct.unpack("<f", struct.pack("<I", word))[0],
                    }
                elif "decoded" in entry:
                    playback[prop] = {"value": entry["decoded"]}
        mask_property_instances = {}
        for name, instances in control.get("mask_property_instances", {}).items():
            exported_instances = []
            for instance in instances:
                item = {
                    "raw_hex": instance.get("payload_hex", ""),
                    "wrapper_word": int(str(instance.get("wrapper_tag", "0")), 16),
                }
                if "decoded_vectors" in instance:
                    item["decoded_vectors"] = instance["decoded_vectors"]
                if "frame_index" in instance:
                    item["frame_index"] = instance["frame_index"]
                if "value_tag" in instance:
                    item["value_tag"] = instance["value_tag"]
                exported_instances.append(item)
            mask_property_instances[name] = exported_instances
        mask_property_headers = []
        for header in control.get("mask_property_headers", []):
            mask_property_headers.append({
                "name": header.get("name", ""),
                "raw_hex": header.get("payload_hex", ""),
                "wrapper_word": int(str(header.get("wrapper_tag", "0")), 16),
                "value_tag": header.get("value_tag", ""),
            })
        offset = control.get("offset")
        links = hierarchy.get(offset, {})
        controls.append({
            "offset": offset,
            "parent_offset": links.get("parent_offset"),
            "child_offsets": links.get("child_offsets", []),
            "name": control.get("control_name") or "",
            "native_class": control.get("native_class") or "unmapped",
            "class_guid": control.get("class_guid"),
            "bag_uuid": control.get("bag_uuid"),
            "bag_truncated": bool(control.get("bag_truncated")),
            "properties": bag,
            "unknown_properties": control.get("unknown_properties", []),
            "playback": playback,
            "markers": markers,
            "scene": props,
            "mask_property_instances": mask_property_instances,
            "mask_property_headers": mask_property_headers,
        })
    return {
        "format": "htc-fusion-m10-runtime",
        "format_version": 1,
        "source": "original HTC M10 v14",
        "scene": scene.get("file", ""),
        "control_count": len(controls),
        "controls": controls,
    }

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("input", type=Path, help="JSON from decode_m10_v14_properties.py --json")
    parser.add_argument("--output-dir", type=Path, required=True)
    parser.add_argument("--tree-json", type=Path,
                        help="optional M10 tree JSON from m10_v14_reader.py")
    args = parser.parse_args()
    scenes = json.loads(args.input.read_text(encoding="utf-8"))
    tree_by_file = {}
    if args.tree_json:
        tree_by_file = {item.get("file"): item for item in
                        json.loads(args.tree_json.read_text(encoding="utf-8"))}
    args.output_dir.mkdir(parents=True, exist_ok=True)
    for scene in scenes:
        model = export_scene(scene, tree_by_file.get(scene.get("file")))
        if not model["scene"]:
            raise ValueError("scene is missing its source filename")
        destination = args.output_dir / (model["scene"] + ".json")
        destination.write_text(json.dumps(model, ensure_ascii=False, separators=(",", ":")) + "\n",
                               encoding="utf-8")
        print(f"{destination}: {model['control_count']} controls")

if __name__ == "__main__":
    main()
