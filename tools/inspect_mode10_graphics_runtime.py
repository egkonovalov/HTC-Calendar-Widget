#!/usr/bin/env python3
"""Inspect the HTC mode10 graphics backends for camera and projection behavior."""
from __future__ import annotations

import hashlib
import re
import subprocess
import tempfile
import urllib.request
from pathlib import Path

BASE = "https://raw.githubusercontent.com/MiCode/patchrom_sensation/9ab16c8fad4a599ca4cd158b41cf1689762117a3/stockrom/system/lib/"
LIBRARIES = [
    "libmode10GLES20.so",
    "libmode10Graphics_alpha.so",
    "libmode10_alpha.so",
    "libmode10_wallpapers.so",
]
SYMBOL_FILTER = re.compile(
    r"Camera|GraphicsDevice|Renderer|Render|Projection|Viewport|Matrix|Depth|"
    r"Surface|FxView|FxHost|OpenGL|GLES|Frustum|Clip|Fov|ViewMatrix|"
    r"ProjectionMatrix|Shader|Framebuffer|Texture",
    re.I,
)
STRING_FILTER = re.compile(
    r"camera|projection|viewport|depth|frustum|clip|fov|render|surface|"
    r"matrix|gles|opengl|shader|framebuffer",
    re.I,
)
FOCUS_SYMBOLS = re.compile(
    r"CameraGL2|GraphicsDeviceGL2.*(Initialize|Get2DCamera|GetViewMatrix|GetProjectionMatrix|"
    r"GetActiveCamera|PushCamera|PopCamera|SetViewport|SetDepthTestEnabled|GetViewportMatrix|GetModelViewMatrix)|"
    r"TimelineGL2.*(InternalRender|RenderToFramebuffer|Render|PreRenderChildren|PostRenderChildren)|"
    r"SpriteGL2.*(InternalRender|GetShader|GetClippedVertices|RenderAntialias|GetTransformedExtents)|"
    r"TextureGL2.*(PreRender|PostRender|GetGLTexture|CreateGLTexture)|"
    r"ShaderProgramGL2.*(SetSampler|SetParameter)|SpriteBatcher.*(BeginBatch|EndBatch)|"
    r"NinePatchSpriteGL2.*(InternalRender|GetClippedVertices)",
    re.I,
)


def run(args: list[str], path: str) -> str:
    p = subprocess.run(args + [path], text=True, stdout=subprocess.PIPE,
                       stderr=subprocess.STDOUT, check=False)
    return p.stdout


def inspect_library(name: str) -> list[str]:
    url = BASE + name
    with urllib.request.urlopen(url, timeout=60) as response:
        data = response.read()
    sha256 = hashlib.sha256(data).hexdigest()
    git_blob = hashlib.sha1(
        b"blob " + str(len(data)).encode() + b"\0" + data
    ).hexdigest()

    with tempfile.TemporaryDirectory(prefix="htc-graphics-") as td:
        path = Path(td) / name
        path.write_bytes(data)
        header = run(["readelf", "-h"], str(path))
        dynamic = run(["readelf", "-d"], str(path))
        symbols = run(["readelf", "-Ws"], str(path))
        strings = subprocess.run(
            ["strings", "-a", "-n", "4", str(path)],
            text=True, stdout=subprocess.PIPE, check=False
        ).stdout

        selected = []
        symbol_inventory = []
        seen = set()
        for line in symbols.splitlines():
            fields = line.split()
            if len(fields) < 8 or fields[3] != "FUNC":
                continue
            symbol = fields[-1]
            if not SYMBOL_FILTER.search(symbol):
                continue
            address = int(fields[1], 16) & ~1
            size = int(fields[2], 10)
            if size <= 0 or size > 12000 or address in seen:
                continue
            seen.add(address)
            symbol_inventory.append(line)
            if len(selected) >= 180 and not FOCUS_SYMBOLS.search(symbol):
                continue
            dis = subprocess.run(
                ["arm-linux-gnueabi-objdump", "-d", "-C", "-M", "force-thumb",
                 f"--start-address=0x{address:x}",
                 f"--stop-address=0x{address + size:x}", str(path)],
                text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                check=False,
            ).stdout
            selected.append(
                f"### {symbol} (0x{address:x}, {size} bytes, {fields[4]})\n{dis.strip()}"
            )

        matched_strings = [line for line in strings.splitlines()
                           if STRING_FILTER.search(line)]
    return [
        f"## {name}",
        "",
        f"- Source: {url}",
        f"- Bytes: {len(data)}",
        f"- SHA-256: {sha256}",
        f"- Git blob SHA-1: {git_blob}",
        "",
        "### ELF header",
        header.strip(),
        "",
        "### Dynamic dependencies",
        dynamic.strip(),
        "",
        "### Camera/render/projection-related function symbols (including LOCAL)",
        "\n".join(symbol_inventory),
        "",
        "### Selected function disassembly",
        "\n\n".join(selected),
        "",
        "### Matching native strings",
        "\n".join(matched_strings[:1200]),
        "",
    ]


def main() -> int:
    report = [
        "# HTC mode10 graphics backend: camera/projection audit",
        "",
        "Libraries are downloaded from the pinned MiCode/patchrom_sensation commit. "
        "Only static inspection is performed; binaries are not copied into the Android adapter.",
        "",
    ]
    for name in LIBRARIES:
        report.extend(inspect_library(name))
    target = Path("docs/MODE10_GRAPHICS_BACKEND_REPORT.md")
    target.write_text("\n".join(report), encoding="utf-8")
    print(f"Inspected {len(LIBRARIES)} pinned HTC graphics libraries; report: {target}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
