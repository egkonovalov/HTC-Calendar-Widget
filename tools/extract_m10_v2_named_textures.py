#!/usr/bin/env python3
"""Resolve M10 v2 dynamic-image names to exact HTC APK textures or audited aliases."""
from __future__ import annotations
import argparse, hashlib, json, re, zipfile
from pathlib import Path

EXTENSIONS={".png",".pn",".jpg",".jpeg",".bmp",".webp"}

# The M10 control labels below are not the APK resource filenames. Each alias
# is backed by the exact resource present in the original HTC com.htc.resources
# APK; no nearest-name or visual-similarity fallback is used.
HTC_RESOURCE_ALIASES = {
    "sun 2": "sun.png",
    "sun 3": "sun.png",
    "sun 4": "sun.png",
    "cloud_1": "cloud_01.png",
    "cloud_7": "cloud_07.png",
    "raw8_Lens_Flare2.png": "gl_lens_flare2.png",
    "mirage_lightyellow.png": "gl_mirage_lightyellow.png",
    "lighting_01": "lightning_01.png",
    "rain 2": "rain.png",
    "leaf_01": "windy_leaf_01.png",
    "leaf_04": "windy_leaf_04.png",
    "haze (130%) 2": "haze.png",
    "wave_01": "wave01.png",
    "shower_01": "showers_01.png",
    "sleet": "hailstone_sleet.png",
    "fall_sleet.png": "snow_sleet.png",
}

def candidate_names(name: str) -> list[str]:
    """Return exact source name first, followed only by an audited HTC alias."""
    alias = HTC_RESOURCE_ALIASES.get(name)
    return [name] if alias is None else [name, alias]

def find_matches(name: str, apk_paths: list[Path]):
    matches=[]
    for candidate in candidate_names(name):
        folded=candidate.casefold()
        requested=Path(candidate)
        for apk_path in apk_paths:
            with zipfile.ZipFile(apk_path) as archive:
                for entry in archive.namelist():
                    path=Path(entry)
                    if path.suffix.casefold() not in EXTENSIONS:
                        continue
                    exact=(path.name.casefold()==folded) if requested.suffix else (path.stem.casefold()==folded)
                    if not exact or not (entry.startswith("res/") or entry.startswith("assets/")):
                        continue
                    payload=archive.read(entry)
                    matches.append((apk_path,entry,payload,hashlib.sha256(payload).hexdigest(),candidate))
        if matches:
            break
    return matches

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--scenes",type=Path,required=True)
    parser.add_argument("--apk",type=Path,nargs="+",required=True)
    parser.add_argument("--output",type=Path,required=True)
    args=parser.parse_args()
    data=json.loads(args.scenes.read_text(encoding="utf-8"))
    wanted={}
    for scene in data.get("scenes",[]):
        for control in scene.get("controls",[]):
            if control.get("native_class")!="FxDynamicImage":
                continue
            name=(control.get("control_name") or "").strip()
            if name:
                wanted.setdefault(name.casefold(),{"name":name,"scenes":set()})["scenes"].add(scene.get("file",""))
    args.output.mkdir(parents=True,exist_ok=True)
    map_path=args.output/"texture-map.json"
    texture_map=json.loads(map_path.read_text(encoding="utf-8")) if map_path.exists() else {}
    resolved=[]; unresolved=[]; ambiguous=[]; near_matches=[]; alias_resolved=[]
    for folded,item in sorted(wanted.items()):
        name=item["name"]
        if name in texture_map:
            continue
        matches=find_matches(name,args.apk)
        if not matches:
            unresolved.append(name)
            normalized=re.sub(r"[^a-z0-9]","",name.casefold())
            candidates=[]
            for apk_path in args.apk:
                with zipfile.ZipFile(apk_path) as archive:
                    for entry in archive.namelist():
                        path=Path(entry)
                        if path.suffix.casefold() not in EXTENSIONS:
                            continue
                        if not (entry.startswith("res/drawable") or entry.startswith("assets/")):
                            continue
                        if re.sub(r"[^a-z0-9]","",path.stem.casefold())==normalized:
                            candidates.append(f"{apk_path.name}:{entry}")
            if candidates:
                near_matches.append({"control":name,"candidates":sorted(set(candidates))})
            continue
        hashes={match[3] for match in matches}
        if len(hashes)>1:
            ambiguous.append({"control":name,"candidates":[f"{x[0].name}:{x[1]}" for x in matches]})
            continue
        matches.sort(key=lambda x:(0 if "drawable-hdpi" in x[1] else 1,x[0].name,x[1]))
        apk_path,entry,payload,digest,candidate=matches[0]
        dest_name=Path(entry).name
        destination=args.output/dest_name
        if destination.exists() and hashlib.sha256(destination.read_bytes()).hexdigest()!=digest:
            destination=args.output/(digest[:12]+"_"+dest_name)
            dest_name=destination.name
        destination.write_bytes(payload)
        used_alias=(candidate!=name)
        texture_map[name]={
            "asset":"htc_textures/"+dest_name,
            "source_apk":apk_path.name,
            "source_apk_entry":entry,
            "mapping_note":("explicit audited HTC resource alias: "+candidate
                            if used_alias else
                            "exact case-insensitive basename match for original M10 v2 FxDynamicImage control name"),
            "sha256":digest,
            "scenes":sorted(item["scenes"]),
        }
        resolved.append(name)
        if used_alias:
            alias_resolved.append({"control":name,"resource":entry,"alias":candidate})
    map_path.write_text(json.dumps(texture_map,indent=2,ensure_ascii=False)+"\n",encoding="utf-8")
    report={"dynamic_image_names":len(wanted),
            "mapped_total":len(wanted)-len(unresolved)-len(ambiguous),
            "newly_resolved":len(resolved),"resolved":resolved,"alias_resolved":alias_resolved,
            "unresolved":unresolved,"ambiguous":ambiguous,"near_matches":near_matches}
    (args.output/"m10-v2-texture-resolution.json").write_text(
        json.dumps(report,indent=2,ensure_ascii=False)+"\n",encoding="utf-8")
    print(f"v2_dynamic_image_names={len(wanted)} resolved={len(resolved)} "
          f"aliases={len(alias_resolved)} unresolved={len(unresolved)} ambiguous={len(ambiguous)}")
    if ambiguous:
        print("ambiguous exact-resource matches were deliberately not selected")

if __name__=="__main__":
    main()
