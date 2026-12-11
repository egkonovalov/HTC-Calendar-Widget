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
        "font": props.get("FontID"),
        "font_color": finite_vec(props.get("Color"), 4),
        "font_shadow": props.get("Shadow"),
        "font_shadow_opacity": props.get("ShadowOpacity"),
        "string": props.get("String"),
        "string_id": props.get("StringID"),
        "image_stub": scene.get("Image Stub Name"),
        "scale_type": scene.get("Scale Type"),
        "in_frame": props.get("InFrame"),
        "duration": props.get("Duration"),
        "markers": props.get("Markers", []),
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
    return {
        "source": "original HTC qHD M10 scenes",
        "renderer_status": "geometry_and_control_bindings_recovered_renderer_not_implemented",
        "month_grid": {
            "columns": 7, "rows": 6, "cell_count": 42,
            "cell_centers_x": xs, "cell_centers_y": ys,
            "horizontal_spacing": x_steps[0], "vertical_spacing": y_steps[0],
            "cells": cells, "template_controls": template,
        },
        "header_controls": header,
        "unresolved_image_stubs": sorted({c["image_stub"] for c in template + header if c["image_stub"]}),
        "animation_markers": {
            c["name"]: c["markers"] for c in template + header if c["markers"]
        },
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
    args.json.write_text(json.dumps(model, ensure_ascii=False, indent=2) + "\\n", encoding="utf-8")
    grid = model["month_grid"]
    lines = [
        "# Original HTC month scene model", "",
        "Generated from the decoded, byte-preserved M10 source scenes. This report records geometry and control bindings only; it is not proof of a functioning Fusion-compatible renderer.", "",
        f'- Grid: {grid["columns"]} columns × {grid["rows"]} rows ({grid["cell_count"]} cells)',
        f'- Original cell-center spacing: {grid["horizontal_spacing"]} × {grid["vertical_spacing"]} scene units',
        f'- Header controls: {len(model["header_controls"])}',
        f'- First-cell controls: {len(grid["template_controls"])}',
        f'- Unresolved image stubs: {len(model["unresolved_image_stubs"])}', "",
        "## Original first-cell control template", "",
        "| Control | Class | Position | Size | Font | String ID | Image stub | In frame / duration |",
        "|---|---|---|---|---|---:|---|---|",
    ]
    for c in grid["template_controls"]:
        lines.append(f'| {c["name"]} | {c["class"]} | {c["position"]} | {c["size"]} | {c["font"] or ""} | {c["string_id"] if c["string_id"] is not None else ""} | {c["image_stub"] or ""} | {c["in_frame"]} / {c["duration"]} |')
    lines += ["", "## Unresolved image stubs", ""]
    lines += [f"- `{name}`" for name in model["unresolved_image_stubs"]]
    lines += ["", "## Header controls", "", "| Control | Class | Position | Size | Text | Font | Image stub |", "|---|---|---|---|---|---|---|"]
    for c in model["header_controls"]:
        lines.append(f'| {c["name"]} | {c["class"]} | {c["position"]} | {c["size"]} | {c["string"] or ""} | {c["font"] or ""} | {c["image_stub"] or ""} |')
    args.report.write_text("\\n".join(lines) + "\\n", encoding="utf-8")
    print("Exported original HTC month scene: 42 cells, %d template controls, %d header controls" % (len(grid["template_controls"]), len(model["header_controls"])))

if __name__ == "__main__":
    main()
