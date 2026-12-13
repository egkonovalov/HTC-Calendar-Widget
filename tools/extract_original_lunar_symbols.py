#!/usr/bin/env python3
"""Extract original HTC LunarUtils strings and arrays from apktool output."""
from __future__ import annotations
import argparse, json
import xml.etree.ElementTree as ET
from pathlib import Path

TARGET_IDS = {
    2131296256: "mCnMonths", 2131296257: "mCnDays",
    2131296258: "mCnDaysSmall", 2131296259: "mCnGans",
    2131296260: "mCnZhis", 2131296261: "mCnZodiacs",
    2131296262: "mSolarTerms", 2131296263: "SolarHolidays",
    2131296264: "SolarHolidays_date", 2131296265: "LunarHolidays",
    2131296266: "LunarHolidays_date",
}
ANDROID_NS = "{http://schemas.android.com/apk/res/android}"

def content_text(element):
    return "".join(element.itertext()).strip()

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("decoded", type=Path)
    parser.add_argument("--output", type=Path, default=Path("build/reports/original-htc-lunar-symbols.json"))
    parser.add_argument("--report", type=Path, default=Path("docs/ORIGINAL_LUNAR_SYMBOLS.md"))
    args = parser.parse_args()
    public_xml = args.decoded / "res/values/public.xml"
    if not public_xml.exists():
        raise SystemExit(f"Missing apktool resource map: {public_xml}")
    found = {}
    for item in ET.parse(public_xml).getroot():
        raw_id = item.get("id")
        if raw_id:
            try: numeric_id = int(raw_id, 16)
            except ValueError: continue
            if numeric_id in TARGET_IDS:
                found[numeric_id] = item.get("name")
    missing = set(TARGET_IDS) - set(found)
    if missing:
        raise SystemExit("Resource IDs absent: " + ", ".join(map(str, sorted(missing))))
    resources = {found[k]: {"resourceId": k, "variants": []} for k in TARGET_IDS}
    for xml_path in sorted((args.decoded / "res").glob("values*/*.xml")):
        try: root = ET.parse(xml_path).getroot()
        except ET.ParseError: continue
        for element in root:
            name = element.get(ANDROID_NS + "name") or element.get("name")
            if name not in resources: continue
            if element.tag in {"string", "item"}:
                kind, value = "string", content_text(element)
            elif element.tag in {"string-array", "array"}:
                kind = element.tag
                value = [content_text(child) for child in element.findall("item")]
            elif element.tag == "plurals":
                kind = "plurals"
                value = [{"quantity": child.get("quantity"), "value": content_text(child)} for child in element]
            else: continue
            resources[name]["variants"].append({"qualifier": xml_path.parent.name, "kind": kind, "value": value})
    for name, data in resources.items():
        if not data["variants"]:
            raise SystemExit(f"No decoded values for {name}")
    result = {"source": "original/htccalendarwidgets3d.apk", "class": "com.htc.htccalendarwidgets.LunarUtils", "resources": resources}
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    lines = ["# Original HTC lunar calendar symbols", "",
             "Decoded from the supplied original APK resource table with apktool. Values and locale qualifiers are preserved; no external labels are substituted.", ""]
    for name, data in resources.items():
        lines += [f"## {name} (resource ID {data['resourceId']})", ""]
        for variant in data["variants"]:
            lines.append(f"- Qualifier: {variant['qualifier']}; type: {variant['kind']}")
            values = variant["value"] if isinstance(variant["value"], list) else [variant["value"]]
            lines.extend(f"  - {v}" for v in values)
        lines.append("")
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text("\n".join(lines), encoding="utf-8")
    print(f"Extracted {len(resources)} original HTC lunar resources")

if __name__ == "__main__":
    main()
