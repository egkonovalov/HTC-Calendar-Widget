#!/usr/bin/env python3
"""Bounds-checked decoder for HTC liblz.so FastLZ level 1/2 blocks.

HTC's reference liblz.so exports DataCompressor::Decompress and
fastlz_decompress. This decoder implements the FastLZ block grammar; it does
not assume how compressed blocks are framed inside M10 texture records.
"""
from __future__ import annotations
import argparse
from pathlib import Path

class FastLZError(ValueError):
    pass

def decompress(data: bytes, max_output: int) -> bytes:
    if not data:
        raise FastLZError("empty FastLZ input")
    if max_output < 0:
        raise FastLZError("negative output limit")
    level = (data[0] >> 5) + 1
    if level not in (1, 2):
        raise FastLZError(f"unsupported FastLZ level {level}")
    ip = 1
    ctrl = data[0] & 31
    out = bytearray()

    def need(n: int, what: str) -> None:
        if n < 0 or ip + n > len(data):
            raise FastLZError(f"truncated {what} at input offset {ip}")

    def reserve(n: int) -> None:
        if n < 0 or len(out) + n > max_output:
            raise FastLZError("decompressed data exceeds output limit")

    while True:
        if ctrl >= 32:
            length = (ctrl >> 5) - 1
            offset = (ctrl & 31) << 8
            if length == 6:
                if level == 1:
                    need(1, "level-1 match length")
                    length += data[ip]
                    ip += 1
                else:
                    while True:
                        need(1, "level-2 match length")
                        code = data[ip]
                        ip += 1
                        length += code
                        if code != 255:
                            break
            need(1, "match offset")
            code = data[ip]
            ip += 1
            ref = len(out) - offset - code - 1
            length += 3
            if level == 2 and code == 255 and offset == (31 << 8):
                need(2, "far match offset")
                far_offset = (data[ip] << 8) | data[ip + 1]
                ip += 2
                ref = len(out) - far_offset - 8192 - 1
            if ref < 0:
                raise FastLZError("match refers before beginning of output")
            reserve(length)
            for _ in range(length):
                if ref >= len(out):
                    raise FastLZError("invalid forward match reference")
                out.append(out[ref])
                ref += 1
        else:
            count = ctrl + 1
            need(count, "literal run")
            reserve(count)
            out.extend(data[ip:ip + count])
            ip += count

        if ip >= len(data):
            break
        ctrl = data[ip]
        ip += 1
    return bytes(out)

def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("input", type=Path)
    ap.add_argument("output", type=Path)
    ap.add_argument("--max-output", type=int, required=True)
    args = ap.parse_args()
    source = args.input.read_bytes()
    decoded = decompress(source, args.max_output)
    args.output.write_bytes(decoded)
    print(f"decoded={len(decoded)} bytes level={(source[0] >> 5) + 1}")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
