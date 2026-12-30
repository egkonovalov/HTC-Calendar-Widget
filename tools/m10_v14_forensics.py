#!/usr/bin/env python3
"""Conservative forensic inventory for HTC Fusion M10 v14 (not a decoder)."""
from __future__ import annotations
import argparse, collections, json, struct
from pathlib import Path
MAGIC=b"!01m"
TAGS={0x7c8bed89:"container candidate",0x72aa706b:"metadata candidate",0x150a8d11:"value candidate",0x7c8d30e7:"factory node candidate",0x7c8558dc:"nested node candidate",0x22c58b2a:"property entry candidate",0x7d51be77:"property bag candidate"}
def inspect_bytes(data:bytes, filename:str="<memory>")->dict:
    if len(data)<16 or data[:4]!=MAGIC: raise ValueError(f"{filename}: invalid M10 header")
    version,w8,w12=struct.unpack_from("<III",data,4); found={}
    for tag,label in TAGS.items():
        needle=struct.pack("<I",tag); offsets=[]; pos=data.find(needle,16)
        while pos>=0: offsets.append(pos); pos=data.find(needle,pos+1)
        found[f"0x{tag:08x}"]={"label":label,"count":len(offsets),"aligned_count":sum(x%4==0 for x in offsets),"first_offsets":[f"0x{x:x}" for x in offsets[:32]]}
    return {"file":filename,"file_size":len(data),"version":version,"header_word_8":w8,"header_word_12":w12,"header_hex":data[:16].hex(),"payload_size":len(data)-16,"legacy_v2_compatible":version==2 and (w8>>4)==len(data)-16,"status":"v14-framing-unresolved" if version==14 else ("legacy-v2-candidate" if version==2 else "unknown-version"),"known_tag_occurrences":found}
def markdown(items):
    lines=["# HTC M10 v14 forensic inventory","","This is not a scene decoder. Header fields are recorded verbatim; known tag byte patterns are counted with offsets. A hit is not treated as a validated record boundary, class, property, or animation. The legacy v2 parser remains separate.","","| File | Bytes | Version | Header word 8 | Header word 12 | Status |","|---|---:|---:|---:|---:|---|"]
    for x in items:
        lines.append(f'| {x["file"]} | {x["file_size"]} | {x["version"]} | 0x{x["header_word_8"]:08x} | 0x{x["header_word_12"]:08x} | {x["status"]} |')
        lines += ["",f'## {x["file"]}',"",f'- Header: `{x["header_hex"]}`',f'- Payload after 16-byte header: {x["payload_size"]} bytes',"","| Tag | Candidate meaning (unverified) | Hits | 4-byte aligned | First offsets |","|---|---|---:|---:|---|"]
        for tag,d in x["known_tag_occurrences"].items(): lines.append(f'| {tag} | {d["label"]} | {d["count"]} | {d["aligned_count"]} | {", ".join(d["first_offsets"])} |')
        lines.append("")
    return "\n".join(lines)
def main():
    p=argparse.ArgumentParser(); p.add_argument("paths",nargs="+",type=Path); p.add_argument("--json",type=Path); p.add_argument("--report",type=Path); a=p.parse_args()
    files=[]
    for path in a.paths: files.extend(sorted(path.rglob("*.m10")) if path.is_dir() else [path])
    if not files: raise SystemExit("no M10 files supplied")
    items=[inspect_bytes(f.read_bytes(),f.name) for f in files]; report=markdown(items); print(report)
    for path,content in ((a.json,json.dumps(items,indent=2)),(a.report,report)):
        if path: path.parent.mkdir(parents=True,exist_ok=True); path.write_text(content,encoding="utf-8")
if __name__=="__main__": main()
