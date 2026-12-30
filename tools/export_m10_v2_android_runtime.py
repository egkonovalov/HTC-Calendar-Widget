#!/usr/bin/env python3
"""Export recovered HTC M10 v2 condition scenes to the Android runtime scene model."""
from __future__ import annotations
import argparse, json
from pathlib import Path

def export_scene(scene: dict) -> dict:
    controls=[]
    for source in scene.get("controls", []):
        properties={}
        for name,value in source.get("transform_properties", {}).items():
            if name=="Markers":
                continue
            if name=="Vertices" and isinstance(value,list):
                # v2 quads store XYZUV; the existing texture bridge maps bitmap corners
                # to the four recovered XYZ positions and does not synthesize UV data.
                if len(value)==4 and all(isinstance(row,list) and len(row)==5 for row in value):
                    properties["TextureUV"]={"value":[row[3:5] for row in value]}
                    value=[row[:3] for row in value]
                else:
                    properties[name]={"raw_hex":""}
                    continue
            if isinstance(value,dict) and "decoded_track" in value:
                track=value["decoded_track"]
                keys=[{"frame":sample["frame"],
                       "value":[sample["value"]] if track["kind"]=="scalar" else sample["value"]}
                      for sample in track.get("samples",[])]
                properties[name]={
                    "kind":track["kind"],
                    "keys":keys,
                    "header_hex":track.get("header_hex",""),
                    "sampling_mode":track.get("sampling_mode",""),
                    "wrapper_word":track.get("wrapper_word",0),
                    "terminal":track.get("terminal",{}),
                }
            elif isinstance(value,dict) and "raw_hex" in value:
                raw_property={"raw_hex":value["raw_hex"]}
                # Keep verified mask vectors beside the original bytes. The
                # Android loader can consume them without discarding provenance.
                for field in ("record_tag", "vector_count", "decoded_vectors", "value_node_size", "value_flags", "value_child_count", "value_children"):
                    if field in value:
                        raw_property[field]=value[field]
                properties[name]=raw_property
            else:
                properties[name]={"value":value}
        markers=[]
        for marker in source.get("transform_properties", {}).get("Markers", []):
            if not isinstance(marker,dict):
                continue
            markers.append({
                "frame":marker.get("frame",-1),
                "type":marker.get("type",-1),
                "name":marker.get("name",""),
                "truncated":False,
            })
        controls.append({
            "offset":source.get("node_offset",""),
            "parent_offset":source.get("parent_control_offset"),
            "child_offsets":source.get("child_control_offsets",[]),
            "name":source.get("control_name",""),
            "native_class":source.get("native_class","unmapped"),
            "class_guid":source.get("class_guid"),
            "bag_uuid":None,
            "bag_truncated":False,
            "properties":source.get("scene_properties",{}),
            "playback":{},
            "markers":markers,
            "scene":properties,
        })
    return {
        "format":"htc-fusion-m10-runtime",
        "format_version":1,
        "source":"original HTC M10 v2",
        "scene":scene.get("file",""),
        "control_count":len(controls),
        "controls":controls,
    }

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("input",type=Path)
    parser.add_argument("--output-dir",type=Path,required=True)
    args=parser.parse_args()
    data=json.loads(args.input.read_text(encoding="utf-8"))
    args.output_dir.mkdir(parents=True,exist_ok=True)
    for scene in data.get("scenes",[]):
        model=export_scene(scene)
        if not model["scene"]:
            raise ValueError("M10 v2 scene missing filename")
        target=args.output_dir/(model["scene"]+".json")
        target.write_text(json.dumps(model,ensure_ascii=False,separators=(",",":"))+"\n",
                          encoding="utf-8")
        print(f"{target}: {model['control_count']} controls")

if __name__=="__main__":
    main()
