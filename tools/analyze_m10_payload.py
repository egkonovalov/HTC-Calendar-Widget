#!/usr/bin/env python3
"""Inspect HTC Sense M10 containers without guessing at the opaque payload."""
from __future__ import annotations
import argparse, collections, hashlib, math, struct
from pathlib import Path
MAGIC=b"!01m"; SUPPORTED_VERSION=2; HEADER_SIZE=16
KNOWN_SIGNATURES={b"\x89PNG\r\n\x1a\n":"PNG",b"\xff\xd8\xff":"JPEG",b"DDS ":"DDS",b"BM":"BMP",b"PK\x03\x04":"ZIP",b"\x1f\x8b\x08":"GZIP"}
def entropy(data: bytes) -> float:
    if not data:return 0.0
    counts=collections.Counter(data); n=len(data)
    return -sum((v/n)*math.log2(v/n) for v in counts.values())
def parse_header(data: bytes) -> dict[str,int]:
    """Parse only confirmed HTC M10 v2 outer-header fields."""
    if len(data)<HEADER_SIZE: raise ValueError("truncated M10 header")
    if data[:4]!=MAGIC: raise ValueError("unrecognized M10 magic")
    version,encoded=struct.unpack_from("<II",data,4)
    if version!=SUPPORTED_VERSION: raise ValueError(f"unsupported M10 version: {version}")
    payload_len=encoded>>4; flags=encoded&0xf; actual=len(data)-HEADER_SIZE
    if payload_len!=actual: raise ValueError(f"M10 payload length mismatch: header={payload_len}, actual={actual}")
    return {"version":version,"encoded_length":encoded,"payload_length":payload_len,"length_flags":flags,"metadata_word":struct.unpack_from("<I",data,12)[0]}
def inspect(path:Path,window:int=4096)->None:
    data=path.read_bytes(); print(f"\n## {path}\nsize={len(data)} sha256={hashlib.sha256(data).hexdigest()}")
    try:h=parse_header(data)
    except ValueError as exc: print(f"header=invalid ({exc})"); return
    print(f"header.magic=!01m version={h['version']} encoded_length=0x{h['encoded_length']:08x} length_flags=0x{h['length_flags']:x} declared_payload={h['payload_length']}")
    print(f"header_length_matches={h['payload_length']==len(data)-HEADER_SIZE} metadata_word_0c=0x{h['metadata_word']:08x}")
    payload=data[HEADER_SIZE:]; print(f"payload_entropy={entropy(payload):.4f} bits/byte zero_fraction={payload.count(0)/max(1,len(payload)):.4f}")
    hits=[]
    for sig,label in KNOWN_SIGNATURES.items():
        pos=0
        while True:
            pos=payload.find(sig,pos)
            if pos<0:break
            hits.append((pos+HEADER_SIZE,label)); pos+=1
    print("known_signatures="+(", ".join(f"{name}@0x{off:x}" for off,name in hits[:40]) or "none"))
    for off in range(0,len(payload),window): print(f"window 0x{off:08x}: entropy={entropy(payload[off:off+window]):.4f}")
def main()->int:
    ap=argparse.ArgumentParser(description=__doc__); ap.add_argument("paths",nargs="+",type=Path); ap.add_argument("--window",type=int,default=4096); a=ap.parse_args()
    if a.window<256:ap.error("--window must be at least 256 bytes")
    files=[]
    for p in a.paths:
        if p.is_dir():files.extend(sorted(p.rglob("*.m10")))
        elif p.is_file():files.append(p)
        else:print(f"WARNING: not found: {p}")
    if not files:ap.error("no M10 files found")
    for p in files:inspect(p,a.window)
    print("\nHeader parsing is confirmed; entropy/signature scans do not decode the scene graph or prove a codec.")
    return 0
if __name__=="__main__":raise SystemExit(main())
