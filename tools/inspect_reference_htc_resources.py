#!/usr/bin/env python3
"""Cross-check missing M10 image references against pinned HTC Sense ROM packages.

Reference packages are inspected read-only. Candidate files are copied to a
build-only evidence directory and are never added to the Android app
automatically: ROM provenance and visual compatibility must be reviewed first.
"""
from __future__ import annotations

import argparse
import hashlib
import io
import urllib.request
import zipfile
from collections import defaultdict
from pathlib import Path

SCENE_IMAGE_NAMES = (
    "calendar_4x1_icon.png",
    "calendar_btn_focus.png",
    "calendar_btn_press.png",
    "calendar_calendar_icon.png",
    "calender_header2.png",
    "common_divider_double.9.png",
    "common_footer.png",
    "common_header.png",
    "common_header_btn_focus.png",
    "common_header_btn_press.png",
    "common_header_btn_rest.png",
    "common_panel.9.png",
    "common_panel_gradient.png",
    "common_widget_btn_4x1_rest.png",
    "scrollbar_handle_vertical.9.png",
)
REFERENCE_COMMIT = "9ab16c8fad4a599ca4cd158b41cf1689762117a3"
PACKAGES = (
    {
        "name": "com.htc.resources.apk",
        "url": f"https://raw.githubusercontent.com/MiCode/patchrom_sensation/{REFERENCE_COMMIT}/stockrom/system/framework/com.htc.resources.apk",
        "git_blob": "e5405f8e8cdb4b33cd80182bb8c2930287c6f568",
        "size": 31168911,
    },
    {
        "name": "Rosie.apk",
        "url": f"https://raw.githubusercontent.com/MiCode/patchrom_sensation/{REFERENCE_COMMIT}/stockrom/system/app/Rosie.apk",
        "git_blob": "bf61821998810011e5cd4f40f861a097569c2b46",
        "size": 3747826,
    },
    {
        "name": "framework-res.apk",
        "url": f"https://raw.githubusercontent.com/MiCode/patchrom_sensation/{REFERENCE_COMMIT}/stockrom/system/framework/framework-res.apk",
        "git_blob": "97d01560e97c93b0c87f57451e254125b7f86f5e",
        "size": 10690313,
    },
    {
        "name": "SystemUI.apk",
        "url": f"https://raw.githubusercontent.com/MiCode/patchrom_sensation/{REFERENCE_COMMIT}/stockrom/system/app/SystemUI.apk",
        "git_blob": "234fe1b5ef3b78289c3c2c273fb2f76b3a4344e6",
        "size": 2021587,
    },
    {
        "name": "fusion.apk",
        "url": f"https://raw.githubusercontent.com/MiCode/patchrom_sensation/{REFERENCE_COMMIT}/stockrom/system/app/fusion.apk",
        "git_blob": "dfacfba88c41accc4da5346281eb194a24b203c2",
        "size": 10111493,
    },
    {
        "name": "htccalendarwidgets3d.apk",
        "url": f"https://raw.githubusercontent.com/MiCode/patchrom_sensation/{REFERENCE_COMMIT}/stockrom/system/app/htccalendarwidgets3d.apk",
        "git_blob": "ccb8971ac7731f8596772adaf86b3be791b03baf",
        "size": 1517071,
    },
    {
        "name": "Calendar.apk",
        "url": f"https://raw.githubusercontent.com/MiCode/patchrom_sensation/{REFERENCE_COMMIT}/stockrom/system/app/Calendar.apk",
        "git_blob": "aa04c8ef5a1136765de6a6477b62e9b9e6d37dd2",
        "size": 2014217,
    },
)


def git_blob_sha1(data: bytes) -> str:
    header = b"blob " + str(len(data)).encode("ascii") + b"\0"
    return hashlib.sha1(header + data).hexdigest()


