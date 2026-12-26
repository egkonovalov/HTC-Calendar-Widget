#!/usr/bin/env python3
"""Compare the user's original HTC M10/R10 scenes with a public Sense ROM dump."""
from __future__ import annotations

import hashlib
import time
import urllib.error
import urllib.request
from pathlib import Path

BASE = "https://raw.githubusercontent.com/Chairshot215/Harmonia_Evo_V_Decompiled/a974a385cf318e241b507aeb261a44f9adc90618/Decompiled_APKs/htccalendarwidgets3d/assets/Port/"
FILES = (
    "Agenda_Header_ListItem.m10", "Agenda_Header_ListItem.r10",
    "Agenda_ListItem.m10", "Agenda_ListItem.r10",
    "Agenda_ListView.m10", "Agenda_ListView.r10",
    "Calendar_4x1.m10", "Calendar_4x1.r10",
    "Calendar_4x4_ListItem.m10", "Calendar_4x4_ListItem.r10",
    "Calendar_4x4_ListView.m10", "Calendar_4x4_ListView.r10",
    "Calendar_Grid_ListItem.m10", "Calendar_Grid_ListItem.r10",
)
MAX_ATTEMPTS = 6
RETRYABLE_HTTP_CODES = {408, 425, 429, 500, 502, 503, 504}


def sha(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def fetch_reference(url: str, name: str) -> bytes:
    """Fetch a pinned reference file, retrying transient upstream/network errors."""
    request = urllib.request.Request(
        url,
        headers={"User-Agent": "HTC-Calendar-Widget-reference-check/1.0"},
    )
    for attempt in range(1, MAX_ATTEMPTS + 1):
        try:
            with urllib.request.urlopen(request, timeout=30) as response:
                return response.read()
        except urllib.error.HTTPError as exc:
            if exc.code not in RETRYABLE_HTTP_CODES or attempt == MAX_ATTEMPTS:
                raise
            delay = min(2 ** (attempt - 1), 16)
            print(
                f"Temporary HTTP {exc.code} while fetching {name}; "
                f"retry {attempt}/{MAX_ATTEMPTS - 1} in {delay}s",
                flush=True,
            )
            time.sleep(delay)
        except urllib.error.URLError as exc:
            if attempt == MAX_ATTEMPTS:
                raise
            delay = min(2 ** (attempt - 1), 16)
            print(
                f"Temporary network error while fetching {name}: {exc}; "
                f"retry {attempt}/{MAX_ATTEMPTS - 1} in {delay}s",
                flush=True,
            )
            time.sleep(delay)
    raise RuntimeError(f"Could not fetch reference file after {MAX_ATTEMPTS} attempts: {name}")


def main() -> int:
    root = Path("app/src/main/assets/original-scenes")
    report = [
        "# Public Sense ROM M10/R10 byte comparison",
        "",
        "Reference: Chairshot215/Harmonia_Evo_V_Decompiled, commit a974a385cf318e241b507aeb261a44f9adc90618.",
        "The reference APK manifest identifies package com.htc.htccalendarwidgets, version 3.8.2213362932.352617; the user's original APK is version 3.0.2118332464.140764.",
        "This is a cross-version comparison, not proof that the ROM scenes are interchangeable.",
        "",
        "| File | Original bytes | ROM bytes | SHA-256 match |",
        "|---|---:|---:|---|",
    ]
    mismatches = []
    for name in FILES:
        folder = "qhd" if name.startswith(("Agenda_Header", "Agenda_ListItem")) else "qhd/port"
        local = root / folder / name
        if not local.is_file():
            raise FileNotFoundError(local)
        external = fetch_reference(BASE + name, name)
        original = local.read_bytes()
        same = sha(original) == sha(external)
        status = "BYTE-MATCH" if same else "DIFFERENT"
        print(
            f"{status} {name}: original={len(original)} bytes, ROM={len(external)} bytes, "
            f"original_sha256={sha(original)}, ROM_sha256={sha(external)}",
            flush=True,
        )
        report.append(f"| {name} | {len(original)} | {len(external)} | {'yes' if same else 'no'} |")
        if not same:
            mismatches.append(name)
    summary = f"Compared {len(FILES)} scene/sidecar files; exact matches={len(FILES)-len(mismatches)}, different={len(mismatches)}."
    print(summary)
    report.extend(["", summary, ""])
    Path("docs/REFERENCE_M10_COMPARISON.md").write_text("\n".join(report), encoding="utf-8")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
