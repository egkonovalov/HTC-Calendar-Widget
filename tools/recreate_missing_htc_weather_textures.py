#!/usr/bin/env python3
"""Rebuild the six unavailable HTC M10 weather textures as documented substitutes.

These are deterministic, transparent RGBA procedural assets. They are not claimed
to be recovered HTC artwork; the source audit found no exact files in the packages.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import math
import random
import struct
import zlib
from pathlib import Path

SIZE = 256
NAMES = (
    "cloud_08.png",
    "raindrop_roll.png",
    "raindrop_roll_streak.png",
    "showers_03.png",
    "showers_05.png",
    "showers_06.png",
)
SCENES = {
    "cloud_08.png": ["s_38.m10", "s_40.m10"],
    "raindrop_roll.png": ["s_41.m10", "s_42.m10"],
    "raindrop_roll_streak.png": ["s_41.m10", "s_42.m10"],
    "showers_03.png": ["s_12.m10", "s_15.m10", "s_16.m10", "s_18.m10", "s_26.m10", "s_39.m10", "s_40.m10", "s_41.m10", "s_42.m10"],
    "showers_05.png": ["s_12.m10", "s_15.m10", "s_16.m10", "s_18.m10", "s_26.m10", "s_39.m10", "s_40.m10", "s_41.m10", "s_42.m10"],
    "showers_06.png": ["s_12.m10", "s_15.m10", "s_16.m10", "s_18.m10", "s_26.m10", "s_39.m10", "s_40.m10", "s_41.m10", "s_42.m10"],
}


def png_bytes(pixels: list[tuple[int, int, int, int]]) -> bytes:
    raw = bytearray()
    for y in range(SIZE):
        raw.append(0)
        for x in range(SIZE):
            raw.extend(pixels[y * SIZE + x])
    def chunk(kind: bytes, data: bytes) -> bytes:
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xffffffff)
    return (b"\x89PNG\r\n\x1a\n"
            + chunk(b"IHDR", struct.pack(">IIBBBBB", SIZE, SIZE, 8, 6, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(bytes(raw), 9))
            + chunk(b"IEND", b""))


def blank() -> list[tuple[int, int, int, int]]:
    return [(0, 0, 0, 0)] * (SIZE * SIZE)


def over(pixels, x, y, rgba):
    if not (0 <= x < SIZE and 0 <= y < SIZE):
        return
    i = y * SIZE + x
    r, g, b, a = rgba
    if a <= 0:
        return
    pr, pg, pb, pa = pixels[i]
    out_a = a + pa * (255 - a) // 255
    if out_a == 0:
        return
    # Clamp channel values: integer alpha rounding can otherwise produce 256.
    pixels[i] = (
        min(255, (r * a + pr * pa * (255 - a) // 255) // out_a),
        min(255, (g * a + pg * pa * (255 - a) // 255) // out_a),
        min(255, (b * a + pb * pa * (255 - a) // 255) // out_a),
        min(255, out_a),
    )


def cloud_texture():
    pixels = blank()
    # Soft overlapping cloud lobes with a cool shaded underside.
    lobes = [(72, 139, 49, 39), (111, 112, 52, 54), (158, 126, 54, 47),
             (196, 145, 34, 30), (132, 151, 79, 29)]
    for y in range(55, 204):
        for x in range(24, 235):
            best = 0.0
            for cx, cy, rx, ry in lobes:
                d = math.sqrt(((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2)
                if d < 1.0:
                    best = max(best, (1.0 - d) ** 0.62)
            if best:
                shade = max(0.0, min(1.0, (y - 70) / 150))
                alpha = int(220 * best)
                color = (int(222 - 38 * shade), int(235 - 37 * shade), int(246 - 34 * shade), alpha)
                over(pixels, x, y, color)
    return pixels


def stroke(pixels, x0, y0, x1, y1, radius, color):
    minx = max(0, int(min(x0, x1) - radius - 1))
    maxx = min(SIZE - 1, int(max(x0, x1) + radius + 1))
    miny = max(0, int(min(y0, y1) - radius - 1))
    maxy = min(SIZE - 1, int(max(y0, y1) + radius + 1))
    dx, dy = x1 - x0, y1 - y0
    denom = dx * dx + dy * dy or 1.0
    for y in range(miny, maxy + 1):
        for x in range(minx, maxx + 1):
            t = max(0.0, min(1.0, ((x - x0) * dx + (y - y0) * dy) / denom))
            dist = math.hypot(x - (x0 + t * dx), y - (y0 + t * dy))
            if dist <= radius + 0.75:
                fade = max(0.0, min(1.0, radius + 0.75 - dist))
                r, g, b, a = color
                over(pixels, x, y, (r, g, b, int(a * fade)))


def rain_texture(kind: str):
    pixels = blank()
    seed = {"raindrop_roll.png": 8103, "raindrop_roll_streak.png": 8104,
            "showers_03.png": 803, "showers_05.png": 805, "showers_06.png": 806}[kind]
    rng = random.Random(seed)
    if kind == "raindrop_roll.png":
        count, length, radius, alpha = 24, (8, 20), (1.5, 3.2), 170
    elif kind == "raindrop_roll_streak.png":
        count, length, radius, alpha = 17, (28, 62), (0.8, 1.7), 125
    elif kind == "showers_03.png":
        count, length, radius, alpha = 30, (9, 24), (0.8, 1.8), 125
    elif kind == "showers_05.png":
        count, length, radius, alpha = 19, (18, 37), (1.0, 2.1), 145
    else:
        count, length, radius, alpha = 42, (5, 15), (0.65, 1.4), 110
    for _ in range(count):
        x = rng.uniform(8, 248)
        y = rng.uniform(4, 252)
        run = rng.uniform(*length)
        width = rng.uniform(*radius)
        drift = run * rng.uniform(0.16, 0.31)
        a = rng.randint(max(35, alpha - 45), alpha)
        # Pale blue highlight with a subtle translucent edge.
        stroke(pixels, x, y, x - drift, y + run, width,
               (177, 218, 245, a))
        if kind == "raindrop_roll.png":
            stroke(pixels, x + 1.0, y, x - drift + 1.0, y + run, max(0.45, width * 0.28),
                   (235, 248, 255, min(220, a + 35)))
    return pixels


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", type=Path, required=True, help="htc_textures asset directory")
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    map_path = args.output / "texture-map.json"
    texture_map = json.loads(map_path.read_text(encoding="utf-8")) if map_path.exists() else {}
    generators = {
        "cloud_08.png": cloud_texture,
        "raindrop_roll.png": lambda: rain_texture("raindrop_roll.png"),
        "raindrop_roll_streak.png": lambda: rain_texture("raindrop_roll_streak.png"),
        "showers_03.png": lambda: rain_texture("showers_03.png"),
        "showers_05.png": lambda: rain_texture("showers_05.png"),
        "showers_06.png": lambda: rain_texture("showers_06.png"),
    }
    for name in NAMES:
        payload = png_bytes(generators[name]())
        (args.output / name).write_bytes(payload)
        key = name[:-4]
        texture_map[key] = {
            "asset": "htc_textures/" + name,
            "source_apk": "RECONSTRUCTED",
            "source_apk_entry": None,
            "mapping_note": "procedurally reconstructed transparent substitute; not original HTC artwork",
            "sha256": hashlib.sha256(payload).hexdigest(),
            "scenes": SCENES[name],
        }
    map_path.write_text(json.dumps(texture_map, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    report = {
        "status": "reconstructed_substitutes",
        "original_source_found": False,
        "assets": [{"name": n, "sha256": texture_map[n[:-4]]["sha256"], "scenes": SCENES[n]} for n in NAMES],
    }
    (args.output / "reconstructed-weather-textures.json").write_text(
        json.dumps(report, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print("reconstructed_weather_textures=" + str(len(NAMES)))


if __name__ == "__main__":
    main()
