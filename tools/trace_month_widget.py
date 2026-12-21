#!/usr/bin/env python3
"""Trace original HTC month-grid, Fusion list, and animation control paths at DEX level."""
from pathlib import Path
import sys
import zipfile
from androguard.core.dex import DEX

apk = Path(sys.argv[1] if len(sys.argv) > 1 else "original/htccalendarwidgets3d.apk")
out = Path(sys.argv[2] if len(sys.argv) > 2 else "docs/ORIGINAL_MONTH_WIDGET_TRACE.md")
targets = ("MonthViewWidget", "MonthListItem", "FxTodayAdapter", "EventLoader", "/Event;", "CalendarConstants")
month_methods = {
    "inittilt", "ontiltchanged", "refreshgriditem", "setadapter", "showlistview",
    "updatemonth", "updatecell", "updatemonthdata", "drawcalendarheader", "gototoday",
    "setselectedtime", "setmonth", "preloadscene", "initlayout", "formatmonthyear",
    "hideloadmessage", "showloadmessages", "stoploadmessages", "islistitemequal",
}
fusion_tokens = (
    "com/htc/fusion/fx/", "mMonthViewList", "mMainPageTimeline", "mDayTimeline",
    "mAgendaListView", "mAdapter", "mConcurrentPosition", "ListItemAnimations",
    "FxTimeBasedListView", "FxTimeBasedListItem",
)
lines = [
    "# Original HTC month-widget DEX trace", "",
    "Generated from the original APK with Androguard 4.1.3. Disassembly is evidence, not source code.",
    "The Fusion native controls are external runtime dependencies; this trace records how the Java widget drives them.", "",
]
count = dumped = 0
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
                insns = list(code.get_bc().get_instructions())
                joined = "\n".join(ins.get_output() for ins in insns)
                event_request = "EventLoader$LoadEventDaysRequest" in cname or "EventLoader$LoadEventsRequest" in cname
                event_query = cname.endswith("/Event;") and mname == "loadevents"
                main_widget = cname.endswith("/MonthViewWidget;")
                nested_widget = "/MonthViewWidget$" in cname
                adapter = "FxTodayAdapter" in cname
                list_item = "MonthListItem" in cname
                fusion_reference = any(token in joined for token in fusion_tokens)
                callback = nested_widget and (
                    "onmessagereceived" in mname or mname in ("run", "onreceive", "handlemessage")
                )
                dump = (
                    event_request or event_query or adapter or list_item
                    or (main_widget and (mname in month_methods or fusion_reference))
                    or (nested_widget and (callback or fusion_reference))
                    or ("CalendarConstants;" in cname and ("lunar" in mname or "formatdaterange" in mname))
                    or ("GridItemClickListener" in cname and (mname in ("run", "<init>") or "onmessagereceived" in mname))
                    or ("CalendarConstants" in cname and mname == "parseuri")
                )
                refs = sorted({
                    ins.get_output().strip() for ins in insns
                    if any(x in ins.get_output() for x in (
                        "com/htc/fusion/fx/", "com/htc/htccalendarwidgets/",
                        "android/provider/Calendar", "DayOfMonthCursor",
                        "CalendarContract", "ContentResolver",
                    ))
                })
                lines += [
                    f"## {cname} -> {method.get_name()}{method.get_descriptor()}", "",
                    f"- DEX: `{dex_name}`",
                    f"- Registers: {code.get_registers_size()}",
                    f"- Instruction count: {len(insns)}",
                ]
                if dump:
                    lines += ["", "```text"]
                    offset = 0
                    for ins in insns:
                        lines.append(f"{offset:04x}: {ins.get_name():24} {ins.get_output()}")
                        offset += ins.get_length() // 2
                    lines += ["```", ""]
                    dumped += 1
                elif refs:
                    lines += ["", "Relevant references:"]
                    lines += [f"- `{ref}`" for ref in refs]
                    lines.append("")
                else:
                    lines.append("")
                count += 1
out.parent.mkdir(parents=True, exist_ok=True)
out.write_text("\n".join(lines), encoding="utf-8")
print(f"Month/Fusion trace written: {out}; methods={count}; full_disassemblies={dumped}")
