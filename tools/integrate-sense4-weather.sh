#!/usr/bin/env bash
# CI integration entrypoint: verified Sense4 v0.2.2 APK -> host Android module. Stable JADX 1.4.7 is selected by the workflow.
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

# Repair the small set of JADX 1.4.7 type/checked-exception reconstruction defects.
python3 - "$DEST" <<'PYFIX'
import pathlib,re,sys,subprocess
root=pathlib.Path(sys.argv[1])
p=root/"WeatherActivity.java"
s=p.read_text(encoding="utf-8")
s=re.sub(r'\n\s*try\s*\{\s*\}\s*catch\s*\(IOException e\)\s*\{\s*failed\s*=\s*true;\s*\}\s*\n', '\n', s, count=1)
s=re.sub(r'(?m)^(\s*)String json = OpenMeteo\.forecast\(c\.lat, c\.lon\);',
         r'\1String json;\n\1try {\n\1    json = OpenMeteo.forecast(c.lat, c.lon);\n\1} catch (IOException e) {\n\1    failed = true;\n\1    continue;\n\1}', s, count=1)
p.write_text(s,encoding="utf-8")
p=root/"WeatherScene.java"
s=p.read_text(encoding="utf-8")
s=s.replace("int i3 = true;", "int i3 = 1;")
s=s.replace("i3 = true;", "i3 = 1;")
s=s.replace("weatherScene.sprite[i8] = in.readUnsignedByte() != 0 ? i3 : c2;",
            "weatherScene.sprite[i8] = in.readUnsignedByte() != 0 ? i3 != 0 : c2 != 0;")
s=s.replace("weatherScene.visible[i8] = in.readUnsignedByte() != 0 ? i3 : c2;",
            "weatherScene.visible[i8] = in.readUnsignedByte() != 0 ? i3 != 0 : c2 != 0;")
p.write_text(s,encoding="utf-8")
p=root/"Headlines.java"
s=p.read_text(encoding="utf-8")
s=s.replace("Date d = link == null ? null : rfc822.parse(link);",
            "Date d = null;\n                        try { d = link == null ? null : rfc822.parse(link); }\n                        catch (ParseException e2) { d = null; }")
s=re.sub(r'try\s*\{\s*time2\s*=\s*d\.getTime\(\);\s*time\s*=\s*time2;\s*\}\s*catch\s*\(ParseException e2\)\s*\{\s*time\s*=\s*0;\s*\}',
         'time2 = d.getTime();\n                            time = time2;', s, count=1)
if "rfc822.parse(link)" not in s: raise SystemExit("RSS date parser patch failed")
s=re.sub(r"try\s*\{\s*time2\s*=\s*d\.getTime\(\);\s*\}\s*catch\s*\(ParseException e2\)\s*\{\s*time\s*=\s*0;\s*\}", "time2 = d.getTime();", s, count=1)
p.write_text(s,encoding="utf-8")
p=root/"MinuteClocks.java"
s=p.read_text(encoding="utf-8")
s=s.replace("DateUtils.getRelativeTimeSpanString(s.time, System.currentTimeMillis(), 60000L) : \"\";",
            "DateUtils.getRelativeTimeSpanString(s.time, System.currentTimeMillis(), 60000L).toString() : \"\";")
p.write_text(s,encoding="utf-8")

# JADX cannot reconstruct WeatherActivity.stale(); replace its throwing stub with
# the original 30-minute cache-age check so onResume() never crashes.
p=root/"WeatherActivity.java"
s=p.read_text(encoding="utf-8")
pattern=r"(?s)    private boolean stale\(\)\s*\{.*?\n    \}\n\n    private void firstRun\(\)"
replacement="""    private boolean stale() {
        long now = System.currentTimeMillis();
        for (City city : this.cities) {
            Forecast forecast = this.forecasts.get(city.key());
            if (forecast == null || now - forecast.fetchedAt > 1800000L) {
                return true;
            }
        }
        return false;
    }

    private void firstRun()"""
s2,n=re.subn(pattern,lambda m: replacement,s,count=1)
if n != 1: raise SystemExit("WeatherActivity.stale() decompiler stub was not replaced")
if 'throw new UnsupportedOperationException("Method not decompiled: io.github.neptaligonzalez7.weather4.WeatherActivity.stale()' in s2:
    raise SystemExit("WeatherActivity.stale() still contains throwing stub")
p.write_text(s2,encoding="utf-8")

