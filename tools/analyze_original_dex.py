#!/usr/bin/env python3
"""Extract class/method/dependency and manifest inventory from the original HTC Calendar APK."""
from pathlib import Path
import sys
import zipfile
from androguard.core.dex import DEX
from androguard.core.apk import APK

apk = Path(sys.argv[1] if len(sys.argv) > 1 else "original/htccalendarwidgets3d.apk")
out = Path(sys.argv[2] if len(sys.argv) > 2 else "docs/ORIGINAL_DEX_ANALYSIS.md")
apk_obj = APK(str(apk))

manifest = [
    "## Manifest inventory",
    "",
    f"- Package: `{apk_obj.get_package()}`",
    f"- Min SDK: `{apk_obj.get_min_sdk_version()}`",
    f"- Target SDK: `{apk_obj.get_target_sdk_version()}`",
    "",
]
for label, values in [
    ("Permissions", apk_obj.get_permissions()),
    ("Activities", apk_obj.get_activities()),
    ("Receivers", apk_obj.get_receivers()),
    ("Services", apk_obj.get_services()),
    ("Providers", apk_obj.get_providers()),
]:
    manifest.append(f"### {label}")
    manifest.extend(f"- `{value}`" for value in values)
    manifest.append("")

rows = []
with zipfile.ZipFile(apk) as z:
    dex_names = sorted(n for n in z.namelist() if n.startswith("classes") and n.endswith(".dex"))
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
            rows.append((dex_name, cname, cls.get_superclassname(), cls.get_interfaces(), methods))

lines = [
    "# Original HTC Calendar DEX inventory",
    "",
    "Generated from the supplied original APK with Androguard. This is a static inventory, not proof of runtime compatibility.",
    "",
    *manifest,
    "## Classes and method references",
    "",
]
for dex_name, cname, superclass, interfaces, methods in rows:
    lines.append(f"### `{cname}` ({dex_name})")
    lines.append(f"- Superclass: `{superclass}`")
    lines.append(f"- Interfaces: `{interfaces}`")
    if not methods:
        lines.append("- No methods")
    for name, desc, refs in methods:
        lines.append(f"- `{name}{desc}`")
        for ref in refs:
            lines.append(f"  - `{ref}`")
    lines.append("")
out.parent.mkdir(parents=True, exist_ok=True)
out.write_text("\n".join(lines), encoding="utf-8")
print(f"DEX inventory written: {out}; classes={len(rows)}; methods={sum(len(x[4]) for x in rows)}")
