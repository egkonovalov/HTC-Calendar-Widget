#!/usr/bin/env python3
"""Trace selected original HTC month-widget methods at DEX instruction level."""
from pathlib import Path
import sys
import zipfile
from androguard.core.dex import DEX

apk = Path(sys.argv[1] if len(sys.argv) > 1 else "original/htccalendarwidgets3d.apk")
out = Path(sys.argv[2] if len(sys.argv) > 2 else "docs/ORIGINAL_MONTH_WIDGET_TRACE.md")
targets = ("MonthViewWidget", "MonthListItem", "EventLoader")
lines = ["# Original HTC month-widget DEX trace", "", "Generated from the supplied APK with Androguard 4.1.3. Instructions are disassembly evidence, not source code.", ""]
count = 0
with zipfile.ZipFile(apk) as z:
    dex_names = sorted(n for n in z.namelist() if n.startswith("classes") and n.endswith(".dex"))
    for dex_name in dex_names:
        dex = DEX(z.read(dex_name))
        for cls in dex.get_classes():
            cname = cls.get_name()
            if not any(t in cname for t in targets):
                continue
            for method in cls.get_methods():
                code = method.get_code()
                if code is None:
                    continue
                insns = list(code.get_bc().get_instructions())
                key = any(k in method.get_name().lower() for k in ("month", "cell", "grid", "header", "eventday", "selected", "julian", "collection"))
                lines += [f"## {cname} -> {method.get_name()}{method.get_descriptor()}", "", f"- DEX: `{dex_name}`", f"- Registers: {code.get_registers_size()}", f"- Instruction count: {len(insns)}"]
                if key:
                    lines += ["", "```text"]
                    lines += [f"{ins.get_name():24} {ins.get_output()}" for ins in insns]
                    lines += ["```", ""]
                else:
                    refs = sorted({ins.get_output().strip() for ins in insns if any(x in ins.get_output() for x in ("com/htc/", "android/provider/Calendar", "DayOfMonthCursor", "CalendarContract", "ContentResolver"))})
                    if refs:
                        lines += ["", "Relevant references:"]
                        lines += [f"- `{r}`" for r in refs]
                    lines.append("")
                count += 1
out.parent.mkdir(parents=True, exist_ok=True)
out.write_text("\n".join(lines), encoding="utf-8")
print(f"Month widget trace written: {out}; methods={count}")
