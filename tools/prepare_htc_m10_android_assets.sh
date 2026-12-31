#!/usr/bin/env bash
set -euo pipefail
ROOT="${GITHUB_WORKSPACE:-$(pwd)}"
APP="$ROOT/port/htc-clock3d-android-adapter/app/src/main/assets"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cd "$ROOT"
curl -fL --retry 3 "https://github.com/egkonovalov/HTC-Calendar-Widget/releases/download/Arch/Widgets%2BHTC.zip" -o "$TMP/Widgets-HTC.zip"
curl -fL --retry 3 "https://raw.githubusercontent.com/MiCode/patchrom_sensation/9ab16c8fad4a599ca4cd158b41cf1689762117a3/stockrom/system/framework/com.htc.resources.apk" -o "$TMP/com.htc.resources.apk"
echo "06c9597c2f7815efc385e7bbccf6893d62e31137967f84ed8da1f91a4f35a933  $TMP/com.htc.resources.apk" | sha256sum -c -
curl -fL --retry 3 "https://raw.githubusercontent.com/MiCode/patchrom_sensation/9ab16c8fad4a599ca4cd158b41cf1689762117a3/stockrom/system/framework/framework-res.apk" -o "$TMP/framework-res.apk"
curl -fL --retry 3 "https://raw.githubusercontent.com/MiCode/patchrom_sensation/9ab16c8fad4a599ca4cd158b41cf1689762117a3/stockrom/system/app/HtcWeather3DWidget.apk" -o "$TMP/HtcWeather3DWidget.apk"
echo "691d26292d7e5ac80a3198e3a7da9447f2e17c5a40b1eb5c1b071f22071f81d9  $TMP/HtcWeather3DWidget.apk" | sha256sum -c -
for APK in HtcWeatherWallpaper.apk IdleScreen_Weather.apk Weather.apk WeatherLiveWallpaper.apk WeatherProvider.apk; do
  curl -fL --retry 3 "https://raw.githubusercontent.com/MiCode/patchrom_sensation/9ab16c8fad4a599ca4cd158b41cf1689762117a3/stockrom/system/app/$APK" -o "$TMP/$APK"
done
curl -fL --retry 3 "https://github.com/egkonovalov/HTC-Calendar-Widget/releases/download/original-htc-assets/New%2BDesire+Launcher+0.1.23-ru_sign.apk" -o "$TMP/NewDesireLauncher.apk"
echo "4c1bb9693e13c56113e2baadcd9724710e78748135692d3a3ff3ef85ca6b21eb  $TMP/NewDesireLauncher.apk" | sha256sum -c -
mkdir -p "$TMP/htc-m10-source/Port"
unzip -j -o "$TMP/HtcWeather3DWidget.apk" 'assets/Port/*.m10' -d "$TMP/htc-m10-source/Port"
python3 - "$TMP" <<'PY'
import io, pathlib, sys, zipfile
tmp=pathlib.Path(sys.argv[1])
archive=zipfile.ZipFile(tmp/"Widgets-HTC.zip")
def embedded(name):
    member=next((n for n in archive.namelist() if pathlib.PurePosixPath(n).name==name),None)
    if member is None: raise SystemExit("missing embedded original APK: "+name)
    return zipfile.ZipFile(io.BytesIO(archive.read(member)))
clock=embedded("com.htc.clock3dwidget-v315059916.apk")
weather_member=next(n for n in archive.namelist() if pathlib.PurePosixPath(n).name=="com.htc.widget3d.weather-v417057806.apk")
weather_bytes=archive.read(weather_member)
(tmp/"HtcClock3DWidget.apk").write_bytes(archive.read(next(n for n in archive.namelist() if pathlib.PurePosixPath(n).name=="com.htc.clock3dwidget-v315059916.apk")))
(tmp/"HtcWidget3DWeather.apk").write_bytes(weather_bytes)
weather=zipfile.ZipFile(io.BytesIO(weather_bytes))
scene_dir=tmp/"htc-weather-m-scenes"; scene_dir.mkdir(parents=True,exist_ok=True)
entries=[n for n in weather.namelist() if pathlib.PurePosixPath(n).name.startswith("weather_m_") and n.endswith(".m10")]
for member in entries: (scene_dir/pathlib.PurePosixPath(member).name).write_bytes(weather.read(member))
for apk,names in [(clock,("clock_weather_half.m10","clock_weather_small.m10")),(weather,("weather_scene.m10","weather_full.m10"))]:
    for filename in names:
        member=next((n for n in apk.namelist() if pathlib.PurePosixPath(n).name==filename and n.endswith(".m10")),None)
        if member is None: raise SystemExit("missing original M10 scene: "+filename)
        (tmp/"htc-m10-source"/filename).write_bytes(apk.read(member))
