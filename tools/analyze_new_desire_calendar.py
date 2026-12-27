#!/usr/bin/env python3
"""Inventory New Desire Launcher smali classes related to HTC calendar widgets."""
from pathlib import Path
import re
import sys

root = Path(sys.argv[1] if len(sys.argv) > 1 else "extracted")
out = Path(sys.argv[2] if len(sys.argv) > 2 else "docs/NEW_DESIRE_WIDGET_CODE_INVENTORY.md")
smali_roots = sorted(p for p in root.glob("smali*") if p.is_dir())
if not smali_roots:
    raise SystemExit(f"No decoded smali directories under {root}")

terms = re.compile(r"calendar|agenda|widget|fusion|rosie|htc", re.I)
method_terms = re.compile(r"(?i)(updateAppWidget|onUpdate|onEnabled|onReceive|RemoteViews|AppWidgetProvider|CalendarContract|Instances|EventDays|FxScene|FxListView|setText|setImage|Intent;)")
classes = []
for base in smali_roots:
    for file in base.rglob("*.smali"):
        try:
            data = file.read_text(encoding="utf-8", errors="replace")
        except OSError:
            continue
        match = re.search(r"^\.class\s+[^\n]*?\s+(L[^;]+;)", data, re.M)
        if not match:
            continue
        descriptor = match.group(1)
        if not terms.search(descriptor + " " + str(file)):
            continue
        methods = []
        for line in data.splitlines():
            if line.startswith(".method ") and method_terms.search(line):
                methods.append(line.strip())
        classes.append((descriptor, file, methods))

manifest = root / "AndroidManifest.xml"
manifest_text = manifest.read_text(encoding="utf-8", errors="replace") if manifest.exists() else ""
manifest_lines = [line.strip() for line in manifest_text.splitlines()
                  if re.search(r"(?i)calendar|agenda|widget|fusion|rosie|receiver|provider", line)]

out.parent.mkdir(parents=True, exist_ok=True)
with out.open("w", encoding="utf-8") as f:
    f.write("# New Desire Launcher — HTC widget code inventory\n\n")
    f.write(f"- Decoded smali roots: {len(smali_roots)}\n")
    f.write(f"- Matching classes: {len(classes)}\n")
    f.write("- Source: decoded launcher DEX, not resource-name inference.\n\n")
    f.write("## Manifest declarations\n\n")
    f.write("\n".join(f"- {line}" for line in manifest_lines) or "- No matching declarations found in decoded manifest.")
    f.write("\n\n## Matching classes and relevant methods\n\n")
    for descriptor, file, methods in sorted(classes):
        f.write(f"### {descriptor}\n\n")
        f.write(f"- File: {file}\n")
        f.write("\n".join(f"  - {method}" for method in methods) or "- No selected lifecycle/data methods matched.")
        f.write("\n\n")
print(f"Wrote {out}; {len(classes)} matching classes from {len(smali_roots)} smali roots")
