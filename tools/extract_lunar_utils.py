#!/usr/bin/env python3
"""Extract exact Androguard instruction traces for the original HTC LunarUtils class."""
from __future__ import annotations
import argparse
import zipfile
from pathlib import Path
from androguard.core.dex import DEX

TARGET = "Lcom/htc/htccalendarwidgets/LunarUtils;"

def extract(apk_path: Path):
    matches = []
    with zipfile.ZipFile(apk_path) as archive:
        dex_names = sorted(n for n in archive.namelist()
                           if n.startswith("classes") and n.endswith(".dex"))
        for dex_name in dex_names:
            dex = DEX(archive.read(dex_name))
            for cls in dex.get_classes():
                if cls.get_name() != TARGET:
                    continue
                fields = []
                for field in cls.get_fields():
                    try:
                        initial = field.get_init_value()
                        value = initial.get_value() if initial is not None else None
                    except Exception:
                        value = None
                    fields.append((field.get_name(), field.get_descriptor(), value))
                methods = []
                for method in cls.get_methods():
                    code = method.get_code()
                    instructions = []
                    if code:
                        offset = 0
                        for ins in code.get_bc().get_instructions():
                            instructions.append({
                                "offset": offset,
                                "opcode": ins.get_name(),
                                "output": ins.get_output() or "",
                            })
                            offset += ins.get_length()
                    methods.append({
                        "name": method.get_name(),
                        "descriptor": method.get_descriptor(),
                        "access": method.get_access_flags_string(),
                        "registers": code.get_registers_size() if code else 0,
                        "instructions": instructions,
                    })
                matches.append({"dex": dex_name, "fields": fields, "methods": methods})
    if not matches:
        raise SystemExit("Original LunarUtils class not found in APK")
    return matches

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("apk", type=Path, nargs="?", default=Path("original/htccalendarwidgets3d.apk"))
    ap.add_argument("--output", type=Path, default=Path("docs/ORIGINAL_LUNAR_UTILS_TRACE.md"))
    args = ap.parse_args()
    matches = extract(args.apk)
    lines = [
        "# Original HTC LunarUtils DEX trace", "",
        "Generated directly from the supplied original APK with Androguard. Instruction order and string literals are preserved. This is the reference for porting HTC's lunar calendar conversion; it is not a reimplementation.", "",
    ]
    for match in matches:
        lines += [f'## DEX: {match["dex"]}', "", "### Fields", "",
                  "| Field | Type | Initial value |", "|---|---|---|"]
        for name, descriptor, value in match["fields"]:
            lines.append(f"| `{name}` | `{descriptor}` | `{value!r}` |")
        for method in match["methods"]:
            lines += ["", f'### `{method["name"]}{method["descriptor"]}`', "",
                      f'- Access: {method["access"]}',
                      f'- Registers: {method["registers"]}', "",
                      "```text"]
            for ins in method["instructions"]:
                lines.append(f'{ins["offset"]:04x}: {ins["opcode"]} {ins["output"]}'.rstrip())
            lines += ["```", ""]
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"Extracted {sum(len(m['methods']) for m in matches)} LunarUtils methods to {args.output}")

if __name__ == "__main__":
    main()
