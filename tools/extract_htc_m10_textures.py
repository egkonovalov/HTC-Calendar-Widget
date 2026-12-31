#!/usr/bin/env python3
"""Extract HTC Mode10 texture resources referenced by original M10 scenes."""
from __future__ import annotations

import argparse
import json
import re
import zipfile
from collections import defaultdict
from pathlib import Path

TEXTURE_PATTERNS = (
    (re.compile(rb"(?:[\x20-\x7e]\x00){3,}"), "utf-16le"),
    (re.compile(rb"(?:\x00[\x20-\x7e]){3,}"), "utf-16be"),
)
IMAGE_SUFFIXES = (".png", ".pn", ".jpg", ".jpeg", ".webp", ".qtc")
ALIASES = {
    # The clock M10 scene uses legacy per-widget names; the original HTC
    # resource APK supplies the shared Sense weather-panel artwork.
    "clock_weather_panel.png": ("res/drawable-hdpi/common_weather_panel.png", "original HTC shared weather-panel background"),
    "clock_weather_panel_l.png": ("res/drawable-hdpi/common_weather_panel.png", "original HTC shared weather-panel background used by landscape scene"),
    "clock_weather_panel_s.png": ("res/drawable-hdpi/common_weather_panel.png", "original HTC shared weather-panel background scaled by compact scene"),
    "clock_weather_panel_s_l.png": ("res/drawable-hdpi/common_weather_panel.png", "original HTC shared weather-panel background scaled by compact landscape scene"),
    "common_footer_update.png": ("res/drawable-hdpi/common_update_footer.9.png", "original HTC update footer nine-patch"),
    "common_footer_update_land.png": ("res/drawable-hdpi/common_update_footer.9.png", "original HTC update footer nine-patch used by landscape scene"),
    "icon_indicator_location_l.png": ("res/drawable-hdpi/icon_indicator_location.png", "original HTC location indicator icon reused by landscape scene"),
    "weather_arrow_widget.png": ("res/drawable-hdpi/weather_arrow.png", "original HTC weather arrow asset"),
    "raw8_Lens_Flare2.png": ("res/drawable/gl_lens_flare2.png", "name alias inferred from HTC resource table"),
    "mirage_lightyellow.png": ("res/drawable/gl_mirage_lightyellow.png", "name alias inferred from HTC resource table"),
    "common_footer_update.pn": ("res/drawable-hdpi/common_update_footer.9.png", "footer resource alias; visual equivalence not yet proven"),
    "common_divider_double_dark.9.pn": ("res/drawable-hdpi/common_divider_double.9.png", "divider resource alias; dark variant equivalence not yet proven"),
}
for weather_id in (*range(1, 9), *range(11, 27), *range(29, 45), *range(51, 55)):
    resource = f"res/drawable-hdpi/common_m_weather_{weather_id:02d}.png"
    note = "matching HTC weather condition ID in the medium icon resource family"
    ALIASES[f"weather_m_{weather_id:02d}.png"] = (resource, note)
    ALIASES[f"weather_m_{weather_id:02d}.pn"] = (resource, note)
SUPPLEMENTAL = (
    re.compile(r"common_digit_(?:[0-9]|colon)\.png$", re.I),
    re.compile(r"common_[ms]_weather_\d+\.png$", re.I),
    re.compile(r"common_2x2_weather_\d+\.png$", re.I),
)


def scene_texture_names(paths: list[Path]) -> dict[str, list[str]]:
    refs: dict[str, list[str]] = defaultdict(list)
    for path in paths:
        raw = path.read_bytes()
        for pattern, encoding in TEXTURE_PATTERNS:
            for match in pattern.finditer(raw):
                if match.start() & 1:
                    continue
                try:
                    value = match.group().decode(encoding).rstrip("\x00").strip()
                except UnicodeDecodeError:
                    continue
                if value.lower().endswith(IMAGE_SUFFIXES):
                    reference = f"{path.name}@0x{match.start():x}"
                    refs[value].append(reference)
                    if re.fullmatch(r"weather_m_\d{2}\.png", value, re.I):
                        refs[value[:-4] + ".pn"].append(reference)
    return dict(sorted(refs.items(), key=lambda item: item[0].lower()))