def inventory_archive(data: bytes, wanted: tuple[str, ...] = SCENE_IMAGE_NAMES):
    matches = defaultdict(list)
    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        for entry in archive.namelist():
            basename = Path(entry).name.lower()
            if basename in {name.lower() for name in wanted}:
                matches[basename].append(entry)
        result = {}
        for name, paths in matches.items():
            paths.sort(key=lambda path: (
                not path.startswith("res/"),
                "drawable-port" not in path,
                len(path),
                path,
            ))
            chosen = paths[0]
            payload = archive.read(chosen)
            result[name] = {
                "path": chosen,
                "bytes": len(payload),
                "sha256": hashlib.sha256(payload).hexdigest(),
                "payload": payload,
                "duplicates": paths[1:],
            }
    return result


def download_package(package: dict) -> bytes:
    request = urllib.request.Request(
        package["url"], headers={"User-Agent": "HTC-Calendar-Widget-port-audit/1.0"}
    )
    with urllib.request.urlopen(request, timeout=120) as response:
        data = response.read()
    if len(data) != package["size"]:
        raise RuntimeError(
            f'{package["name"]}: size mismatch {len(data)} != {package["size"]}'
        )
    actual = git_blob_sha1(data)
    if actual != package["git_blob"]:
        raise RuntimeError(
            f'{package["name"]}: pinned Git blob mismatch {actual}'
        )
    return data


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=Path("build/reference-htc-resources"))
    parser.add_argument("--report", type=Path, default=Path("docs/REFERENCE_HTC_RESOURCE_CROSSCHECK.md"))
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)

    found = defaultdict(list)
    package_checks = []
    for package in PACKAGES:
        data = download_package(package)
        matches = inventory_archive(data)
        package_checks.append((package, len(data), hashlib.sha256(data).hexdigest()))
        for name, item in matches.items():
            target = args.output / package["name"].replace(".apk", "") / name
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(item.pop("payload"))
            item["local_path"] = str(target)
            found[name].append((package["name"], item))

    lines = [
        "# HTC Sense framework/Rosie resource cross-check",
        "",
        f"Reference ROM source: MiCode/patchrom_sensation commit {REFERENCE_COMMIT}.",
        "All seven reference packages are pinned by Git blob SHA-1 and exact byte length before inspection.",
        "Candidates are copied to a build-only evidence directory. They are not packaged into the port automatically because exact ROM provenance and visual compatibility with the supplied Calendar APK must be verified.",
        "",
        "## Package verification",
        "",
        "| Package | Bytes | SHA-256 | Git blob SHA-1 |",
        "|---|---:|---|---|",
    ]
    for package, size, digest in package_checks:
        lines.append(f'| {package["name"]} | {size} | {digest} | {package["git_blob"]} |')

    lines += [
        "",
        "## Exact-basename matches",
        "",
        "| Referenced image | Package | Archive path | Bytes | SHA-256 |",
        "|---|---|---|---:|---|",
    ]
    for name in SCENE_IMAGE_NAMES:
        for package_name, item in found.get(name.lower(), []):
            lines.append(
                f'| {name} | {package_name} | {item["path"]} | {item["bytes"]} | {item["sha256"]} |'
            )

    missing = [name for name in SCENE_IMAGE_NAMES if name.lower() not in found]
    lines += ["", "## Still unresolved", ""]
    lines += [f"- {name}" for name in missing] or ["All referenced basenames have at least one candidate."]
    lines += [
        "",
        "## Interpretation",
        "",
        "An exact filename match is a candidate, not proof that the file belongs to the exact Sense build used by the supplied Calendar APK. Landscape-only variants, duplicate-density variants and ROM-version differences must be reviewed before integration. No candidate is copied into app/src/main/res or app/src/main/assets by this script.",
        "",
    ]
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text("\n".join(lines), encoding="utf-8")
    print(f"reference_packages={len(package_checks)} matched_names={len(found)} missing_names={len(missing)}")
    for name in missing:
        print("UNRESOLVED: " + name)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
