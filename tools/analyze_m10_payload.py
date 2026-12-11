#!/usr/bin/env python3
"""Collect reproducible statistics for opaque HTC Sense M10 scene payloads.

This is an analysis aid, not an M10 decoder. It never modifies input files and
does not label unknown fields as offsets, pointers, compression, or scene nodes.
"""
from __future__ import annotations

import argparse
import collections
import hashlib
import math
import struct
from pathlib import Path

MAGIC = b"!01m"
HEADER_SIZE = 16
KNOWN_SIGNATURES = {
    b"\x89PNG\r\n\x1a\n": "PNG",
    b"\xff\xd8\xff": "JPEG",
    b"DDS ": "DDS",
    b"BM": "BMP",
    b"PK\x03\x04": "ZIP",
    b"\x1f\x8b\x08": "GZIP",
}


def entropy(data: bytes) -> float:
    if not data:
        return 0.0
    counts = collections.Counter(data)
    n = len(data)
    return -sum((v / n) * math.log2(v / n) for v in counts.values())


def inspect(path: Path, window: int) -> None:
    data = path.read_bytes()
    print(f"\n## {path}")
    print(f"size={len(data)} sha256={hashlib.sha256(data).hexdigest()}")
    if len(data) < HEADER_SIZE or data[:4] != MAGIC:
        print("header=unrecognized (expected !01m)")
        return

    version, payload_len = struct.unpack_from("<II", data, 4)
    print(f"header.magic=!01m version={version} declared_payload={payload_len}")
    print(f"header_length_matches={payload_len == len(data) - HEADER_SIZE}")
    print("header_words=" + " ".join(
        f"0x{off:02x}:{struct.unpack_from('<I', data, off)[0]:08x}"
        for off in range(0x0c, HEADER_SIZE, 4)
    ))

    payload = data[HEADER_SIZE:]
    print(f"payload_entropy={entropy(payload):.4f} bits/byte")
    print(f"payload_zero_fraction={payload.count(0) / max(1, len(payload)):.4f}")

    hits = []
    for signature, label in KNOWN_SIGNATURES.items():
        start = 0
        while True:
            offset = payload.find(signature, start)
            if offset < 0:
                break
            hits.append((offset + HEADER_SIZE, label))
            start = offset + 1
    print("known_signatures=" + (", ".join(f"{name}@0x{off:x}" for off, name in hits[:40]) or "none"))

    print("window_entropy (payload-relative offset, entropy):")
    for off in range(0, len(payload), window):
        chunk = payload[off:off + window]
        print(f"  0x{off:08x} {entropy(chunk):.4f}")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("paths", nargs="+", type=Path)
    parser.add_argument("--window", type=int, default=4096)
    args = parser.parse_args()
    if args.window < 256:
        parser.error("--window must be at least 256 bytes")

    files: list[Path] = []
    for item in args.paths:
        if item.is_dir():
            files.extend(sorted(item.rglob("*.m10")))
        elif item.is_file():
            files.append(item)
        else:
            print(f"WARNING: not found: {item}")
    if not files:
        parser.error("no M10 files found")
    for path in files:
        inspect(path, args.window)
    print("\nInterpretation: entropy and signature scans are clues only; neither proves a codec.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
