#!/usr/bin/env bash
set -euo pipefail

API_LEVEL="${1:?Android API level is required}"
APK="app/build/outputs/apk/debug/app-debug.apk"
LOG="runtime-api-${API_LEVEL}.log"
IMAGE="render-smoke-api-${API_LEVEL}.png"
WIDGET_IMAGE="widget-smoke-api-${API_LEVEL}.png"
: > "${LOG}"

adb wait-for-device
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

SYSTEM_READY=0
STABLE_CHECKS=0
for attempt in $(seq 1 180); do
  # "service check" exits successfully even when a service is absent on some
  # Android releases. Inspect its output, and require both core services plus
  # PackageManager to answer repeatedly before attempting installation.
  ACTIVITY_SERVICE="$(adb shell service check activity 2>/dev/null | tr -d '\\r' || true)"
  PACKAGE_SERVICE="$(adb shell service check package 2>/dev/null | tr -d '\\r' || true)"
  PACKAGE_PATH="$(adb shell pm path android 2>/dev/null | tr -d '\\r' || true)"
  {
    echo "Readiness check ${attempt}: ${ACTIVITY_SERVICE}; ${PACKAGE_SERVICE}; ${PACKAGE_PATH}"
  } >> "${LOG}"
  if grep -q 'Service activity: found' <<< "${ACTIVITY_SERVICE}" &&
     grep -q 'Service package: found' <<< "${PACKAGE_SERVICE}" &&
     grep -q '^package:' <<< "${PACKAGE_PATH}"; then
    STABLE_CHECKS=$((STABLE_CHECKS + 1))
    if [[ "${STABLE_CHECKS}" -ge 5 ]]; then
      SYSTEM_READY=1
      break
    fi
  else
    STABLE_CHECKS=0
  fi
  sleep 2
done
if [[ "${SYSTEM_READY}" != "1" ]]; then
  echo "Android system services did not become ready" | tee -a "${LOG}"
  adb logcat -b all -d >> "${LOG}" 2>&1 || true
  exit 1
fi

INSTALL_OK=0
for attempt in $(seq 1 8); do
  if adb install --no-streaming -r "${APK}" >> "${LOG}" 2>&1; then
    INSTALL_OK=1
    break
  fi
  echo "APK installation attempt ${attempt} failed; waiting for PackageManager" | tee -a "${LOG}"
  adb shell service check package >> "${LOG}" 2>&1 || true
  adb reconnect device >/dev/null 2>&1 || true
  adb wait-for-device
  sleep 10
done
if [[ "${INSTALL_OK}" != "1" ]]; then
  echo "APK installation failed after retries; collecting emulator diagnostics" | tee -a "${LOG}"
  adb shell dumpsys package com.htc.calendarwidget >> "${LOG}" 2>&1 || true
  adb logcat -b all -d >> "${LOG}" 2>&1 || true
  exit 1
fi

# The debug-only Activity intentionally has no launcher intent-filter.
# resolve-activity cannot find it; use the explicit component launch below.

# Do not use am start -W: its ActivityManager wait can time out on slow emulators
# even when the Activity is eventually launched. The renderer has its own status file.
START_OUTPUT="$(adb shell am start -n com.htc.calendarwidget/.WidgetRenderSmokeActivity 2>&1 | tr -d '\r' || true)"
echo "${START_OUTPUT}" | tee -a "${LOG}"
if grep -Eq 'Error:|Exception|does not exist|unable to resolve' <<< "${START_OUTPUT}" ||
   ! grep -q 'Starting: Intent' <<< "${START_OUTPUT}"; then
  echo "Smoke Activity launch command failed" | tee -a "${LOG}"
  adb shell dumpsys activity activities >> "${LOG}" 2>&1 || true
  adb logcat -b all -d >> "${LOG}" 2>&1 || true
  exit 1
fi

STATUS=""
for attempt in $(seq 1 300); do
  STATUS="$(adb shell run-as com.htc.calendarwidget cat /data/user/0/com.htc.calendarwidget/cache/htc-widget-smoke-status.txt 2>/dev/null | tr -d '\r' || true)"
  if [[ "${STATUS}" == "DONE" ]]; then
    break
  fi
  if [[ "${STATUS}" == ERROR:* ]]; then
    echo "Smoke Activity reported: ${STATUS}" | tee -a "${LOG}"
    adb logcat -b all -d >> "${LOG}" 2>&1 || true
    exit 1
  fi
  sleep 1
done
if [[ "${STATUS}" != "DONE" ]]; then
  echo "Smoke Activity did not finish within 300 seconds (last status: ${STATUS:-none})" | tee -a "${LOG}"
  adb shell run-as com.htc.calendarwidget ls -l cache >> "${LOG}" 2>&1 || true
  adb shell dumpsys activity activities >> "${LOG}" 2>&1 || true
  adb logcat -b all -d >> "${LOG}" 2>&1 || true
  exit 1
fi

adb exec-out run-as com.htc.calendarwidget cat /data/user/0/com.htc.calendarwidget/cache/htc-render-smoke.png > "${IMAGE}"
adb exec-out run-as com.htc.calendarwidget cat /data/user/0/com.htc.calendarwidget/cache/htc-widget-smoke.png > "${WIDGET_IMAGE}"
python3 - "${IMAGE}" "${WIDGET_IMAGE}" <<'PY'
import pathlib, sys
signature = bytes.fromhex("89504e470d0a1a0a")
for name in sys.argv[1:]:
    data = pathlib.Path(name).read_bytes()
    if not data.startswith(signature) or len(data) < 100:
        raise SystemExit(f"Invalid or empty PNG: {name}")
    print(f"Validated {name}: {len(data)} bytes")
PY

adb shell dumpsys package com.htc.calendarwidget >> "${LOG}" 2>&1
adb logcat -b all -d >> "${LOG}" 2>&1 || true
python3 - "${LOG}" <<'PY'
import re, sys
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
