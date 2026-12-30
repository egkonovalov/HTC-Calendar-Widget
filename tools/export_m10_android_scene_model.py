#!/usr/bin/env python3
"""Export a normalized, renderer-neutral model from decoded original HTC M10 scenes.

This is a data extraction step, not an Android renderer. It deliberately keeps
unresolved image stubs and animation markers explicit instead of guessing them.
"""
from __future__ import annotations
import argparse, json, math
from pathlib import Path

def finite_vec(value, length):
    if not isinstance(value, list) or len(value) < length:
        return None
    result = value[:length]
    return result if all(isinstance(v, (int, float)) and math.isfinite(v) for v in result) else None

def clean_control(control):
    props = control.get("transform_properties", {})
    scene = control.get("scene_properties", {})
    return {
        "name": control.get("control_name", ""),
        "class": control.get("native_class", ""),
        "parent": control.get("parent_control_name"),
        "cell": control.get("cell_owner_name"),
        "position": finite_vec(control.get("cell_effective_position") or props.get("Position"), 3),
        "size": finite_vec(props.get("Size"), 2),
        "dimensions": finite_vec(props.get("Dimensions"), 2),
        "rotation": finite_vec(props.get("Rotation"), 3),
        "scale": finite_vec(props.get("Scale"), 3),
        "font": props.get("FontID"),
        "font_color": finite_vec(props.get("Color"), 4),
        "font_shadow": props.get("Shadow"),
        "font_shadow_opacity": props.get("ShadowOpacity"),
        "shadow_color": finite_vec(props.get("ShadowColor"), 4),
        "shadow_distance": finite_vec(props.get("ShadowDistance"), 2),
        "horizontal_alignment": props.get("HorzAlignment"),
        "vertical_alignment": props.get("VertAlignment"),
        "line_height": props.get("LineHeight"),
        "max_line_count": props.get("MaxLineCount"),
        "string": props.get("String"),
        "string_id": props.get("StringID"),
        "image_stub": scene.get("Image Stub Name"),
        "scale_type": scene.get("Scale Type"),
        "in_frame": props.get("InFrame"),
        "duration": props.get("Duration"),
        "markers": props.get("Markers", []),
        "enabled": props.get("Enabled"),
        "visible": props.get("Visible"),
        "opacity": props.get("Opacity"),
    }

def export_model(scenes):
    by_name = {scene["file"]: scene for scene in scenes}
    required = ["Calendar_4x4_ListItem.m10", "Calendar_4x4_ListView.m10"]
    missing = [name for name in required if name not in by_name]
    if missing:
        raise ValueError("missing required original scenes: " + ", ".join(missing))
    grid_scene = by_name[required[0]]
    header_scene = by_name[required[1]]
    cells = []
    for control in grid_scene["controls"]:
        name = control.get("control_name", "")
        if name.startswith("Calendar_Item_"):
            props = control.get("transform_properties", {})
            cells.append({"name": name, "position": finite_vec(props.get("Position"), 3)})
    cells.sort(key=lambda c: c["name"])
    if len(cells) != 42 or any(c["position"] is None for c in cells):
        raise ValueError("expected 42 positioned original Calendar_Item controls")
    xs = sorted({round(c["position"][0], 3) for c in cells})
    ys = sorted({round(c["position"][1], 3) for c in cells})
    if len(xs) != 7 or len(ys) != 6:
        raise ValueError("original month grid is not a 7x6 coordinate matrix")
    x_steps = [round(b-a, 3) for a,b in zip(xs, xs[1:])]
    y_steps = [round(b-a, 3) for a,b in zip(ys, ys[1:])]
    if len(set(x_steps)) != 1 or len(set(y_steps)) != 1:
        raise ValueError("original month grid spacing is not uniform")
    template = [clean_control(c) for c in grid_scene["controls"] if c.get("cell_owner_name") == "Calendar_Item_01"]
    header = [clean_control(c) for c in header_scene["controls"]]
    image_references = [
        {"scene": scene["file"], **reference}
        for scene in scenes for reference in scene.get("image_references", [])
    ]
    referenced_image_names = sorted({reference["name"] for reference in image_references})
    dynamic_image_stubs = sorted({
        control["scene_properties"]["Image Stub Name"]
        for scene in scenes for control in scene["controls"]
        if control.get("scene_properties", {}).get("Image Stub Name")
    })
    scene_inventory = []
    animation_markers = {}
    for scene in scenes:
        timeline_controls = [
            control for control in scene["controls"]
            if control.get("transform_properties", {}).get("Markers")
        ]
        scene_inventory.append({
            "file": scene["file"],
            "control_count": len(scene["controls"]),
            "image_reference_count": len(scene.get("image_references", [])),
            "timeline_control_count": len(timeline_controls),
        })
        for control in timeline_controls:
            animation_markers[scene["file"] + ":" + control["control_name"]] = (
                control["transform_properties"]["Markers"]
            )
    return {
        "source": "original HTC qHD M10 scenes",
        "renderer_status": "portable_42_cell_bitmap_renderer_implemented_full_m10_scene_pending",
        "month_grid": {
            "columns": 7, "rows": 6, "cell_count": 42,
            "cell_centers_x": xs, "cell_centers_y": ys,
            "horizontal_spacing": x_steps[0], "vertical_spacing": y_steps[0],
            "cells": cells, "template_controls": template,
        },
        "header_controls": header,
        # Preserve every decoded control from every original scene. The runtime
        # can bind the agenda and compact widgets to their actual M10 controls.
        "scene_controls": {
            scene["file"]: [clean_control(control) for control in scene["controls"]]
            for scene in scenes
        },
        "scene_inventory": scene_inventory,
        "image_references": image_references,
        "referenced_image_names": referenced_image_names,
        "dynamic_image_stubs": dynamic_image_stubs,
        "animation_markers": animation_markers,
    }

