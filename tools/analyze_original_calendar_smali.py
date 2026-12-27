#!/usr/bin/env python3
"""Create a focused inventory of the original HTC Calendar APK after apktool decode.

The decoder uses apktool's -r mode: vendor resource table decoding is skipped,
but DEX-to-smali decoding remains enabled for the original widget logic.
"""
from pathlib import Path
import re
import sys

root = Path(sys.argv[1] if len(sys.argv) > 1 else "original-decoded")
out = Path(sys.argv[2] if len(sys.argv) > 2 else "docs/ORIGINAL_HTC_CALENDAR_SMALI_INVENTORY.md")
smali_roots = sorted(root.glob("smali*"))
if not smali_roots:
    raise SystemExit(f"No smali directories under {root}")

terms = re.compile(r"(?i)(MonthViewWidget|AgendaListWidget|AgendaWidget|CalendarEvents|CalendarContract|EventDays|Instances|RemoteViews|AppWidgetProvider|WidgetProvider)")
rows = []
for base in smali_roots:
    for path in base.rglob("*.smali"):
        data = path.read_text(encoding="utf-8", errors="replace")
        if not terms.search(data):
            continue
        cm = re.search(r"^\.class\s+[^\n]*?\s+(L[^;]+;)", data, re.M)
        descriptor = cm.group(1) if cm else path.stem
        methods = []
        current = None
        for line in data.splitlines():
            if line.startswith(".method "):
                current = line.strip()
            if terms.search(line):
                methods.append((current or "(class declaration)", line.strip()))
        rows.append((descriptor, path.relative_to(root), methods))

manifest = root / "AndroidManifest.xml"
manifest_text = manifest.read_text(encoding="utf-8", errors="replace") if manifest.exists() else ""
manifest_hits = [line.strip() for line in manifest_text.splitlines()
                 if re.search(r"(?i)receiver|provider|activity|calendar|widget", line)]

out.parent.mkdir(parents=True, exist_ok=True)
with out.open("w", encoding="utf-8") as f:
    f.write("# Original HTC Calendar APK — decoded implementation inventory\n\n")
    f.write(f"- Smali roots: {len(smali_roots)}\n- Matching classes: {len(rows)}\n")
    f.write("- Source: original/htccalendarwidgets3d.apk, decoded with apktool -r.\n\n")
    f.write("## Manifest components\n\n")
    f.write("\n".join(f"- {x}" for x in manifest_hits) or "- No text manifest entries matched.\n")
    f.write("\n\n## Calendar classes and methods\n\n")
    for descriptor, path, methods in sorted(rows, key=lambda x: str(x[1])):
        f.write(f"### {descriptor} — {path}\n\n")
        for method, line in methods:
            f.write(f"- {method} — {line}\n")
        f.write("\n")
print(f"Wrote {out}; {len(rows)} classes")