print("original_clock_scenes=2 original_weather_scenes=2 condition_scenes="+str(len(entries)))
PY
python3 tools/m10_v14_reader.py "$TMP"/htc-m10-source/*.m10 --json "$TMP/htc-m10-source/tree.json"
python3 tools/decode_m10_v14_properties.py "$TMP"/htc-m10-source/*.m10 --json "$TMP/htc-m10-source/properties.json"
python3 tools/export_m10_android_runtime.py "$TMP/htc-m10-source/properties.json" --tree-json "$TMP/htc-m10-source/tree.json" --output-dir "$APP/htc_m10"
python3 tools/m10_v14_reader.py "$TMP"/htc-weather-m-scenes/*.m10 --json "$TMP/htc-m10-v14-weather-tree.json"
python3 tools/decode_m10_v14_properties.py "$TMP"/htc-weather-m-scenes/*.m10 --json "$TMP/htc-m10-v14-weather-properties.json"
python3 tools/export_m10_android_runtime.py "$TMP/htc-m10-v14-weather-properties.json" --tree-json "$TMP/htc-m10-v14-weather-tree.json" --output-dir "$APP/htc_m10_weather"
test "$(find "$APP/htc_m10_weather" -name '*.json' | wc -l)" -eq 44
python3 tools/extract_htc_m10_textures.py --apk "$TMP/HtcClock3DWidget.apk" "$TMP/HtcWeather3DWidget.apk" "$TMP/NewDesireLauncher.apk" "$TMP/com.htc.resources.apk" "$TMP/framework-res.apk" "$TMP/HtcWeatherWallpaper.apk" "$TMP/IdleScreen_Weather.apk" "$TMP/HtcWidget3DWeather.apk" "$TMP/Weather.apk" "$TMP/WeatherLiveWallpaper.apk" "$TMP/WeatherProvider.apk" --scenes "$TMP/htc-m10-source/clock_weather_half.m10" "$TMP/htc-m10-source/clock_weather_small.m10" "$TMP/htc-m10-source/weather_scene.m10" "$TMP/htc-m10-source/weather_full.m10" "$TMP/htc-weather-m-scenes" --output "$APP/htc_textures" --candidate-output "$ROOT/port/htc-clock3d-android-adapter/app/build/outputs/htc-texture-candidates"
python3 tools/decode_m10_v2_scene_nodes.py "$TMP/htc-m10-source/Port" --json "$TMP/htc-m10-v2.json" --report "$TMP/htc-m10-v2.md"
python3 tools/export_m10_v2_android_runtime.py "$TMP/htc-m10-v2.json" --output-dir "$TMP/htc-m10-v2-runtime"
mkdir -p "$APP/htc_m10_weather_clock"
cp "$TMP"/htc-m10-v2-runtime/s_*.m10.json "$APP/htc_m10_weather_clock/"
test "$(find "$APP/htc_m10_weather_clock" -name 's_*.m10.json' | wc -l)" -eq 40
python3 tools/extract_m10_v2_named_textures.py --scenes "$TMP/htc-m10-v2.json" --apk "$TMP/HtcClock3DWidget.apk" "$TMP/HtcWeather3DWidget.apk" "$TMP/NewDesireLauncher.apk" "$TMP/com.htc.resources.apk" "$TMP/framework-res.apk" "$TMP/HtcWeatherWallpaper.apk" "$TMP/IdleScreen_Weather.apk" "$TMP/HtcWidget3DWeather.apk" "$TMP/Weather.apk" "$TMP/WeatherLiveWallpaper.apk" "$TMP/WeatherProvider.apk" --output "$APP/htc_textures"
python3 tools/recreate_missing_htc_weather_textures.py --output "$APP/htc_textures"
python3 -m unittest discover -s tests -p 'test_decode_m10_transform_properties.py' -v
python3 -m unittest discover -s tests -p 'test_export_m10_v2_android_runtime.py' -v
python3 -m unittest discover -s tests -p 'test_extract_m10_v2_named_textures.py' -v
python3 -m unittest discover -s tests -p 'test_recreate_missing_htc_weather_textures.py' -v
python3 -m unittest discover -s tests -p 'test_m10_v14_properties.py' -v
python3 -m unittest discover -s tests -p 'test_extract_htc_m10_textures.py' -v
python3 -m unittest discover -s tests -p 'test_export_m10_android_runtime.py' -v
echo "M10 assets staged:"
find "$APP/htc_m10" "$APP/htc_m10_weather" "$APP/htc_m10_weather_clock" -type f | wc -l
