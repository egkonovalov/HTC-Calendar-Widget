#!/usr/bin/env python3
"""Resolve M10 v2 dynamic-image names to exact same-basename HTC APK textures only."""
from __future__ import annotations
import argparse, hashlib, json, re, zipfile
from pathlib import Path

EXTENSIONS={".png",".pn",".jpg",".jpeg",".bmp",".webp"}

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
    resolved=[]; unresolved=[]; ambiguous=[]; near_matches=[]
    for folded,item in sorted(wanted.items()):
        name=item["name"]
        if name in texture_map:
            continue
        matches=[]
        for apk_path in args.apk:
            with zipfile.ZipFile(apk_path) as archive:
                for entry in archive.namelist():
                    path=Path(entry)
                    if path.suffix.casefold() not in EXTENSIONS:
                        continue
                    requested=Path(name)
                    exact=(path.name.casefold()==folded) if requested.suffix else (path.stem.casefold()==folded)
                    if not exact:
                        continue
                    if not entry.startswith(("res/drawable/","res/drawable-hdpi/","res/drawable-xhdpi/",
                                             "res/drawable-mdpi/","assets/")):
                        continue
                    payload=archive.read(entry)
                    matches.append((apk_path,entry,payload,hashlib.sha256(payload).hexdigest()))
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
                        if not entry.startswith(("res/drawable/","res/drawable-hdpi/","res/drawable-xhdpi/",
                                                 "res/drawable-mdpi/","assets/")):
                            continue
                        if re.sub(r"[^a-z0-9]","",path.stem.casefold())==normalized:
                            candidates.append(f"{apk_path.name}:{entry}")
            if candidates:
                near_matches.append({"control":name,"candidates":sorted(set(candidates))})
            continue
        hashes={item[3] for item in matches}
        if len(hashes)>1:
            ambiguous.append({"control":name,"candidates":[f"{x[0].name}:{x[1]}" for x in matches]})
            continue
        # Byte-identical density/package duplicates are safe; prefer drawable-hdpi.
        matches.sort(key=lambda x:(0 if "drawable-hdpi" in x[1] else 1,x[0].name,x[1]))
        apk_path,entry,payload,digest=matches[0]
        dest_name=Path(entry).name
        destination=args.output/dest_name
        if destination.exists() and hashlib.sha256(destination.read_bytes()).hexdigest()!=digest:
            destination=args.output/(digest[:12]+"_"+dest_name)
            dest_name=destination.name
        destination.write_bytes(payload)
        texture_map[name]={
            "asset":"htc_textures/"+dest_name,
            "source_apk":apk_path.name,
            "source_apk_entry":entry,
            "mapping_note":"exact case-insensitive basename match for original M10 v2 FxDynamicImage control name",
            "sha256":digest,
            "scenes":sorted(item["scenes"]),
        }
        resolved.append(name)
    map_path.write_text(json.dumps(texture_map,indent=2,ensure_ascii=False)+"\n",encoding="utf-8")
    report={"dynamic_image_names":len(wanted),"resolved":resolved,"unresolved":unresolved,
            "ambiguous":ambiguous,"near_matches":near_matches}
    (args.output/"m10-v2-texture-resolution.json").write_text(
        json.dumps(report,indent=2,ensure_ascii=False)+"\n",encoding="utf-8")
    print(f"v2_dynamic_image_names={len(wanted)} exact_resolved={len(resolved)} "
          f"unresolved={len(unresolved)} ambiguous={len(ambiguous)} "
          f"near_matches={len(near_matches)}")
    if ambiguous:
        print("ambiguous exact-basename matches were deliberately not selected")

if __name__=="__main__":
    main()
