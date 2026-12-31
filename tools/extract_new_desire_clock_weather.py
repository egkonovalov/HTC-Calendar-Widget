#!/usr/bin/env python3
"""Extract New Desire Launcher clock/weather implementation candidates."""
from pathlib import Path
import re, shutil, sys

root = Path(sys.argv[1])
out = Path(sys.argv[2])
out.mkdir(parents=True, exist_ok=True)
NL = chr(10)
terms = re.compile("weather|forecast|flip.?clock|clock.?widget|weather.?clock|clock|widget", re.I)
host_terms = re.compile(
    "IHostInterface|GraphicsDevice|DrawText|HorzAlignment|VertAlignment|"
    "LayoutICU|TextLayout|FxView|FxHost|FontLibrary|FxTextLabel", re.I
)

manifest = root / "AndroidManifest.xml"
if manifest.exists():
    shutil.copy2(manifest, out / "AndroidManifest.xml")

smali_roots = sorted(p for p in root.glob("smali*") if p.is_dir())
candidates = []
for smali_root in smali_roots:
    for f in smali_root.rglob("*.smali"):
        try:
            content = f.read_text(encoding="utf-8", errors="replace")
        except OSError:
            continue
        hits = sorted(set(m.group(0).lower() for m in terms.finditer(content)))
        host_hits = sorted(set(m.group(0).lower() for m in host_terms.finditer(content)))
        clock_candidate = any(("clock" in h or "weather" in h or "forecast" in h or "flip" in h) for h in hits)
        if not clock_candidate and not host_hits:
            continue
        rel = f.relative_to(root)
        dest = out / "classes" / rel
        dest.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(f, dest)
        constants = []
        for line_no, line in enumerate(content.splitlines(), 1):
            if "const-string" in line and terms.search(line):
                constants.append(f"{line_no}: {line.strip()[:240]}")
        candidates.append((str(rel), ",".join(hits + host_hits), constants))

# These short obfuscated model classes are directly referenced by the
# recovered aclock scene parser, but do not contain searchable clock strings.
required_smali = {"b.smali", "c.smali", "d.smali", "e.smali", "mn2.smali", "af0.smali",
                  "ar3.smali", "sw0.smali", "nm1.smali", "zq3.smali", "vi3.smali",
                  "qh1.smali", "uz1.smali", "loa0.smali", "Loa0.smali", "xg0.smali", "wg0.smali", "ui3.smali"}
for smali_root in smali_roots:
    for name in required_smali:
        source = smali_root / name
        if source.is_file():
            dest = out / "classes" / source.relative_to(root)
            dest.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(source, dest)

with (out / "CLASS_INVENTORY.md").open("w", encoding="utf-8") as w:
    w.write("# New Desire Launcher — clock/weather candidate classes" + NL * 2)
    w.write(f"Candidate smali classes extracted: {len(candidates)}" + NL * 2)
    for rel, hits, constants in sorted(candidates):
        w.write(f"## {rel}" + NL * 2 + f"- Signals: {hits}" + NL)
        for c in constants[:100]:
            w.write(f"- {c}" + NL)
        w.write(NL)

res = root / "res"
if res.exists():
    for f in res.rglob("*"):
        if not f.is_file():
            continue
        rel = f.relative_to(root)
        p = f.as_posix().lower()
        keep = (
            ("/layout" in p and f.suffix == ".xml")
            or ("/xml/" in p and f.suffix == ".xml")
            or ("/anim/" in p and f.suffix == ".xml")
            or ("/values" in p and f.name in {"strings.xml", "arrays.xml", "plurals.xml"})
            or (f.suffix.lower() in {".png", ".webp", ".jpg", ".gif"} and terms.search(f.name))
        )
        if keep:
            dest = out / "resources" / rel
            dest.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(f, dest)

assets = root / "assets"
if assets.exists():
    for f in assets.rglob("*"):
        if f.is_file() and terms.search(f.as_posix()):
            dest = out / "resources" / f.relative_to(root)
            dest.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(f, dest)

# The original provider localizes condition names from assets/lang/<locale>.txt.
lang_root = assets / "lang"
if lang_root.exists():
    for language in ("en", "ru", "de", "es", "fr"):
        language_file = lang_root / (language + ".txt")
        if language_file.is_file():
            dest = out / "resources" / "assets" / "lang" / language_file.name
            dest.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(language_file, dest)

# Inventory the actual New Desire AClock JSON scenes and their PNG dependencies.
import hashlib
import json
aclock_root = out / "resources" / "assets" / "aclock"
scene_inventory = []
all_textures = set()
missing_textures = []
if aclock_root.exists():
    for scene_path in sorted(aclock_root.glob("*.json")):
        scene = json.loads(scene_path.read_text(encoding="utf-8-sig"))
        layers = scene.get("layers", [])
        texture_names = sorted({str(layer.get("layer", "")) for layer in layers if layer.get("layer")})
        all_textures.update(texture_names)
        missing = [name for name in texture_names if not (aclock_root / name).is_file()]
        missing_textures.extend(scene_path.name + ":" + name for name in missing)
        scene_inventory.append({
            "file": scene_path.name,
            "scene": scene.get("scene", scene_path.stem),
            "layers": len(layers),
            "kinds": sorted({str(layer.get("kind", "unknown")) for layer in layers}),
            "textures": texture_names,
            "missing_textures": missing,
            "tilt": scene.get("tilt"),
            "sha256": hashlib.sha256(scene_path.read_bytes()).hexdigest(),
        })
inventory = {"scene_count": len(scene_inventory), "layer_count": sum(x["layers"] for x in scene_inventory),
             "unique_textures": len(all_textures), "missing_texture_count": len(missing_textures),
             "scenes": scene_inventory, "missing_textures": missing_textures}
(out / "ACLOCK_SCENE_ASSETS.json").write_text(json.dumps(inventory, indent=2, ensure_ascii=False) + chr(10), encoding="utf-8")
with (out / "ACLOCK_SCENE_ASSETS.md").open("w", encoding="utf-8") as report:
    report.write("# Original New Desire AClock scene assets" + chr(10) * 2)
    report.write("Scenes: " + str(inventory["scene_count"]) + "; layers: " + str(inventory["layer_count"]) +
                 "; unique textures: " + str(inventory["unique_textures"]) +
                 "; missing textures: " + str(inventory["missing_texture_count"]) + chr(10) * 2)
    report.write("| Scene | Layers | Tilt | Layer kinds | SHA-256 |" + chr(10) + "|---|---:|---:|---|---|" + chr(10))
    for item in scene_inventory:
        report.write("| " + item["file"] + " | " + str(item["layers"]) + " | " + str(item["tilt"]) +
                     " | " + ", ".join(item["kinds"]) + " | " + item["sha256"] + " |" + chr(10))
    if missing_textures:
        report.write(chr(10) + "## Missing textures" + chr(10) + chr(10))
        for item in missing_textures: report.write("- " + item + chr(10))

with (out / "SOURCE_SUMMARY.txt").open("w", encoding="utf-8") as w:
    w.write("APK decode root: " + str(root) + NL)
    w.write("Smali roots: " + ", ".join(str(x.name) for x in smali_roots) + NL)
    w.write(f"Candidate classes: {len(candidates)}" + NL)
    count = sum(1 for x in (out / "resources").rglob("*") if x.is_file()) if (out / "resources").exists() else 0
    w.write(f"Extracted resource files: {count}" + NL)