# Keep the HTC widget on the original Sense4 city list and per-city forecast files.
p=root/"WeatherWidgets.java"
s=p.read_text(encoding="utf-8")
s=s.replace("import android.content.ComponentName;", "import android.content.ComponentName;\nimport com.egkonovalov.htcsenseclock.HtcSenseClockWidgetProvider;")
old="""        if (flips > 0) {
            MinuteClocks.updateAll(c);
        }
        schedule(c, total2 + flips > 0 || MinuteClocks.hasFeedWidgets(c));"""
new="""        if (flips > 0) {
            MinuteClocks.updateAll(c);
        }
        boolean hasHtcWidget = m.getAppWidgetIds(new ComponentName(c, HtcSenseClockWidgetProvider.class)).length > 0;
        if (hasHtcWidget) HtcSenseClockWidgetProvider.refreshFromSense4(c);
        schedule(c, total2 + flips > 0 || MinuteClocks.hasFeedWidgets(c) || hasHtcWidget);"""
if old not in s: raise SystemExit("WeatherWidgets.updateAll patch target missing")
s=s.replace(old,new,1)
old="""        }
        return out;
    }

    private static void schedule(Context c, boolean on) {"""
new="""        }
        if (m.getAppWidgetIds(new ComponentName(c, HtcSenseClockWidgetProvider.class)).length > 0 && !cities.isEmpty()) {
            Store store = new Store(c);
            int index = Math.max(0, Math.min(store.prefs.getInt("index", 0), cities.size() - 1));
            City selected = cities.get(index);
            if (!out.contains(selected)) out.add(selected);
        }
        return out;
    }

    private static void schedule(Context c, boolean on) {"""
new="""        }
        if (m.getAppWidgetIds(new ComponentName(c, HtcSenseClockWidgetProvider.class)).length > 0 && !cities.isEmpty()) {
            Store store = new Store(c);
            int index = Math.max(0, Math.min(store.prefs.getInt("index", 0), cities.size() - 1));
            City selected = cities.get(index);
            if (!out.contains(selected)) out.add(selected);
        }
        return out;
    }

    private static void schedule(Context c, boolean on) {"""
if old not in s: raise SystemExit("WeatherWidgets.widgetCities patch target missing")
s=s.replace(old,new,1)
p.write_text(s,encoding="utf-8")

# Persist the Sense4-selected city into the HTC widget immediately when the app closes.
p=root/"WeatherActivity.java"
s=p.read_text(encoding="utf-8")
old='this.store.prefs.edit().putInt(INDEX, this.index).putInt(TAB, this.tab).apply();'
new=old+'\n        com.egkonovalov.htcsenseclock.HtcSenseClockWidgetProvider.refreshFromSense4(this);'
if old not in s: raise SystemExit("WeatherActivity onPause selection save target missing")
s=s.replace(old,new,1)
p.write_text(s,encoding="utf-8")

# Mirror vertical city swipes to the HTC widget immediately, not only on activity pause.
p=root/"WeatherActivity.java"
s=p.read_text(encoding="utf-8")
old="""        this.index = next;
        show();"""
new="""        this.index = next;
        this.store.prefs.edit().putInt(INDEX, this.index).apply();
        com.egkonovalov.htcsenseclock.HtcSenseClockWidgetProvider.refreshFromSense4(this);
        show();"""
if old not in s: raise SystemExit("WeatherActivity switchCity target missing")
s=s.replace(old,new,1)
p.write_text(s,encoding="utf-8")
PYFIX
python3 - "$TMP/decoded" "$APP/src/main" <<'PY'
import pathlib,shutil,sys,xml.etree.ElementTree as ET
decoded=pathlib.Path(sys.argv[1]); main=pathlib.Path(sys.argv[2])
res=decoded/"res"; dest=main/"res"; dest.mkdir(parents=True,exist_ok=True)
for folder in res.iterdir():
    if not folder.is_dir(): continue
    target=dest/folder.name; target.mkdir(parents=True,exist_ok=True)
    for item in folder.iterdir():
        if folder.name=="values" and item.name=="public.xml": continue
        if item.name=="strings.xml" and folder.name.startswith("values"):
            host=target/item.name; original=ET.parse(item).getroot()
            if host.exists():
                merged=ET.parse(host).getroot(); existing={e.attrib.get("name") for e in merged}
                for e in list(original):
                    if e.tag=="string" and e.attrib.get("name")=="app_name": e.attrib["name"]="sense4_app_name"
                    name=e.attrib.get("name")
                    if name and name not in existing: merged.append(e)
                ET.ElementTree(merged).write(host,encoding="utf-8",xml_declaration=True)
            else:
                for e in original:
                    if e.tag=="string" and e.attrib.get("name")=="app_name": e.attrib["name"]="sense4_app_name"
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
python3 - "$APP/src/main/AndroidManifest.xml" "$TMP/decoded" <<'PY'
import pathlib,sys,xml.etree.ElementTree as ET
p=pathlib.Path(sys.argv[1]); decoded=pathlib.Path(sys.argv[2]); tree=ET.parse(p); root=tree.getroot()
A="{http://schemas.android.com/apk/res/android}"
existing={x.attrib.get(A+"name") for x in root.findall("uses-permission")}
for permission in ("android.permission.ACCESS_NETWORK_STATE","android.permission.USE_EXACT_ALARM"):
    if permission not in existing: ET.SubElement(root,"uses-permission",{A+"name":permission})
