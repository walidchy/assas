#!/usr/bin/env bash
# Restarts the connected device and checks that the guard still stands in front of a locked app.
# Used by CI on an emulator. On a phone it replaces the Assas data and turns the guard on.
set -euo pipefail
cd "$(dirname "$0")/.."

APP=ma.assas.app
GAME=ma.assas.app.test
SERVICE=$APP/$APP.guard.GuardAccessibilityService
OUT=${1:-app/build/outputs/device-shots}
mkdir -p "$OUT"

front() { adb shell dumpsys activity activities | grep -oE 'ResumedActivity[=:] *ActivityRecord\{[^}]*' | head -1 | awk '{print $(NF-1), $NF}'; }

wait_front() { # wait_front <pattern> <seconds>
  for _ in $(seq "$2"); do
    if front | grep -q "$1"; then return 0; fi
    sleep 1
  done
  adb exec-out screencap -p > "$OUT/FAILED-$3.png" || true
  echo "FAILED ($3): expected $1 in front within $2 s, saw: $(front)" >&2
  return 1
}

adb install -r -t app/build/outputs/apk/debug/app-debug.apk
adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk

# A finished setup with one locked app, written where the app keeps its state.
adb shell am force-stop $APP
adb shell "run-as $APP mkdir -p files/datastore"
echo "{\"onboarded\":true,\"lockedPackages\":[\"$GAME\"]}" | adb shell "run-as $APP sh -c 'cat > files/datastore/assas_state.json'"
adb shell settings put secure enabled_accessibility_services $SERVICE
adb shell settings put secure accessibility_enabled 1

echo "Restarting the device…"
adb reboot
adb wait-for-device
until [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; do sleep 2; done
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard

# The system starts the service some seconds after the home screen. What was opened before that must not stay.
adb shell am start -n $GAME/$APP.fake.FakeGameActivity
for _ in $(seq 90); do
  if ! front | grep -q FakeGameActivity; then away=yes; break; fi
  sleep 1
done
if [ -z "${away:-}" ]; then echo "FAILED: an app opened before the guard arrived stayed open" >&2; exit 1; fi
echo "OK: an app opened before the guard arrived did not stay open."

for try in 1 2 3; do
  adb shell input keyevent KEYCODE_HOME
  adb shell am start -n $GAME/$APP.fake.FakeGameActivity
  if [ "$try" = 3 ]; then wait_front "GuardActivity" 20 after-reboot; elif wait_front "GuardActivity" 12 early 2>/dev/null; then break; fi
done
adb exec-out screencap -p > "$OUT/after-reboot.png"
echo "OK: after a restart the guard still stops the locked app."

# The system may end the app's process at any time to save memory: the guard must come back alone.
# Android 10 does not let run-as send the hard signal, the soft one ends the process as well.
adb shell input keyevent KEYCODE_HOME
before=$(adb shell pidof $APP | tr -d '\r')
adb shell "run-as $APP sh -c 'kill -9 $before 2>/dev/null || kill -TERM $before'"
sleep 10
if [ "$(adb shell pidof $APP | tr -d '\r')" = "$before" ]; then echo "FAILED: the process $before did not end" >&2; exit 1; fi
adb shell am start -n $GAME/$APP.fake.FakeGameActivity
wait_front "GuardActivity" 30 after-process-death
echo "OK: after its process was ended the guard came back."

# An app that arrives later is locked too, until a parent has looked at it.
adb uninstall $GAME
sleep 2
adb install -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
sleep 3
adb shell am start -n $GAME/$APP.fake.FakeGameActivity
wait_front "GuardActivity" 30 new-app
adb shell "run-as $APP cat files/datastore/assas_state.json" | grep -q "\"newPackages\":\[\"$GAME\"\]"
echo "OK: an app installed later meets the guard and waits for a parent."
