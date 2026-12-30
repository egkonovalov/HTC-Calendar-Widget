#!/usr/bin/env python3
"""Build a conservative index linking HTC M10 timelines, markers, curves and nesting."""
from __future__ import annotations
import argparse, json, struct
from pathlib import Path

MARKER = 0x0E4A4722
PLAYBACK_MODES = {-1: "NOT_SET", 0: "STOP_AT_END", 1: "LOOPING", 2: "PING_PONG"}
MARKER_TYPE_EVIDENCE = {
    0: "ampm_marker_family", 1: "weather_position_or_visibility_marker_family",
    5: "digit_single_double_switch", 11: "playback_event_family",
    21: "forecast_exit_family", 30: "clock_tilt_marker_family",
    31: "forecast_build_family",
}
MARKER_NAME_ACTION = {
    "Build": "forecast_build", "Build_L": "forecast_build_alternate",
    "Idle": "forecast_idle", "Idle_L": "forecast_idle_alternate",
    "Exit": "forecast_exit", "Flip": "clock_digit_flip",
    "tilt_P": "clock_tilt_prepare", "tilt": "clock_tilt",
    "single": "digit_single", "doub": "digit_double",
    "position_1": "weather_label_layout_1",
    "position_2": "weather_label_layout_2",
    "position_3": "weather_label_layout_3",
    "both_on": "weather_layers_enable", "bottom_off": "weather_bottom_layer_disable",
}

def decode_markers(entry):
    raw = bytes.fromhex(entry.get("payload_hex", ""))
    if len(raw) < 8 or struct.unpack_from("<I", raw)[0] != MARKER: return []
    count = struct.unpack_from("<I", raw, 4)[0]
    if count > 256: return []
    pos, out = 8, []
    for index in range(count):
        if pos + 12 > len(raw): return []
        frame, kind, chars = struct.unpack_from("<III", raw, pos); pos += 12
        if chars > 2048: return []
        size = chars * 2
        available = min(size, len(raw) - pos) & ~1
        name = raw[pos:pos + available].decode("utf-16le", errors="replace").rstrip("\x00")
        pos += available
        item = {"frame": frame, "type": kind, "name": name,
                "type_evidence": MARKER_TYPE_EVIDENCE.get(kind, "unmapped")}
        if name in MARKER_NAME_ACTION:
            item["action_hint"] = MARKER_NAME_ACTION[name]
        if available < size:
            item.update({"declared_chars": chars, "truncated": True})
            out.append(item)
            return out if index == count - 1 and pos == len(raw) else []
        out.append(item)
    return out if pos == len(raw) else []

def _playback_field(prop, entry):
    word = int(entry.get("wrapper_tag", "0"), 16)
    field = {"wrapper_word_hex": "0x%08x" % word, "raw_uint32": word}
    if prop == "PlaybackMode":
        value = struct.unpack("<f", struct.pack("<I", word))[0]
        field["float32_view"] = value
        if value.is_integer() and int(value) in PLAYBACK_MODES:
            field["fusion_fx_mode_value"] = int(value)
            field["fusion_fx_mode"] = PLAYBACK_MODES[int(value)]
            field["mode_evidence"] = "confirmed by original com.htc.fusion.fx.FxPlaybackMode enum"
        else:
            field["raw_type_note"] = "no confirmed enum mapping"
    elif prop in {"TimelineInFrame", "FramesPerSecond", "Frozen", "Enabled"}:
        field["raw_type_note"] = "preserved as uint32; runtime semantics not inferred here"
    else:
        field["float32_view"] = struct.unpack("<f", struct.pack("<I", word))[0]
        field["raw_type_note"] = "float32 view only; units/runtime meaning not confirmed"
        if prop == "PlaybackState" and field["float32_view"] == 30.0:
            field["correlation_candidate"] = "FxTimeMapFunction.EASE_OUT_ELASTIC (30)"
            field["correlation_status"] = "candidate only; serialized property mapping unconfirmed"
    return field

def build(properties, trees):
    result = []
    tree_by_name = {item.get("file"): item for item in trees}
    for scene in properties:
        tree_scene = tree_by_name.get(scene.get("file"), {})
        by_offset = {int(c["offset"], 16): c for c in scene.get("controls", [])}
        ancestor_controls = {}
        def walk(nodes, chain=()):
            for node in nodes:
                off = node["offset"]
                ancestor_controls[off] = [
                    {"offset": "0x%x" % o, "name": by_offset[o].get("control_name"),
                     "native_class": by_offset[o].get("native_class")}
                    for o in chain if o in by_offset
                ]
                walk(node.get("children", []), chain + (off,))
        walk(tree_scene.get("tree", []))
        timelines, timeline_by_offset = [], {}
        for control in scene.get("controls", []):
            props = control.get("scene_properties", {})
            if (control.get("native_class") not in {"FxTimelineControl", "FxSceneContainer", "FxCellSceneContainer"}
                    and "Markers" not in props):
                continue
            markers = decode_markers(props["Markers"]) if props.get("Markers") else []
            playback = {
                prop: _playback_field(prop, props[prop])
                for prop in ("Enabled", "TimelineInFrame", "TimelineDuration", "Duration",
                             "PlaybackSpeed", "PlaybackMode", "FramesPerSecond",
                             "PlaybackState", "Frozen") if prop in props
            }
            curves, tracks = {}, {}
            for prop, value in props.items():
                track = value.get("decoded_track")
                if track is None: continue
                samples = track.get("samples", [])
                curves[prop] = {
                    "key_count": len(samples),
                    "first_frame": samples[0]["frame"] if samples else None,
                    "last_key_frame": samples[-1]["frame"] if samples else None,
                    "terminal_frame": track.get("terminal", {}).get("frame"),
                }
                tracks[prop] = {"samples": samples, "terminal": track.get("terminal", {})}
            offset = int(control["offset"], 16)
            item = {
                "name": control.get("control_name"), "offset": control.get("offset"),
                "ancestors": [x["name"] or x["native_class"] for x in ancestor_controls.get(offset, [])],
                "ancestor_controls": ancestor_controls.get(offset, []),
                "parent_timeline": None, "child_timelines": [],
                "markers": markers, "playback_fields": playback,
                "curves": curves, "tracks": tracks,
            }
            timeline_by_offset[offset] = item
            timelines.append(item)
        for item in timelines:
            parent = next((a for a in reversed(item["ancestor_controls"])
                           if a["native_class"] == "FxTimelineControl"), None)
            if parent:
                item["parent_timeline"] = {"name": parent["name"], "offset": parent["offset"]}
                parent_item = timeline_by_offset.get(int(parent["offset"], 16))
                if parent_item:
                    parent_item["child_timelines"].append(
                        {"name": item["name"], "offset": item["offset"]})
        result.append({"scene": scene.get("file"), "timelines": timelines})
    return result

