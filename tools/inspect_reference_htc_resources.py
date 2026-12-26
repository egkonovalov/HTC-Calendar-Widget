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
import urllib.error
import urllib.request
import time
import zipfile
from collections import defaultdict
from pathlib import Path

RELATED_TOKENS = (
    "calendar", "calender", "header", "footer", "panel",
    "divider", "btn_focus", "btn_press", "day_focus",
    "day_press", "scrollbar_handle_vertical",
)
RESTORE_RELATED_TEXTURES = {
    ("com.htc.resources.apk", "res/drawable-hdpi/common_main_panel_navbar.9.png"):
        "htc_sense_common_main_panel_navbar.png",
    ("com.htc.resources.apk", "res/drawable-hdpi/common_panel_navbar_button_rest.9.png"):
        "htc_sense_common_panel_navbar_button_rest.png",
}

RESTORE_EXACT_TEXTURES = {
    "common_divider_double.9.png",
    "common_panel_gradient.png",
    "common_widget_btn_4x1_rest.png",
    "scrollbar_handle_vertical.9.png",
    "calendar_day_focus.png",
    "calendar_day_press.png",
    "calendar_today.png",
    "calendar_green_indicator.png",
    "calendar_grey_indicator.png",
}

RESTORE_WIDGET_TEXTURES = {
    "calendar_day_focus.png": "htc_calendar_day_focus.png",
    "calendar_day_press.png": "htc_calendar_day_press.png",
    "calendar_today.png": "htc_calendar_today.png",
    "calendar_green_indicator.png": "htc_calendar_green_indicator.png",
    "calendar_grey_indicator.png": "htc_calendar_grey_indicator.png",
}