def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("input", type=Path, nargs="?", default=Path("docs/M10_TRANSFORM_PROPERTIES.json"))
    ap.add_argument("--json", type=Path, default=Path("build/reports/original-htc-month-scene-model.json"))
    ap.add_argument("--report", type=Path, default=Path("build/reports/original-htc-month-scene-model.md"))
    args = ap.parse_args()
    scenes = json.loads(args.input.read_text(encoding="utf-8"))
    model = export_model(scenes)
    args.json.parent.mkdir(parents=True, exist_ok=True)
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.json.write_text(json.dumps(model, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    grid = model["month_grid"]
    lines = [
        "# Original HTC month scene model", "",
        "Generated from the decoded, byte-preserved M10 source scenes. The Android app now has a separate portable bitmap renderer for the 42-cell month grid; this model export remains scene data and is not proof of a full Fusion-compatible renderer.", "",
        f'- Grid: {grid["columns"]} columns × {grid["rows"]} rows ({grid["cell_count"]} cells)',
        f'- Original cell-center spacing: {grid["horizontal_spacing"]} × {grid["vertical_spacing"]} scene units',
        f'- Header controls: {len(model["header_controls"])}',
        f'- First-cell controls: {len(grid["template_controls"])}',
        f'- Referenced external image names: {len(model["referenced_image_names"])}',
        f'- Dynamic image control stubs: {len(model["dynamic_image_stubs"])}',
        f'- Timeline controls across all scenes: {sum(x["timeline_control_count"] for x in model["scene_inventory"])}', "",
        "## Original first-cell control template", "",
        "| Control | Class | Position | Size | Font | String ID | Image stub | In frame / duration |",
        "|---|---|---|---|---|---:|---|---|",
    ]
    for c in grid["template_controls"]:
        lines.append(f'| {c["name"]} | {c["class"]} | {c["position"]} | {c["size"]} | {c["font"] or ""} | {c["string_id"] if c["string_id"] is not None else ""} | {c["image_stub"] or ""} | {c["in_frame"]} / {c["duration"]} |')
    lines += ["", "## Original scene inventory", "",
              "| Scene | Controls | Image references | Timeline controls |",
              "|---|---:|---:|---:|"]
    for scene in model["scene_inventory"]:
        lines.append(f'| {scene["file"]} | {scene["control_count"]} | {scene["image_reference_count"]} | {scene["timeline_control_count"]} |')
    lines += ["", "## Referenced external images and owning controls", "",
              "| Scene | Image | Control | Native class | Cell owner | Byte offset |",
              "|---|---|---|---|---|---|"]
    for ref in model["image_references"]:
        lines.append(f'| {ref["scene"]} | {ref["name"]} | {ref["control_name"] or ""} | {ref["native_class"] or ""} | {ref["cell_owner_name"] or ""} | {ref["offset"]} |')
    lines += ["", "## Dynamic image control stubs", ""]
    lines += [f"- `{name}`" for name in model["dynamic_image_stubs"]]
    lines += ["", "## Timeline markers across original scenes", "",
              "| Scene and control | Marker frame | Type | Name |",
              "|---|---:|---:|---|"]
    for control_name, markers in model["animation_markers"].items():
        for marker in markers:
            lines.append(f'| {control_name} | {marker["frame"]} | {marker["type"]} | {marker["name"]} |')
    lines += ["", "## Header controls", "", "| Control | Class | Position | Size | Text | Font | Image stub |", "|---|---|---|---|---|---|---|"]
    for c in model["header_controls"]:
        lines.append(f'| {c["name"]} | {c["class"]} | {c["position"]} | {c["size"]} | {c["string"] or ""} | {c["font"] or ""} | {c["image_stub"] or ""} |')
    args.report.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("Exported original HTC month scene: 42 cells, %d template controls, %d header controls" % (len(grid["template_controls"]), len(model["header_controls"])))

if __name__ == "__main__":
    main()
