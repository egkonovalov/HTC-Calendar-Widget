#!/usr/bin/env bash
set -euo pipefail
APK="${1:?usage: integrate-sense4.sh /path/to/Sense4-Weather-v0.2.2.apk}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
MODULE="$ROOT/port/htc-clock3d-android-adapter"
APP="$MODULE/app"
TMP="${RUNNER_TEMP:-/tmp}/sense4-integration"
rm -rf "$TMP"
mkdir -p "$TMP"
echo "063f8ede581164341b6f9adb845fd56bd9d0a517cff848d79f14b2bf9cbe37da  $APK" | sha256sum -c -
apktool d -f "$APK" -o "$TMP/decoded" >/dev/null
jadx --no-res -d "$TMP/jadx" "$APK" >/dev/null
SRC="$TMP/jadx/sources/io/github/neptaligonzalez7/weather4"
test -d "$SRC"
DEST="$APP/src/main/java/io/github/neptaligonzalez7/weather4"
mkdir -p "$DEST"
for f in "$SRC"/*.java; do
  name="$(basename "$f")"
  [[ "$name" == "R.java" ]] && continue
  python3 - "$f" "$DEST/$name" <<'PY'
import pathlib,sys
src=pathlib.Path(sys.argv[1]).read_text(encoding="utf-8")
needle="package io.github.neptaligonzalez7.weather4;"
if needle not in src: raise SystemExit("Unexpected Sense4 package in "+sys.argv[1])
src=src.replace(needle,needle+"\n\nimport com.egkonovalov.htcsenseclock.R;",1)
pathlib.Path(sys.argv[2]).write_text(src,encoding="utf-8")
PY
done
# Copy original resources/assets. The host has no matching Sense4 resource names;
# merge strings.xml to retain the host app label and namespace.
python3 - "$TMP/decoded" "$APP/src/main" <<'PY'
import pathlib,shutil,sys,xml.etree.ElementTree as ET
decoded=pathlib.Path(sys.argv[1]); main=pathlib.Path(sys.argv[2])
res=decoded/"res"; dest=main/"res"; dest.mkdir(parents=True,exist_ok=True)
for folder in res.iterdir():
    if not folder.is_dir(): continue
    target=dest/folder.name
    target.mkdir(parents=True,exist_ok=True)
    for item in folder.iterdir():
        if folder.name=="values" and item.name=="public.xml": continue
        if item.name=="strings.xml" and folder.name.startswith("values"):
            host=target/item.name
            original=ET.parse(item).getroot()
            if host.exists():
                merged=ET.parse(host).getroot()
                existing={e.attrib.get("name") for e in merged}
                for e in list(original):
                    if e.tag=="string" and e.attrib.get("name")=="app_name":
                        e.attrib["name"]="sense4_app_name"
                    name=e.attrib.get("name")
                    if name and name not in existing:
                        merged.append(e)
                ET.ElementTree(merged).write(host,encoding="utf-8",xml_declaration=True)
            else:
                for e in original:
                    if e.tag=="string" and e.attrib.get("name")=="app_name":
                        e.attrib["name"]="sense4_app_name"
                ET.ElementTree(original).write(host,encoding="utf-8",xml_declaration=True)
            continue
        out=target/item.name
        if out.exists(): raise SystemExit("Sense4 resource collision: "+str(out))
        shutil.copy2(item,out)
assets=decoded/"assets"
if assets.exists():
    target=main/"assets"; target.mkdir(parents=True,exist_ok=True)
    for item in assets.iterdir():
        out=target/item.name
        if out.exists(): raise SystemExit("Sense4 asset collision: "+str(out))
        if item.is_dir(): shutil.copytree(item,out)
        else: shutil.copy2(item,out)
PY
python3 - "$APP/src/main/AndroidManifest.xml" <<'PY'
import pathlib,sys,xml.etree.ElementTree as ET
p=pathlib.Path(sys.argv[1]); tree=ET.parse(p); root=tree.getroot()
A="{http://schemas.android.com/apk/res/android}"
existing={x.attrib.get(A+"name") for x in root.findall("uses-permission")}
for permission in ("android.permission.ACCESS_NETWORK_STATE","android.permission.USE_EXACT_ALARM"):
    if permission not in existing: ET.SubElement(root,"uses-permission",{A+"name":permission})
app=root.find("application")
def add(tag,attrs,actions=()):
    name=attrs.get(A+"name")
    for old in app.findall(tag):
        if old.attrib.get(A+"name")==name: return
    node=ET.SubElement(app,tag,attrs)
    if actions:
        f=ET.SubElement(node,"intent-filter")
        for action,category in actions:
            ET.SubElement(f,"action",{A+"name":action})
            if category: ET.SubElement(f,"category",{A+"name":category})
add("activity",{A+"name":"io.github.neptaligonzalez7.weather4.WeatherActivity",A+"exported":"true",A+"label":"@string/sense4_app_name",A+"screenOrientation":"portrait",A+"theme":"@style/Theme.Weather"},[( "android.intent.action.MAIN",None),("android.intent.category.LAUNCHER",None)])
for cls,theme,soft in [
 ("AddCityActivity","@style/Theme.Weather.List","adjustResize|stateVisible"),
 ("EditCitiesActivity","@style/Theme.Weather.List",None),
 ("ZonePickerActivity","@style/Theme.Weather.List","adjustResize|stateHidden"),
 ("WeatherCityActivity","@style/Theme.Weather.List",None)]:
    attrs={A+"name":"io.github.neptaligonzalez7.weather4."+cls,A+"exported":"false",A+"theme":theme}
    if soft: attrs[A+"windowSoftInputMode"]=soft
    add("activity",attrs)
add("service",{A+"name":"io.github.neptaligonzalez7.weather4.WeatherRefreshJob",A+"exported":"false",A+"permission":"android.permission.BIND_JOB_SERVICE"})
add("receiver",{A+"name":"io.github.neptaligonzalez7.weather4.ClockTickReceiver",A+"exported":"false"})
ET.indent(tree,space="    ")
tree.write(p,encoding="utf-8",xml_declaration=True)
PY
echo "Sense4 integration staged: $(find "$DEST" -name '*.java' | wc -l) Java classes; resources $(find "$APP/src/main/res" -type f | wc -l)"
