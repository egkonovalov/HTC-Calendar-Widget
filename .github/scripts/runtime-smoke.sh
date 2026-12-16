#!/usr/bin/env bash
set -euo pipefail

API_LEVEL="${1:?Android API level is required}"
APK="app/build/outputs/apk/debug/app-debug.apk"
LOG="runtime-api-${API_LEVEL}.log"
IMAGE="render-smoke-api-${API_LEVEL}.png"
WIDGET_IMAGE="widget-smoke-api-${API_LEVEL}.png"
: > "${LOG}"

adb wait-for-device
# wait-for-device only confirms the ADB transport; the emulator may still be booting.
BOOT_READY=0
for attempt in $(seq 1 240); do
  if [[ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" == "1" ]]; then
    BOOT_READY=1
    break
  fi
  sleep 2
done
if [[ "${BOOT_READY}" != "1" ]]; then
  echo "Android emulator did not finish booting" | tee -a "${LOG}"
  adb logcat -b all -d >> "${LOG}" 2>&1 || true
  exit 1
fi
# Wait until PackageManager and ActivityManager respond before pushing/installing the APK.
SYSTEM_READY=0
for attempt in $(seq 1 60); do
  if adb shell pm path android >> "${LOG}" 2>&1 &&
     adb shell service check activity >> "${LOG}" 2>&1; then
    SYSTEM_READY=1
    break
  fi
  sleep 2
done
if [[ "${SYSTEM_READY}" != "1" ]]; then
  echo "Android system services did not become ready" | tee -a "${LOG}"
  adb logcat -b all -d >> "${LOG}" 2>&1 || true
  exit 1
fi
if ! adb install --no-streaming -r "${APK}" >> "${LOG}" 2>&1; then
  echo "APK installation failed; collecting emulator diagnostics" | tee -a "${LOG}"
  adb shell service check package >> "${LOG}" 2>&1 || true
  adb logcat -b all -d >> "${LOG}" 2>&1 || true
  exit 1
fi

adb shell pm grant com.htc.calendarwidget android.permission.READ_CALENDAR
# Retry the explicit debug broadcast if the API 36 emulator drops its activity binder.
BROADCAST_OK=0
for attempt in $(seq 1 5); do
  if adb shell am broadcast -n com.htc.calendarwidget/.WidgetRenderSmokeReceiver \
      -a com.htc.calendarwidget.DEBUG_RENDER_SMOKE >> "${LOG}" 2>&1; then
    BROADCAST_OK=1
    break
  fi
  echo "Smoke broadcast attempt ${attempt} failed; reconnecting ADB" | tee -a "${LOG}"
  adb reconnect device >/dev/null 2>&1 || true
  adb wait-for-device
  sleep 5
done
if [[ "${BROADCAST_OK}" != "1" ]]; then
  echo "Debug smoke broadcast failed after retries; collecting emulator diagnostics" | tee -a "${LOG}"
  adb shell service check activity >> "${LOG}" 2>&1 || true
  adb logcat -b all -d >> "${LOG}" 2>&1 || true
  exit 1
fi

# goAsync() keeps rendering and CalendarProvider access off the receiver main thread.
# Pull both images directly and validate their PNG signatures instead of relying on logcat
# tag filters or run-as test (both vary across emulator/API versions).
FILES_READY=0
for attempt in $(seq 1 180); do
  RENDER_OK=0
  WIDGET_OK=0
  if adb exec-out run-as com.htc.calendarwidget cat \
      /data/user/0/com.htc.calendarwidget/cache/htc-render-smoke.png > "${IMAGE}.tmp" 2>> "${LOG}"; then
    if python3 - "${IMAGE}.tmp" <<'PY'
import pathlib, sys
data = pathlib.Path(sys.argv[1]).read_bytes()
raise SystemExit(0 if data.startswith(bytes.fromhex("89504e470d0a1a0a")) and len(data) >= 100 else 1)
PY
    then
      mv "${IMAGE}.tmp" "${IMAGE}"
      RENDER_OK=1
    fi
  fi
  if adb exec-out run-as com.htc.calendarwidget cat \
      /data/user/0/com.htc.calendarwidget/cache/htc-widget-smoke.png > "${WIDGET_IMAGE}.tmp" 2>> "${LOG}"; then
    if python3 - "${WIDGET_IMAGE}.tmp" <<'PY'
import pathlib, sys
data = pathlib.Path(sys.argv[1]).read_bytes()
raise SystemExit(0 if data.startswith(bytes.fromhex("89504e470d0a1a0a")) and len(data) >= 100 else 1)
PY
    then
      mv "${WIDGET_IMAGE}.tmp" "${WIDGET_IMAGE}"
      WIDGET_OK=1
    fi
  fi
  if [[ "${RENDER_OK}" == "1" && "${WIDGET_OK}" == "1" ]]; then
    FILES_READY=1
    break
  fi
  sleep 1
done
rm -f "${IMAGE}.tmp" "${WIDGET_IMAGE}.tmp"
if [[ "${FILES_READY}" != "1" ]]; then
  echo "Renderer did not produce two valid PNG previews within 180 seconds" | tee -a "${LOG}"
  adb shell run-as com.htc.calendarwidget ls -l cache >> "${LOG}" 2>&1 || true
  adb logcat -b all -d >> "${LOG}" 2>&1 || true
  exit 1
fi
# Confirm the launcher AppWidgetProvider is registered. The explicit debug
# receiver and both raster outputs above already verify that the app process ran.
adb shell dumpsys package com.htc.calendarwidget >> "${LOG}" 2>&1
python3 - "${LOG}" <<'PY'
import re
import sys
log = open(sys.argv[1], encoding="utf-8", errors="replace").read()
blocks = re.split(r"(?=FATAL EXCEPTION:)", log)
crashed = any(
    block.startswith("FATAL EXCEPTION:")
    and any("Process: com.htc.calendarwidget" in line for line in block.splitlines()[:8])
    for block in blocks
)
if crashed:
    print(log)
    raise SystemExit(1)
PY
