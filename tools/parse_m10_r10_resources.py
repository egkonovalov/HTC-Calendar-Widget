#!/usr/bin/env python3
"""Parse HTC M10 companion R10 XML resource tables without changing source files."""
from __future__ import annotations
import argparse, hashlib, json
import xml.etree.ElementTree as ET
from pathlib import Path

def parse_r10(path: Path) -> dict:
    raw = path.read_bytes()
    try:
        root = ET.fromstring(raw.decode("utf-8-sig"))
    except (UnicodeDecodeError, ET.ParseError) as exc:
        raise ValueError(f"{path}: invalid UTF-8 R10 XML: {exc}") from exc
    if root.tag != "resources":
        raise ValueError(f"{path}: expected resources root, got {root.tag}")
    values = {}
    for item in root:
        if item.tag != "string":
            continue
        key = item.get("name")
        if not key or key in values:
            raise ValueError(f"{path}: missing or duplicate string resource name {key!r}")
        values[key] = item.text or ""
    return {'file': path.name, 'sha256': hashlib.sha256(raw).hexdigest(),
            'resource_count': len(values), 'strings': values}

def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument('path', type=Path)
    ap.add_argument('--json', type=Path, default=Path('app/src/main/assets/original-scene-resources.json'))
    ap.add_argument('--report', type=Path, default=Path('docs/M10_R10_RESOURCE_TABLES.md'))
    args = ap.parse_args()
    paths = sorted(args.path.rglob('*.r10')) if args.path.is_dir() else [args.path]
    if not paths: ap.error('no .r10 resource sidecars found')
    results = [parse_r10(path) for path in paths]
    args.json.parent.mkdir(parents=True, exist_ok=True)
    args.json.write_text(json.dumps(results, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
    lines = ['# Original HTC M10 companion R10 resource tables', '',
      'R10 sidecars are UTF-8 XML resource tables, not image payload containers. Resource IDs and values are retained exactly; strings are not assumed to be localized runtime translations.', '',
      '| Sidecar | SHA-256 | String resources |', '|---|---|---:|']
    for result in results:
        filename = result["file"]
        digest = result["sha256"]
        count = result["resource_count"]
        lines.append(f'| {filename} | {digest} | {count} |')
        if result['strings']:
            lines += ['', f'## {filename}', '', '| Resource ID | Value |', '|---:|---|']
            for key, value in result['strings'].items():
                escaped = value.replace('|', '\\|')
                lines.append(f'| {key} | {escaped} |')
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text('\n'.join(lines) + '\n', encoding='utf-8')
    total_strings = sum(item["resource_count"] for item in results)
    print(f'R10 sidecars parsed={len(results)} string_resources={total_strings}')
    return 0

if __name__ == '__main__': raise SystemExit(main())