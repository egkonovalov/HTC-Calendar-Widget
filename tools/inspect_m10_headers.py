#!/usr/bin/env python3
"""Validate the known outer header of HTC Sense M10 scene files.

This is deliberately a validator, not a decoder: the inner scene records and
embedded image codecs have not been reverse-engineered here.
"""
from __future__ import annotations

import argparse
import struct
import sys
from pathlib import Path

MAGIC = b"!01m"
SUPPORTED_VERSION = 2
HEADER_SIZE = 16


def inspect(path: Path) -> tuple[bool, str]:
    data = path.read_bytes()
    if len(data) < HEADER_SIZE:
        return False, f"too short: {len(data)} bytes (need at least {HEADER_SIZE})"
    magic = data[:4]
    version, declared_payload = struct.unpack_from("<II", data, 4)
    if magic != MAGIC:
        return False, f"unexpected magic {magic!r}"
    if version != SUPPORTED_VERSION:
        return False, f"unknown version {version}"
    expected_payload = len(data) - HEADER_SIZE
    if declared_payload != expected_payload:
        return False, (
            f"length mismatch: header says {declared_payload}, "
            f"actual payload is {expected_payload}"
        )
    return True, (
        f"OK: version={version}, file={len(data)}, "
        f"payload={declared_payload}; inner scene remains undecoded"
    )


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("paths", nargs="+", type=Path, help="M10 files or directories")
    args = parser.parse_args()
    files: list[Path] = []
    for item in args.paths:
        if item.is_dir():
            files.extend(sorted(item.rglob("*.m10")))
        elif item.is_file():
            files.append(item)
        else:
            print(f"ERROR {item}: not found", file=sys.stderr)
    if not files:
        parser.error("no input files found")
    failures = 0
    for path in files:
        try:
            ok, message = inspect(path)
        except OSError as exc:
            ok, message = False, str(exc)
        print(f"{'PASS' if ok else 'FAIL'} {path}: {message}")
        failures += not ok
    print(f"Checked {len(files)} file(s); failures: {failures}")
    return 1 if failures else 0


if __name__ == "__main__":
    raise SystemExit(main())