def extract(apk_paths: list[Path], scene_paths: list[Path], output: Path, candidate_output: Path | None = None) -> dict:
    refs = scene_texture_names(scene_paths)
    output.mkdir(parents=True, exist_ok=True)
    archives = [(path, zipfile.ZipFile(path)) for path in apk_paths]
    try:
        indexes = [
            (path, archive, {name.lower(): name for name in archive.namelist()})
            for path, archive in archives
        ]
        extracted = {}
        unmatched = []
        near_matches = []
        for requested in refs:
            candidates = []
            alias = ALIASES.get(requested)
            if alias:
                candidates.append((alias[0], alias[1]))
            if requested.lower().endswith(".pn"):
                base = requested[:-3]
                candidates.extend([
                    (f"res/drawable-hdpi/{base}.9.png", "same basename .pn to .9.png candidate"),
                    (f"res/drawable-hdpi/{base}.png", "same basename .pn to .png candidate"),
                    (f"res/drawable/{base}.png", "same basename .pn to drawable PNG candidate"),
                ])
            else:
                candidates.extend([
                    (f"res/drawable-hdpi/{requested}", "exact basename in drawable-hdpi"),
                    (f"res/drawable/{requested}", "exact basename in drawable"),
                    (f"res/raw/{requested}", "exact basename in raw"),
                ])
                if requested.lower().endswith(".png"):
                    base = requested[:-4]
                    candidates.extend([
                        (f"res/drawable-hdpi/{base}.pn", "same basename PNG to HTC .pn texture"),
                        (f"{base}.pn", "same basename PNG to HTC .pn texture"),
                        (f"res/drawable-hdpi/{base}.9.png", "same basename nine-patch candidate"),
                        (f"{base}.9.png", "same basename nine-patch APK entry"),
                    ])
            chosen = None
            for apk_path, archive, lower_to_name in indexes:
                for candidate, reason in candidates:
                    actual = lower_to_name.get(candidate.lower())
                    if actual:
                        chosen = (apk_path, archive, actual, reason)
                        break
                if chosen:
                    break
                # Some HTC releases place the same named image under density-
                # specific or asset folders not covered by the old fixed paths.
                wanted = {Path(candidate).name.lower() for candidate, _reason in candidates}
                actual = next((entry for entry in archive.namelist()
                               if Path(entry).name.lower() in wanted), None)
                if actual:
                    chosen = (apk_path, archive, actual, "exact basename in APK entry")
                    break
            if not chosen:
                unmatched.append(requested)
                requested_stem = Path(requested).stem.casefold()
                candidates = []
                for apk_path, archive, _lower_to_name in indexes:
                    for entry in archive.namelist():
                        path = Path(entry)
                        if path.suffix.lower() not in IMAGE_SUFFIXES:
                            continue
                        if path.stem.casefold() == requested_stem:
                            candidates.append(f"{apk_path.name}:{entry}")
                related = []
                requested_tokens = set(re.findall(r"[a-z0-9]+", requested_stem))
                for apk_path, archive, _lower_to_name in indexes:
                    for entry in archive.namelist():
                        path = Path(entry)
                        if path.suffix.lower() not in IMAGE_SUFFIXES:
                            continue
                        if not (entry.startswith("res/") or entry.startswith("assets/")):
                            continue
                        candidate_tokens = set(re.findall(r"[a-z0-9]+", path.stem.casefold()))
                        overlap = len(requested_tokens & candidate_tokens)
                        if overlap >= 2 or (len(requested_tokens) == 1 and overlap == 1):
                            related.append((overlap, f"{apk_path.name}:{entry}"))
                ranked = sorted(set(related), key=lambda item: (-item[0], item[1]))
                if candidates or ranked:
                    near_matches.append({
                        "requested": requested,
                        "exact_stem_candidates": sorted(set(candidates)),
                        "related_image_candidates": [entry for _score, entry in ranked[:80]],
                    })
                continue
            apk_path, archive, actual, reason = chosen
            data = archive.read(actual)
            dest_name = Path(actual).name
            (output / dest_name).write_bytes(data)
            extracted[requested] = {
                "asset": f"htc_textures/{dest_name}",
                "source_apk": apk_path.name,
                "source_apk_entry": actual,
                "mapping_note": reason,
                "references": refs[requested],
            }

        supplemental = []
        for apk_path, archive, _lower_to_name in indexes:
            for entry in archive.namelist():
                if not entry.startswith(("res/drawable-hdpi/", "res/drawable/")):
                    continue
                if not entry.lower().endswith(".png"):
                    continue
                base = Path(entry).name
                if not any(pattern.fullmatch(base) for pattern in SUPPLEMENTAL):
                    continue
                if base in {Path(x["source_apk_entry"]).name for x in extracted.values()}:
                    continue
                dest = output / base
                if not dest.exists():
                    dest.write_bytes(archive.read(entry))
                    supplemental.append({
                        "asset": f"htc_textures/{base}",
                        "source_apk": apk_path.name,
                        "source_apk_entry": entry,
                    })
                extracted.setdefault(base, {
                    "asset": f"htc_textures/{base}",
                    "source_apk": apk_path.name,
                    "source_apk_entry": entry,
                    "mapping_note": "supplemental HTC digit/weather texture",
                    "references": [],
                })

        if candidate_output is not None:
            candidate_output.mkdir(parents=True, exist_ok=True)
            candidate_index = []
            for request_index, item in enumerate(near_matches):
                candidates = (item.get("exact_stem_candidates", [])
                              + item.get("related_image_candidates", []))
                for candidate_index_number, source in enumerate(candidates[:30]):
                    apk_name, entry = source.split(":", 1)
                    archive = next((archive for path, archive in archives
                                    if path.name == apk_name), None)
                    if archive is None or entry not in archive.namelist():
                        continue
                    payload = archive.read(entry)
                    digest = __import__("hashlib").sha256(payload).hexdigest()[:10]
                    dest_name = f"{request_index:02d}_{candidate_index_number:02d}_{Path(entry).stem}_{digest}{Path(entry).suffix}"
                    (candidate_output / dest_name).write_bytes(payload)
                    candidate_index.append({
                        "requested": item["requested"],
                        "source_apk": apk_name,
                        "source_entry": entry,
                        "file": dest_name,
                    })
            (candidate_output / "candidate-index.json").write_text(
                json.dumps(candidate_index, indent=2, ensure_ascii=False) + "\n",
                encoding="utf-8")

        manifest = {
            "source_apks": [path.name for path in apk_paths],
            "source_apk": apk_paths[0].name,
            "scene_files": [str(path) for path in scene_paths],
            "requested_texture_names": refs,
            "resolved": extracted,
            "unresolved": unmatched,
            "near_matches": near_matches,
            "supplemental_assets": supplemental,
        }
        (output / "texture-map.json").write_text(
            json.dumps(extracted, indent=2, ensure_ascii=False) + "\n", encoding="utf-8"
        )
        (output / "texture-manifest.json").write_text(
            json.dumps(manifest, indent=2, ensure_ascii=False) + "\n", encoding="utf-8"
        )
        lines = [
            "# HTC M10 texture extraction",
            "",
            f"- Source APKs: {', '.join(path.name for path in apk_paths)}",
            f"- Requested names: {len(refs)}",
            f"- Resolved (including supplemental): {len(extracted)}",
            f"- Unresolved: {len(unmatched)}",
            f"- Supplemental common digits/weather icons: {len(supplemental)}",
            "",
            "| M10 resource name | Extracted APK resource | Mapping note |",
            "|---|---|---|",
        ]
        for requested, info in extracted.items():
            lines.append(f"| {requested} | {info['source_apk_entry']} | {info['mapping_note']} |")
        for requested in unmatched:
            lines.append(f"| {requested} | — | not found; no alias guessed |")
        if near_matches:
            lines.extend(["", "## Related image candidates requiring manual visual verification", ""])
            for item in near_matches:
                candidates = item.get("exact_stem_candidates", []) + item.get("related_image_candidates", [])
                lines.append(f"- {item['requested']}: {', '.join(candidates[:80])}")
        (output / "texture-report.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
        return manifest
    finally:
        for _path, archive in archives:
            archive.close()


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apk", required=True, type=Path, nargs="+")
    parser.add_argument("--scenes", required=True, type=Path, nargs="+")
    parser.add_argument("--output", required=True, type=Path)
    parser.add_argument("--candidate-output", type=Path,
                        help="optional directory for related unresolved image candidates")
    args = parser.parse_args()
    scene_paths = []
    for path in args.scenes:
        scene_paths.extend(sorted(path.rglob("*.m10")) if path.is_dir() else [path])
    if not scene_paths:
        raise SystemExit("no M10 scene files supplied")
    manifest = extract(args.apk, scene_paths, args.output, args.candidate_output)
    print(f"scenes={len(scene_paths)} requested={len(manifest['requested_texture_names'])} "
          f"resolved={len(manifest['resolved'])} unresolved={len(manifest['unresolved'])}")


if __name__ == "__main__":
    main()