def render(graph):
    lines = [
        "# HTC M10 — связанная карта TimelineControl", "",
        "Карта связывает контролы по фактическим offset-ам M10, вложенность, маркеры и декодированные кривые. Структурный parent не считается доказательством автоматического запуска дочернего таймлайна.", "",
        "## Подтверждённые правила", "",
        "- PlaybackMode декодируется как float32-view; исходный wrapper word 0x3f800000 даёт значение 1, сопоставленное с LOOPING по enum оригинального Fusion FX.",
        "- PlaybackState=30.0 коррелирует с EASE_OUT_ELASTIC=30, но mapping не подтверждён и остаётся только кандидатом.",
        "- frame_delta_to_next задаёт расстояние до следующего ключа; это не easing-код.",
        "- Маркеры Build/Idle/Exit, Flip, tilt и position_N получают action hints по именам. Числовые типы сохраняются как наблюдаемые семейства, а не универсальные enum-названия.",
        "- Полные декодированные ключи и terminal metadata сохраняются в JSON tracks для будущего renderer/runtime.", ""
    ]
    for scene in graph:
        lines += [f"## {scene['scene']}", "",
                  "| Timeline | Parent timeline | Child timelines | Markers | Curves | Playback |",
                  "|---|---|---|---|---|---|"]
        for item in scene["timelines"]:
            parent = item["parent_timeline"]["name"] if item["parent_timeline"] else "root / non-timeline parent"
            children = ", ".join(x["name"] or x["offset"] for x in item["child_timelines"]) or "—"
            marks = "; ".join(f"{m['frame']}:{m['name']} [type {m['type']}; {m.get('action_hint', m['type_evidence'])}]"
                              for m in item["markers"]) or "—"
            curves = "; ".join(f"{k} {v['key_count']} keys→{v['terminal_frame']}" for k, v in item["curves"].items()) or "—"
            mode = item["playback_fields"].get("PlaybackMode", {})
            playback = mode.get("fusion_fx_mode", mode.get("wrapper_word_hex", "—"))
            lines.append(f"| {item['name']} ({item['offset']}) | {parent} | {children} | {marks} | {curves} | {playback} |")
        lines.append("")
    lines += [
        "## Связанные сценарии", "",
        "- Forecast: маркеры на четырёх forecast_0N_fir задают последовательность Build → Idle → Exit, затем Build_L → Idle_L → Exit. Это подтверждённые точки событий, но не доказательство автоматического вызова между разными timeline controls.",
        "- Clock flip: tile_flip_anim_* содержит маркер Flip; цифровые дочерние группы содержат tile_all_ с single/doub и кривыми вращения/прозрачности. Это связывает визуальную анимацию с переключением digit-layout.",
        "- Tilt: timeline.tiltan содержит tilt_P и tilt; weather label layout переключается маркерами position_1/2/3.",
        "", "## Что ещё не доказано", "",
        "- Кто именно вызывает Build/Idle/Exit и Flip, и какие параметры оригинальный widget передаёт каждому вызову — нужны точные call-sites из HtcClock3DWidget.",
        "- PlaybackState, PlaybackSpeed, Duration, TimelineDuration и заголовочное поле 40 пока не имеют подтверждённой сериализационной семантики.",
        "- Интерполяция кривых между ключами (linear/easing, quaternion slerp) требует сверки с оригинальным native implementation.",
        "- M10 дерево и Fusion FX API восстановлены как данные/контракт; это ещё не исполняемый Android 16 renderer.", ""
    ]
    return "\n".join(lines)

def main():
    p = argparse.ArgumentParser()
    p.add_argument("properties", type=Path)
    p.add_argument("--tree-json", required=True, type=Path)
    p.add_argument("--json", type=Path)
    p.add_argument("--report", type=Path)
    a = p.parse_args()
    graph = build(json.loads(a.properties.read_text(encoding="utf-8")),
                  json.loads(a.tree_json.read_text(encoding="utf-8")))
    if a.json:
        a.json.write_text(json.dumps(graph, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    report = render(graph)
    if a.report:
        a.report.write_text(report, encoding="utf-8")
    else:
        print(report)

if __name__ == "__main__":
    main()