app=root.find("application")
# Restore every original Sense4 home-screen widget provider. The Java/resources
# are integrated above, but the original APK manifest is a separate source of
# AppWidgetProvider declarations and must be merged explicitly.
sense_manifest=decoded/"AndroidManifest.xml"
if sense_manifest.exists():
    sense_root=ET.parse(sense_manifest).getroot()
    sense_app=sense_root.find("application")
    sense_package=sense_root.attrib.get("package","")
    for receiver in sense_app.findall("receiver"):
        is_widget=any(
            meta.attrib.get(A+"name")=="android.appwidget.provider"
            for meta in receiver.findall("meta-data")
        )
        if not is_widget:
            continue
        clone=ET.fromstring(ET.tostring(receiver,encoding="unicode"))
        name=clone.attrib.get(A+"name","")
        if name.startswith(".") and sense_package:
            clone.set(A+"name",sense_package+name)
        elif "." not in name and sense_package:
            clone.set(A+"name",sense_package+"."+name)
        resolved=clone.attrib.get(A+"name")
        existing_receiver=next((x for x in app.findall("receiver")
                                if x.attrib.get(A+"name")==resolved),None)
        if existing_receiver is None:
            app.append(clone)
        else:
            existing_meta={m.attrib.get(A+"name") for m in existing_receiver.findall("meta-data")}
            for meta in clone.findall("meta-data"):
                if meta.attrib.get(A+"name") not in existing_meta:
                    existing_receiver.append(meta)
            existing_actions={a.attrib.get(A+"name") for f in existing_receiver.findall("intent-filter")
                              for a in f.findall("action")}
            for intent_filter in clone.findall("intent-filter"):
                actions={a.attrib.get(A+"name") for a in intent_filter.findall("action")}
                if not actions.issubset(existing_actions):
                    existing_receiver.append(intent_filter)
    print("Restored original Sense4 AppWidgetProvider receivers:",
          sum(1 for r in sense_app.findall("receiver")
              if any(m.attrib.get(A+"name")=="android.appwidget.provider"
                     for m in r.findall("meta-data"))))
def add(tag,attrs):
    name=attrs.get(A+"name")
    if not any(x.attrib.get(A+"name")==name for x in app.findall(tag)): ET.SubElement(app,tag,attrs)
add("activity",{A+"name":"io.github.neptaligonzalez7.weather4.WeatherActivity",A+"exported":"true",A+"label":"@string/sense4_app_name",A+"screenOrientation":"portrait",A+"theme":"@style/Theme.Weather"})
weather_activity=next(x for x in app.findall("activity") if x.attrib.get(A+"name")=="io.github.neptaligonzalez7.weather4.WeatherActivity")
if not any(y.tag=="intent-filter" and any(a.attrib.get(A+"name")=="android.intent.action.MAIN" for a in y.findall("action")) for y in weather_activity.findall("intent-filter")):
    launcher=ET.SubElement(weather_activity,"intent-filter")
    ET.SubElement(launcher,"action",{A+"name":"android.intent.action.MAIN"})
    ET.SubElement(launcher,"category",{A+"name":"android.intent.category.LAUNCHER"})
if A+"icon" not in app.attrib:
    app.set(A+"icon","@mipmap/ic_launcher")
for cls in ("AddCityActivity","EditCitiesActivity","ZonePickerActivity","WeatherCityActivity"):
    add("activity",{A+"name":"io.github.neptaligonzalez7.weather4."+cls,A+"exported":"false",A+"theme":"@style/Theme.Weather.List"})
add("service",{A+"name":"io.github.neptaligonzalez7.weather4.WeatherRefreshJob",A+"exported":"false",A+"permission":"android.permission.BIND_JOB_SERVICE"})
add("receiver",{A+"name":"io.github.neptaligonzalez7.weather4.ClockTickReceiver",A+"exported":"false"})
ET.indent(tree,space="    "); tree.write(p,encoding="utf-8",xml_declaration=True)
PY
echo "Sense4 integration staged: $(find "$DEST" -name '*.java' | wc -l) Java classes; resources $(find "$APP/src/main/res" -type f | wc -l)"
