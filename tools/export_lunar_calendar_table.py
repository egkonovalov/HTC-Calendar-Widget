#!/usr/bin/env python3
"""Export the original HTC LunarUtils year tables as an Android asset.

The tables are read from the original class initializer's DEX fill-array-data
payloads. No third-party lunar calendar table is substituted.
"""
from __future__ import annotations

import argparse
import ast
import json
from pathlib import Path

from extract_lunar_utils import extract


def read_payload(output: str) -> bytes | None:
    candidate = output.split(" | ", 1)[0].strip()
    try:
        value = ast.literal_eval(candidate)
    except (SyntaxError, ValueError):
        return None
    return value if isinstance(value, bytes) else None


def extract_tables(apk_path: Path) -> dict:
    matches = extract(apk_path)
    for match in matches:
        for method in match["methods"]:
            if method["name"] != "<clinit>":
                continue
            arrays = {}
            for instruction in method["instructions"]:
                if instruction["opcode"] != "fill-array-data-payload":
                    continue
                payload = read_payload(instruction["output"])
                if payload is None or len(payload) % 4:
                    continue
                values = [
                    int.from_bytes(payload[i:i + 4], "little", signed=False)
                    for i in range(0, len(payload), 4)
                ]
                if len(values) == 200:
                    arrays["yearCodes"] = values
                elif len(values) == 201:
                    arrays["baseDateOffsets"] = values
            if set(arrays) != {"yearCodes", "baseDateOffsets"}:
                raise ValueError(
                    "Could not identify the original 200 year codes and "
                    "201 cumulative date offsets in LunarUtils.<clinit>"
                )
            if arrays["baseDateOffsets"][0] != 0:
                raise ValueError("Unexpected original lunar base-date offset")
            if arrays["baseDateOffsets"] != sorted(arrays["baseDateOffsets"]):
                raise ValueError("Original lunar base-date offsets are not monotonic")
            return {
                "source": "com.htc.htccalendarwidgets.LunarUtils",
                "sourceApk": apk_path.name,
                "baseDate": "1900-01-31",
                "minYear": 1900,
                "maxYear": 2099,
                **arrays,
            }
    raise ValueError("LunarUtils class initializer not found")


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("apk", type=Path, nargs="?",
                        default=Path("original/htccalendarwidgets3d.apk"))
    parser.add_argument("--output", type=Path,
                        default=Path("app/src/main/assets/original-lunar-calendar.json"))
    parser.add_argument("--test-output", type=Path,
                        default=Path("app/src/test/resources/original-lunar-calendar.json"))
    args = parser.parse_args()
    result = extract_tables(args.apk)
    serialized = json.dumps(result, ensure_ascii=False, separators=(",", ":")) + "\\n"
    for destination in (args.output, args.test_output):
        destination.parent.mkdir(parents=True, exist_ok=True)
        destination.write_text(serialized, encoding="utf-8")
        print(f"Exported exact HTC lunar tables -> {destination}")
    print("Verified source arrays: "
          f"{len(result['yearCodes'])} year codes, "
          f"{len(result['baseDateOffsets'])} cumulative offsets")


if __name__ == "__main__":
    main()