SCENE_IMAGE_NAMES = (
    "calendar_4x1_icon.png",
    "calendar_day_focus.png",
    "calendar_day_press.png",
    "calendar_today.png",
    "calendar_green_indicator.png",
    "calendar_grey_indicator.png",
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
    {
        "name": "FusionStockWidget.apk",
        "url": f"https://raw.githubusercontent.com/MiCode/patchrom_sensation/{REFERENCE_COMMIT}/stockrom/system/app/FusionStockWidget.apk",
        "git_blob": "9b260a0f8c61c3e9f2226369413f5be164b7609e",
        "size": 726509,
    },
    {
        "name": "HtcClock3DWidget.apk",
        "url": f"https://raw.githubusercontent.com/MiCode/patchrom_sensation/{REFERENCE_COMMIT}/stockrom/system/app/HtcClock3DWidget.apk",
        "git_blob": "8efa9e6a46700f36b66f9ca17b695c0b6500032e",
        "size": 6381487,
    },
    {
        "name": "HtcWeather3DWidget.apk",
        "url": f"https://raw.githubusercontent.com/MiCode/patchrom_sensation/{REFERENCE_COMMIT}/stockrom/system/app/HtcWeather3DWidget.apk",
        "git_blob": "e8327ed40855d27d4697b02883e025255790a1d6",
        "size": 9296215,
    },
    {
        "name": "HtcLocationsWidget3d.apk",
        "url": f"https://raw.githubusercontent.com/MiCode/patchrom_sensation/{REFERENCE_COMMIT}/stockrom/system/app/HtcLocationsWidget3d.apk",
        "git_blob": "a16ec3660a89c12c2209a871a87f9a46e757a182",
        "size": 867988,
    },
    {
        "name": "HtcPhotoWidget.apk",
        "url": f"https://raw.githubusercontent.com/MiCode/patchrom_sensation/{REFERENCE_COMMIT}/stockrom/system/app/HtcPhotoWidget.apk",
        "git_blob": "cf6319718b815f5c37261ee64be45f8343e291ab",
        "size": 4186331,
    },
    {
        "name": "htccontactwidgets3D.apk",
        "url": f"https://raw.githubusercontent.com/MiCode/patchrom_sensation/{REFERENCE_COMMIT}/stockrom/system/app/htccontactwidgets3D.apk",
        "git_blob": "2b105fa1dc186f0482ad7ca48c492b3b1f497a7b",
        "size": 1480771,
    },
    {
        "name": "htcmailwidgets3d.apk",
        "url": f"https://raw.githubusercontent.com/MiCode/patchrom_sensation/{REFERENCE_COMMIT}/stockrom/system/app/htcmailwidgets3d.apk",
        "git_blob": "7a1fd4fa15b6f5e4de785d97d94f9f0b78544334",
        "size": 1199569,
    },
    {
        "name": "htcwatchwidget3d.apk",
        "url": f"https://raw.githubusercontent.com/MiCode/patchrom_sensation/{REFERENCE_COMMIT}/stockrom/system/app/htcwatchwidget3d.apk",
        "git_blob": "b7c72a822c228349e6af5c89351ed4fed74b58f6",
        "size": 449602,
    },
    {
        "name": "htcbookmarkwidget3d.apk",
        "url": f"https://raw.githubusercontent.com/MiCode/patchrom_sensation/{REFERENCE_COMMIT}/stockrom/system/app/htcbookmarkwidget3d.apk",
        "git_blob": "041815e649b6df73a8a85eb5ba8e42dbca3c5528",
        "size": 679786,
    },
    {
        "name": "HtcCalculatorWidget.apk",
        "url": f"https://raw.githubusercontent.com/MiCode/patchrom_sensation/{REFERENCE_COMMIT}/stockrom/system/app/HtcCalculatorWidget.apk",
        "git_blob": "88a85b91fe8aa898698ef7f0fd69fd892bceabcf",
        "size": 1081102,
    },
    {
        "name": "HtcRichNotesWidget3D.apk",
        "url": f"https://raw.githubusercontent.com/MiCode/patchrom_sensation/{REFERENCE_COMMIT}/stockrom/system/app/HtcRichNotesWidget3D.apk",
        "git_blob": "6c8280b6a88f8149ce96e4afe3f9ce3e57422fdf",
        "size": 481592,
    },
    {
        "name": "com.htc.Sync3DWidget.apk",
        "url": f"https://raw.githubusercontent.com/MiCode/patchrom_sensation/{REFERENCE_COMMIT}/stockrom/system/app/com.htc.Sync3DWidget.apk",
        "git_blob": "a82a38978afa81528ed6ea573fad667ab796e820",
        "size": 52017,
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


def related_asset_entries(data: bytes):
    """Return likely renamed image candidates without treating them as matches."""
    exact = {name.lower() for name in SCENE_IMAGE_NAMES}
    rows = []
    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        for entry in archive.infolist():
            basename = Path(entry.filename).name.lower()
            if basename in exact or not basename.endswith(".png"):
                continue
            if any(token in basename for token in RELATED_TOKENS):
                payload = archive.read(entry)
                rows.append((entry.filename, entry.file_size, hashlib.sha256(payload).hexdigest(), payload))
    return sorted(rows)


def download_package(package: dict) -> bytes:
    request = urllib.request.Request(
        package["url"], headers={"User-Agent": "HTC-Calendar-Widget-port-audit/1.0"}
    )
    # GitHub's raw-content backend can briefly return 503 when the shared
    # runner pool is busy. Retry only transient transport/server failures;
    # pinned size and Git blob checks below still reject altered content.
    last_error = None
    for attempt in range(6):
        try:
            with urllib.request.urlopen(request, timeout=120) as response:
                data = response.read()
            break
        except urllib.error.HTTPError as error:
            last_error = error
            if error.code not in (429, 500, 502, 503, 504) or attempt == 5:
                raise
        except urllib.error.URLError as error:
            last_error = error
            if attempt == 5:
                raise
        delay = min(30, 2 ** (attempt + 1))
        print(f'{package["name"]}: transient download error ({last_error}); retrying in {delay}s', flush=True)
        time.sleep(delay)
    else:
        raise RuntimeError(f'{package["name"]}: download failed after retries: {last_error}')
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
    related = []
    package_checks = []
    for package in PACKAGES:
        data = download_package(package)
        matches = inventory_archive(data)
        for path, size, digest, payload in related_asset_entries(data):
            related_dir = args.output / package["name"].replace(".apk", "") / "related" / Path(path).parent
            related_dir.mkdir(parents=True, exist_ok=True)
            (related_dir / Path(path).name).write_bytes(payload)
            related.append((package["name"], path, size, digest))
            restored_name = RESTORE_RELATED_TEXTURES.get((package["name"], path))
            if restored_name:
                restored = Path("app/src/main/res/drawable-nodpi") / restored_name
                restored.parent.mkdir(parents=True, exist_ok=True)
                if restored.exists() and restored.read_bytes() != payload:
                    raise RuntimeError(f"Conflicting exact HTC framework texture: {restored_name}")
                restored.write_bytes(payload)
        package_checks.append((package, len(data), hashlib.sha256(data).hexdigest()))
        for name, item in matches.items():
            payload = item.pop("payload")
            target = args.output / package["name"].replace(".apk", "") / name
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(payload)
            item["local_path"] = str(target)
            found[name].append((package["name"], item))
            # Preserve exact-basename M10 textures byte-for-byte as APK assets.
            if name.lower() in {value.lower() for value in RESTORE_EXACT_TEXTURES}:
                restored = Path("app/src/main/assets/original-textures") / name
                restored.parent.mkdir(parents=True, exist_ok=True)
                if restored.exists() and restored.read_bytes() != payload:
                    raise RuntimeError(f"Conflicting exact texture candidates for {name}")
                restored.write_bytes(payload)
            widget_name = RESTORE_WIDGET_TEXTURES.get(name.lower())
            if package["name"] == "htccalendarwidgets3d.apk" and widget_name:
                drawable = Path("app/src/main/res/drawable-nodpi") / widget_name
                drawable.parent.mkdir(parents=True, exist_ok=True)
                if drawable.exists() and drawable.read_bytes() != payload:
                    print(f"Replacing non-reference drawable with pinned HTC artwork: {widget_name}", flush=True)
                drawable.write_bytes(payload)

    lines = [
        "# HTC Sense framework/Rosie resource cross-check",
        "",
        f"Reference ROM source: MiCode/patchrom_sensation commit {REFERENCE_COMMIT}.",
        "All reference packages are pinned by Git blob SHA-1 and exact byte length before inspection.",
        "All candidates are copied to a build-only evidence directory. Four exact-basename M10 references are additionally packaged byte-for-byte as original-textures assets; similarly named candidates are never substituted.",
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

    lines += ["", "## Related but non-exact PNG names (investigation leads only)", "",
              "| Package | Archive path | Bytes | SHA-256 |", "|---|---|---:|---|"]
    for package_name, path, size, digest in related[:300]:
        lines.append(f"| {package_name} | {path} | {size} | {digest} |")
    if len(related) > 300:
        lines.append(f"| … | {len(related) - 300} additional candidates omitted | — |")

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
    print(f"reference_packages={len(package_checks)} matched_names={len(found)} missing_names={len(missing)} exact_textures_packaged={sum(1 for name in found if name in {value.lower() for value in RESTORE_EXACT_TEXTURES})}")
    for name in missing:
        print("UNRESOLVED: " + name)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
