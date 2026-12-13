#!/usr/bin/env python3
"""Trace original HTC month-grid and calendar-provider paths at DEX level."""
from pathlib import Path
import sys
import zipfile
from androguard.core.dex import DEX

apk = Path(sys.argv[1] if len(sys.argv) > 1 else "original/htccalendarwidgets3d.apk")
out = Path(sys.argv[2] if len(sys.argv) > 2 else "docs/ORIGINAL_MONTH_WIDGET_TRACE.md")
targets = ("MonthViewWidget", "MonthListItem", "EventLoader", "/Event;", "CalendarConstants")
month_methods = (
    "createmonth", "getselected", "initlayout", "preloadscene", "refreshgriditem",
    "setcollection", "setgriditem", "updatecell", "updatemonth", "drawcalendarheader",
    "getscene", "updategrid", "setmonth", "loadEvents".lower(),
    "lunar", "showlunar", "getlunar", "setlunar",
    "getdatestring", "formatdate", "monthtitle", "settitle",
)
lines = [
    "# Original HTC month-widget DEX trace", "",
    "Generated from the supplied APK with Androguard 4.1.3. Instructions are disassembly evidence, not source code.", "",
]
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
                mname = method.get_name().lower()
                event_request = (
                    "EventLoader$LoadEventDaysRequest" in cname
                    or "EventLoader$LoadEventsRequest" in cname
                )
                event_query = cname.endswith("/Event;") and mname in ("loadevents",)
                insns = list(code.get_bc().get_instructions())
                lunar_reference = any(
                    "LunarUtils" in ins.get_output() or "mLunar" in ins.get_output()
                    or "calendar_day_lunar" in ins.get_output()
                    for ins in insns
                )
                dump = (
                    event_request
                    or event_query
                    or ("MonthViewWidget;" in cname and any(k in mname for k in month_methods))
                    or ("CalendarConstants;" in cname and ("lunar" in mname or "formatdaterange" in mname))
                    or lunar_reference
                    or ("MonthListItem" in cname and mname in ("<init>", "islistitemequal"))
                    or ("GridItemClickListener" in cname and (mname in ("run", "<init>") or "onmessagereceived" in mname))
                    or ("CalendarConstants" in cname and mname == "parseuri")
                )
                lines += [
                    f"## {cname} -> {method.get_name()}{method.get_descriptor()}", "",
                    f"- DEX: `{dex_name}`",
                    f"- Registers: {code.get_registers_size()}",
                    f"- Instruction count: {len(insns)}",
                ]
                if dump:
                    lines += ["", "```text"]
                    code_unit_offset = 0
                    for ins in insns:
                        lines.append(f"{code_unit_offset:04x}: {ins.get_name():24} {ins.get_output()}")
                        code_unit_offset += ins.get_length() // 2
                    lines += ["```", ""]
                else:
                    refs = sorted({
                        ins.get_output().strip() for ins in insns
                        if any(x in ins.get_output() for x in (
                            "com/htc/", "android/provider/Calendar", "DayOfMonthCursor",
                            "CalendarContract", "ContentResolver",
                        ))
                    })
                    if refs:
                        lines += ["", "Relevant references:"]
                        lines += [f"- `{r}`" for r in refs]
                    lines.append("")
                count += 1
out.parent.mkdir(parents=True, exist_ok=True)
out.write_text("\n".join(lines), encoding="utf-8")
print(f"Month widget trace written: {out}; methods={count}")
