#!/usr/bin/env python3
"""Extract original HTC lunar display arrays from an AAPT resource-table dump."""
from __future__ import annotations

import argparse
import ast
import json
import re
from pathlib import Path

TARGETS = {
    0x7F090000: "htc_mCnMonths",
    0x7F090001: "htc_mCnDays",
    0x7F090002: "htc_mCnDaysSmall",
    0x7F090003: "htc_mCnGans",
    0x7F090004: "htc_mCnZhis",
    0x7F090005: "htc_mCnZodiacs",
    0x7F090006: "htc_mSolarTerms",
    0x7F090007: "htc_SolarHolidays",
    0x7F090008: "htc_SolarHolidays_date",
    0x7F090009: "htc_LunarHolidays",
    0x7F09000A: "htc_LunarHolidays_date",
}
CONFIG_RE = re.compile(r"^\s*config (.+):$")
HEADER_RE = re.compile(
    r"^\s*resource (0x[0-9a-fA-F]+) [^:]+:array/([^:]+): <bag>\s*$"
)
COUNT_RE = re.compile(r"^\s*Parent=.*Count=(\d+)\s*$")
ITEM_RE = re.compile(r'^\s*#(\d+) \(Key=.*\): \(string(?:8|16)\) (".*")\s*$')


def parse_dump(path: Path) -> dict:
    config = None
    current = None
    values: dict[tuple[str, str], list[str]] = {}
    counts: dict[tuple[str, str], int] = {}
    names_by_id: dict[int, str] = {}

    for line_number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        match = CONFIG_RE.match(line)
        if match:
            config = match.group(1)
            current = None
            continue
        match = HEADER_RE.match(line)
        if match:
            resource_id = int(match.group(1), 16)
            name = match.group(2)
            if resource_id in TARGETS:
                if name != TARGETS[resource_id]:
                    raise ValueError(f"Resource 0x{resource_id:08x} has unexpected name {name!r}")
                if config is None:
                    raise ValueError(f"Resource at line {line_number} has no config")
                names_by_id[resource_id] = name
                current = (name, config)
                values[current] = []
            else:
                current = None
            continue
        if current is None:
            continue
        match = COUNT_RE.match(line)
        if match:
            counts[current] = int(match.group(1))
            continue
        match = ITEM_RE.match(line)
        if match:
            index = int(match.group(1))
            if index != len(values[current]):
                raise ValueError(f"Non-contiguous array index {index} at line {line_number}")
            values[current].append(ast.literal_eval(match.group(2)))

    missing_ids = set(TARGETS) - set(names_by_id)
    if missing_ids:
        raise ValueError("Missing original HTC resource IDs: " +
                         ", ".join(f"0x{x:08x}" for x in sorted(missing_ids)))

    resources = {}
    configs = sorted({config for _, config in values})
    for resource_id, name in TARGETS.items():
        variants = {}
        for config in configs:
            key = (name, config)
            if key not in values:
                continue
            if key not in counts or counts[key] != len(values[key]):
                raise ValueError(
                    f"{name}/{config} count mismatch: expected {counts.get(key)}, "
                    f"decoded {len(values[key])}"
                )
            variants[config.removeprefix("(").removesuffix(")")] = values[key]
        if "default" not in variants:
            raise ValueError(f"Missing default configuration for {name}")
        resources[name] = {"resourceId": f"0x{resource_id:08x}", "variants": variants}

    required_lengths = {
        "htc_mCnMonths": 12, "htc_mCnDays": 30, "htc_mCnDaysSmall": 29,
        "htc_mCnGans": 10, "htc_mCnZhis": 12, "htc_mCnZodiacs": 12,
        "htc_mSolarTerms": 24,
    }
    for name, length in required_lengths.items():
        for config, array in resources[name]["variants"].items():
            if len(array) != length:
                raise ValueError(f"{name}/{config} expected {length} entries, got {len(array)}")

    return {
        "source": "original/htccalendarwidgets3d.apk",
        "class": "com.htc.htccalendarwidgets.LunarUtils",
        "extraction": "aapt dump --values resources",
        "resources": resources,
    }


def write_outputs(result: dict, output: Path, fixture: Path, report: Path) -> None:
    serialized = json.dumps(result, ensure_ascii=False, indent=2) + "\n"
    for path in (output, fixture):
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(serialized, encoding="utf-8")
    lines = [
        "# Original HTC lunar calendar symbols", "",
        "Extracted from the supplied original APK resource table using AAPT values.",
        "All resource IDs, locale variants, and array order are preserved.", "",
    ]
    for name, resource in result["resources"].items():
        lines += [f"## {name} ({resource['resourceId']})", ""]
        for config, values in resource["variants"].items():
            lines.append(f"### {config}")
            lines.extend(f"- {index}: {value}" for index, value in enumerate(values))
            lines.append("")
    report.parent.mkdir(parents=True, exist_ok=True)
    report.write_text("\n".join(lines), encoding="utf-8")


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("dump", type=Path)
    parser.add_argument("--output", type=Path,
                        default=Path("app/src/main/assets/original-lunar-symbols.json"))
    parser.add_argument("--fixture", type=Path,
                        default=Path("app/src/test/resources/original-lunar-symbols.json"))
    parser.add_argument("--report", type=Path,
                        default=Path("docs/ORIGINAL_LUNAR_SYMBOLS.md"))
    args = parser.parse_args()
    result = parse_dump(args.dump)
    write_outputs(result, args.output, args.fixture, args.report)
    print("Extracted exact original HTC arrays: " +
          ", ".join(f"{name}={len(data['variants']['default'])}"
                    for name, data in result["resources"].items()))


if __name__ == "__main__":
    main()
