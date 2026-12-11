#!/usr/bin/env python3
"""Correlate decoded M10 text-control StringID properties with companion R10 values."""
from __future__ import annotations
import argparse, json, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
try:
    from .decode_m10_transform_properties import inspect_scene
    from .parse_m10_r10_resources import parse_r10
except ImportError:  # direct script execution from the tools directory
    from decode_m10_transform_properties import inspect_scene
    from parse_m10_r10_resources import parse_r10

def correlate(controls: list[dict], resources: dict[str, str]) -> list[dict]:
    rows = []
    for control in controls:
        props = control.get('transform_properties', {})
        if 'StringID' not in props:
            continue
        resource_id = str(props['StringID'])
        rows.append({
            'control': control.get('control_name', ''),
            'native_class': control.get('native_class', ''),
            'cell_owner': control.get('cell_owner_name'),
            'resource_id': resource_id,
            'r10_value': resources.get(resource_id),
            'm10_default_string': props.get('String'),
            'font_id': props.get('FontID'),
            'font_size': props.get('Size'),
            'color': props.get('Color'),
            'position': control.get('cell_effective_position') or props.get('Position'),
            'in_frame': props.get('InFrame'),
            'duration': props.get('Duration'),
        })
    return rows

def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument('scene_root', type=Path)
    ap.add_argument('--json', type=Path, default=Path('build/reports/original-text-bindings.json'))
    ap.add_argument('--report', type=Path, default=Path('docs/M10_R10_TEXT_BINDINGS.md'))
    args = ap.parse_args()
    rows = []
    for m10 in sorted(args.scene_root.rglob('*.m10')):
        r10 = m10.with_suffix('.r10')
        if not r10.exists():
            continue
        scene = inspect_scene(m10)
        table = parse_r10(r10)['strings']
        bindings = correlate(scene['controls'], table)
        rows.append({'scene': m10.name, 'resource_file': r10.name, 'resource_count': len(table), 'bindings': bindings})
    args.json.parent.mkdir(parents=True, exist_ok=True)
    args.json.write_text(json.dumps(rows, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
    lines = ['# Original HTC M10 to R10 text bindings', '',
      'Each row is derived from a decoded M10 FxTextLabel StringID and the same-scene R10 string resource with that numeric ID. M10 default strings, font identifiers, dimensions, positions and visibility timing are shown separately. The sidecar value is not treated as a translation unless it matches the original control semantics.', '']
    for scene in rows:
        scene_name = scene['scene']
        resource_file = scene['resource_file']
        resource_count = scene['resource_count']
        lines += [f'## {scene_name}', '', f'Resource table: `{resource_file}` ({resource_count} entries).', '',
          '| Control | Cell | ID | R10 value | M10 default | Font | Size | Position | InFrame / Duration |',
          '|---|---|---:|---|---|---|---|---|---|']
        for binding in scene['bindings']:
            control_name = binding['control']
            cell_owner = binding['cell_owner'] or ''
            resource_id = binding['resource_id']
            r10_value = binding['r10_value'] or ''
            default_string = binding['m10_default_string'] or ''
            font_id = binding['font_id'] or ''
            font_size = binding['font_size'] or ''
            position = binding['position'] or ''
            in_frame = binding['in_frame']
            duration = binding['duration']
            lines.append(f'| {control_name} | {cell_owner} | {resource_id} | {r10_value} | {default_string} | {font_id} | {font_size} | {position} | {in_frame} / {duration} |')
        lines.append('')
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text('\n'.join(lines) + '\n', encoding='utf-8')
    print('M10/R10 scenes correlated=%d text controls=%d' % (len(rows), sum(len(x['bindings']) for x in rows)))
    return 0

if __name__ == '__main__': raise SystemExit(main())