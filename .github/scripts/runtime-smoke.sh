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
PM_READY=0
for attempt in $(seq 1 60); do
  if adb shell pm path android >> "${LOG}" 2>&1 &&
     adb shell service check activity >> "${LOG}" 2>&1; then
    PM_READY=1
    break
  fi
  sleep 2
done
if [[ "${PM_READY}" != "1" ]]; then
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
# API 36 occasionally drops the activity binder immediately after boot. Retry the
# explicit debug broadcast without treating a transient ADB/Binder disconnect as
# an application crash; preserve diagnostics if all attempts fail.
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
sleep 2
adb exec-out run-as com.htc.calendarwidget cat \
  /data/user/0/com.htc.calendarwidget/cache/htc-render-smoke.png > "${IMAGE}"
test -s "${IMAGE}"
adb exec-out run-as com.htc.calendarwidget cat \
  /data/user/0/com.htc.calendarwidget/cache/htc-widget-smoke.png > "${WIDGET_IMAGE}"
test -s "${WIDGET_IMAGE}"
adb shell pm query-receivers -a android.appwidget.action.APPWIDGET_UPDATE \
  | grep -q 'com.htc.calendarwidget'

adb logcat -d -s AndroidRuntime:E HtcRenderSmoke:I > "${LOG}"
if grep -q 'RENDER_SMOKE_FAILED' "${LOG}"; then
  cat "${LOG}"
  exit 1
fi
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
