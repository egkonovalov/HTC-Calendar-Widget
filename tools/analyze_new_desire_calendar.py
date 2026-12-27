#!/usr/bin/env python3
"""Inventory New Desire Launcher calendar code, including R8-obfuscated classes."""
from pathlib import Path
import re
import sys

root = Path(sys.argv[1] if len(sys.argv) > 1 else "extracted")
out = Path(sys.argv[2] if len(sys.argv) > 2 else "docs/NEW_DESIRE_WIDGET_CODE_INVENTORY.md")
smali_roots = sorted(p for p in root.glob("smali*") if p.is_dir())
if not smali_roots:
    raise SystemExit(f"No decoded smali directories under {root}")

signals = re.compile(
    r"(?i)(htccalendarwidgets3d|monthview|agendalist|agendaview|s3cal_|"
    r"CalendarContract|READ_CALENDAR|calendar_start_weekday|"
    r"content://com\\.android\\.calendar|EventDays|Instances|"
    r"calendar_displayName|calendar_color|eventLocation)"
)
class_re = re.compile(r"^\\.class\\s+[^\\n]*?\\s+(L[^;]+;)", re.M)
classes = []
for base in smali_roots:
    for file in base.rglob("*.smali"):
        data = file.read_text(encoding="utf-8", errors="replace")
        if not signals.search(data):
            continue
        match = class_re.search(data)
        descriptor = match.group(1) if match else file.stem
        hits = []
        current = None
        for line in data.splitlines():
            if line.startswith(".method "):
                current = line.strip()
            if signals.search(line):
                hits.append((current or "(class/static data)", line.strip()))
        classes.append((descriptor, file.relative_to(root), hits))

out.parent.mkdir(parents=True, exist_ok=True)
with out.open("w", encoding="utf-8") as f:
    f.write("# New Desire Launcher — HTC calendar code inventory\\n\\n")
    f.write(f"- Decoded smali roots: {len(smali_roots)}\\n")
    f.write(f"- Classes containing calendar/widget evidence: {len(classes)}\\n")
    f.write("- APK is R8-obfuscated; class descriptors are retained exactly as decoded.\\n")
    f.write("- This is launcher-side calendar integration and widget catalogue evidence, not proof that the launcher embeds the original HTC widget APK implementation.\\n\\n")
    f.write("## Key findings\\n\\n")
    f.write("- Lq23 declares three widget catalogue entries for package htccalendarwidgets3d: monthview (4×4), agendalist (4×4), and agendaview (4×1).\\n")
    f.write("- Lye2 maps package/widget identifiers to launcher catalogue metadata.\\n")
    f.write("- Lur contains calendar-provider access and CalendarContract.Instances query logic.\\n")
    f.write("- Lrf contains calendar event parsing/query helpers, including CalendarContract.Instances.\\n")
    f.write("- Lxp2 and Ldn2 load original s3cal_* drawable assets for launcher-side calendar artwork/preview.\\n")
    f.write("- No original MonthViewWidget / AgendaListWidget provider class names survive in the launcher's decoded DEX; the APK uses R8-obfuscated names.\\n\\n")
    f.write("## Classes and matching bytecode lines\\n\\n")
    for descriptor, file, hits in sorted(classes, key=lambda x: str(x[1])):
        f.write(f"### {descriptor} — {file}\\n\\n")
        for method, line in hits:
            f.write(f"- {method} — {line}\\n")
        f.write("\\n")
print(f"Wrote {out}; {len(classes)} evidence-bearing classes from {len(smali_roots)} smali roots")
