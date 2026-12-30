#!/usr/bin/env python3
"""Build a conservative index linking HTC M10 timelines, markers, curves and nesting."""
from __future__ import annotations
import argparse, json, struct
from pathlib import Path
MARKER = 0x0E4A4722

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
        item = {"frame": frame, "type": kind, "name": name}
        if available < size:
            item.update({"declared_chars": chars, "truncated": True})
            out.append(item)
            return out if index == count - 1 and pos == len(raw) else []
        out.append(item)
    return out if pos == len(raw) else []

def build(properties, trees):
    result = []
    for scene, tree_scene in zip(properties, trees):
        by_offset = {int(c["offset"], 16): c for c in scene.get("controls", [])}
        ancestors = {}
        def walk(nodes, chain=()):
            for node in nodes:
                off = node["offset"]
                ancestors[off] = [by_offset[o].get("control_name") or by_offset[o].get("native_class") for o in chain if o in by_offset]
                walk(node.get("children", []), chain + (off,))
        walk(tree_scene.get("tree", []))
        timelines = []
        for control in scene.get("controls", []):
            if control.get("native_class") != "FxTimelineControl": continue
            props = control.get("scene_properties", {})
            entry = props.get("Markers")
            markers = decode_markers(entry) if entry else []
            playback = {}
            integer_fields = {"Enabled", "TimelineInFrame", "FramesPerSecond", "Frozen"}
            float_view_fields = {"TimelineDuration", "Duration", "PlaybackSpeed",
                                 "PlaybackMode", "PlaybackState"}
            for prop in ("Enabled", "TimelineInFrame", "TimelineDuration", "Duration",
                         "PlaybackSpeed", "PlaybackMode", "FramesPerSecond",
                         "PlaybackState", "Frozen"):
                entry = props.get(prop)
                if entry is not None:
                    word = int(entry.get("wrapper_tag", "0"), 16)
                    field = {
                        "wrapper_word_hex": "0x%08x" % word,
                        "raw_uint32": word,
                    }
                    if prop in integer_fields:
                        field["raw_type_note"] = "preserved as uint32; semantic type not inferred"
                    elif prop in float_view_fields:
                        field["float32_view"] = struct.unpack("<f", struct.pack("<I", word))[0]
                        field["raw_type_note"] = "float32 view only; runtime type/meaning unconfirmed"
                    playback[prop] = field
            curves = {}
            for prop, value in props.items():
                track = value.get("decoded_track")
                if track is not None:
                    samples = track.get("samples", [])
                    curves[prop] = {"key_count": len(samples), "first_frame": samples[0]["frame"] if samples else None,
                                    "last_key_frame": samples[-1]["frame"] if samples else None,
                                    "terminal_frame": track.get("terminal", {}).get("frame")}
            timelines.append({"name": control.get("control_name"), "offset": control.get("offset"),
                              "ancestors": ancestors.get(int(control["offset"], 16), []),
                              "markers": markers, "playback_fields": playback, "curves": curves})
        result.append({"scene": scene.get("file"), "timelines": timelines})
    return result

def render(graph):
    lines = ["# HTC M10 — восстановленная карта TimelineControl", "",
    "Индекс связывает FxTimelineControl с его маркерами, кривыми и фактической цепочкой вложенности из дерева M10. Недоказанная семантика PlaybackMode, PlaybackState, типов маркеров и интерполяции не назначается.", "",
    "## Правила связи", "",
    "- Маркеры и анимированные свойства относятся к тому же control record, в котором физически записаны.",
    "- Parent path — структурная вложенность из M10; сама по себе она не доказывает вызов или запуск дочернего таймлайна.",
    "- Неполное имя последнего маркера сохраняется с флагом truncated и исходной объявленной длиной.",
    "- Номера кадров и терминальные кадры берутся из декодированных исходных кривых.", ""]
    for scene in graph:
        lines += [f"## {scene['scene']}", "", "| Timeline control | Parent path (outer → inner) | Markers (frame/type/name) | Curves and raw playback fields |", "|---|---|---|---|"]
        for item in scene["timelines"]:
            parent = " → ".join(item["ancestors"]) or "root"
            marks = "; ".join(f"{m['frame']}/{m['type']}/{m['name']}" + (f" [truncated; declared {m['declared_chars']}]" if m.get("truncated") else "") for m in item["markers"]) or "—"
            curves = "; ".join(f"{k}: {v['key_count']} keys, terminal {v['terminal_frame']}" for k, v in item["curves"].items()) or "нет декодированных кривых"
            playback = "; ".join(
                f"{k}=raw {v['wrapper_word_hex']}" +
                (f", float32-view {v['float32_view']:g}" if "float32_view" in v else "")
                for k, v in item.get("playback_fields", {}).items()
            ) or "—"
            lines.append(f"| {item['name']} ({item['offset']}) | {parent} | {marks} | {curves}; playback: {playback} |")
        lines.append("")
    lines += ["## Подтверждённые связи и сценарные подсказки", "",
    "- В часовой сцене дерево явно группирует flip_minu / flip_ho → tile_flip_anim_* → top_* / bottom_*; внутри цифровых блоков повторяются отдельные timeline.fir и timeline.seco. Повторяющиеся имена имеют разные offsets и не являются одним объектом.",
    "- tile_all_ располагается внутри соответствующих цифровых блоков и содержит маркеры single / doub вместе с Rotation/Opacity (а в части экземпляров Position) кривыми.",
    "- Корневой timeline.tiltan содержит маркеры tilt_P и tilt; timeline.tile_flip_anim_* содержит маркер Flip. Коды типов 30/11 пока не расшифрованы.",
    "- Clock_weather_type содержит поддеревья timeline.info и timeline.weather_type; погодные текстовые элементы лежат под timeline.weather_type.",
    "- В погодной сцене четыре timeline.forecast_0N_fir имеют одинаковые последовательности Build → Idle → Exit и Build_L → Idle_L → Exit с собственными Rotation/Scale/Opacity кривыми.",
    "", "## Что ещё не восстановлено", "",
    "- Числовая семантика типов маркеров (11, 21, 30, 31 и др.) и точное поведение Build/Idle/Exit/Flip.",
    "- Сырые значения PlaybackMode, PlaybackState, FramesPerSecond, TimelineDuration и PlaybackSpeed извлекаются из wrapper tag; семантика enum и единицы измерения требуют подтверждения по native runtime.",
    "- Правила интерполяции (в том числе quaternion slerp) и внешние события, запускающие timeline.",
    "- Структурная вложенность восстановлена, но она не заменяет native Fusion FX runtime.", ""]
    return "\n".join(lines)

def main():
    p=argparse.ArgumentParser()
    p.add_argument("properties",type=Path); p.add_argument("--tree-json",required=True,type=Path)
    p.add_argument("--json",type=Path); p.add_argument("--report",type=Path)
    a=p.parse_args()
    graph=build(json.loads(a.properties.read_text(encoding="utf-8")),json.loads(a.tree_json.read_text(encoding="utf-8")))
    if a.json: a.json.write_text(json.dumps(graph,indent=2,ensure_ascii=False)+"\n",encoding="utf-8")
    report=render(graph)
    if a.report: a.report.write_text(report,encoding="utf-8")
    else: print(report)
if __name__=="__main__": main()
