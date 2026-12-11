#!/usr/bin/env python3
"""Extract class/method/dependency inventory from the original HTC Calendar DEX."""
from pathlib import Path
import sys
from androguard.core.dex import DEX\nfrom androguard.core.apk import APK

apk = Path(sys.argv[1] if len(sys.argv) > 1 else "original/htccalendarwidgets3d.apk")
out = Path(sys.argv[2] if len(sys.argv) > 2 else "docs/ORIGINAL_DEX_ANALYSIS.md")
import zipfile
with zipfile.ZipFile(apk) as z:
    dex_names = sorted(n for n in z.namelist() if n.startswith("classes") and n.endswith(".dex"))
    rows = []
    for dex_name in dex_names:
        dex = DEX(z.read(dex_name))
        for cls in dex.get_classes():
            cname = cls.get_name()
            methods = []
            for method in cls.get_methods():
                code = method.get_code()
                refs = set()
                if code:
                    for ins in code.get_bc().get_instructions():
                        output = ins.get_output()
                        if "com/htc/" in output or "android/" in output:
                            refs.add(output.strip())
                methods.append((method.get_name(), method.get_descriptor(), sorted(refs)))
            rows.append((dex_name, cname, methods))
lines = [
 "# Original HTC Calendar DEX inventory",
 "",
 "Generated from the supplied original APK with Androguard. This is a static inventory, not proof of runtime compatibility.",
 "",
 "## Classes and method references",
 ""
]
for dex_name, cname, methods in rows:
    lines.append(f"### `{cname}` ({dex_name})")
    if not methods:
        lines.append("- No methods")
    for name, desc, refs in methods:
        lines.append(f"- `{name}{desc}`")
        for ref in refs:
            lines.append(f"  - `{ref}`")
    lines.append("")
out.parent.mkdir(parents=True, exist_ok=True)
out.write_text("\n".join(lines), encoding="utf-8")
print(f"DEX inventory written: {out}; classes={len(rows)}; methods={sum(len(x[2]) for x in rows)}")
