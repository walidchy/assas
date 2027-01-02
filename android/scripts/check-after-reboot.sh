#!/usr/bin/env bash
# What only happens around the app: a restart of the phone, the end of the guard's process, an app that
# arrives later. Plays them on the connected device and checks that the guard still does his work.
# Used by CI on an emulator. On a phone it replaces the Assas data and turns the guard on.
set -euo pipefail
cd "$(dirname "$0")/.."

APP=ma.assas.app
GAME=ma.assas.app.test
SERVICE=$APP/$APP.guard.GuardAccessibilityService
STATE=files/datastore/assas_state.json
OUT=${1:-app/build/outputs/device-shots}
mkdir -p "$OUT"

front() { adb shell dumpsys activity activities | grep -oE 'ResumedActivity[=:] *ActivityRecord\{[^}]*' | head -1 | awk '{print $(NF-1), $NF}'; }
open_game() { adb shell am start -n $GAME/$APP.fake.FakeGameActivity > /dev/null; }

service_runs() { [ "$(adb shell dumpsys accessibility | grep -i 'bound services' | grep -c 'Assas\|العساس')" != 0 ]; }

give_up() { # give_up <check> <what was expected>
  adb exec-out screencap -p > "$OUT/FAILED-$1.png" || true
  {
    echo "FAILED ($1): expected $2, saw: $(front)"
    echo "service: $(adb shell settings get secure enabled_accessibility_services)"
    echo "process: $(adb shell pidof $APP)"
    echo "state:   $(adb shell "run-as $APP cat $STATE")"
  } >&2
  exit 1
}

# The guard has to stand before the game. If he was still waking up when it opened, he sends the child back to
# the home screen instead, and the child, who does not give up, opens it again.
meets_guard() { # meets_guard <check> <seconds>
  open_game
  for _ in $(seq "$2"); do
    case "$(front)" in
      *GuardActivity*) return 0 ;;
      *FakeGameActivity*) ;;
      *) open_game ;;
    esac
    sleep 1
  done
  give_up "$1" "the guard in front of the game within $2 s"
}

write_state() { echo "$1" | adb shell "run-as $APP sh -c 'cat > $STATE'"; }

# The system ends processes to save memory. Android 10 does not let run-as send the hard signal, the soft one
# ends the process as well.
end_process() {
  local before
  before=$(adb shell pidof $APP | tr -d '\r')
  adb shell "run-as $APP sh -c 'kill -9 $before 2>/dev/null || kill -TERM $before'"
  sleep 8
  if [ "$(adb shell pidof $APP | tr -d '\r')" = "$before" ]; then echo "FAILED: the process $before did not end" >&2; exit 1; fi
}

adb install -r -t app/build/outputs/apk/debug/app-debug.apk
adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk

# A finished setup with one locked app, written where the app keeps its state.
adb shell am force-stop $APP
adb shell "run-as $APP mkdir -p files/datastore"
write_state "{\"onboarded\":true,\"lockedPackages\":[\"$GAME\"]}"
# The stop above takes the service off the system's list, but some moments later: switching it on has to wait.
sleep 6
adb shell settings put secure enabled_accessibility_services $SERVICE
adb shell settings put secure accessibility_enabled 1
for _ in $(seq 30); do
  if service_runs; then break; fi
  sleep 1
done
service_runs || give_up service-on "the guard's service to run"
# A restart does not wait for what is still on its way to the disk.
sleep 3
adb shell sync

echo "Restarting the device…"
adb reboot
adb wait-for-device
until [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; do sleep 2; done
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard

# At once, before the system started the service: that is what a child would try.
meets_guard after-reboot 90
adb exec-out screencap -p > "$OUT/after-reboot.png"
echo "OK: after a restart the guard still stops the locked app."

adb shell input keyevent KEYCODE_HOME
end_process
meets_guard after-process-death 30
echo "OK: after his process was ended the guard came back."

# A heavy game can push the guard out of memory while the child may play. The end of the minutes still has to come.
adb shell input keyevent KEYCODE_HOME
write_state "{\"onboarded\":true,\"lockedPackages\":[\"$GAME\"],\"unlockedUntilMs\":$(( ($(adb shell date +%s | tr -d '\r') + 50) * 1000 ))}"
end_process
for _ in 1 2 3 4; do # the guard may still be on his way, and start from the home screen
  open_game
  sleep 4
  case "$(front)" in *FakeGameActivity*) break ;; esac
done
case "$(front)" in *FakeGameActivity*) ;; *) give_up while-playing "the game, its minutes are not over" ;; esac
end_process
for _ in $(seq 60); do
  case "$(front)" in *FakeGameActivity*) sleep 1 ;; *) break ;; esac
done
case "$(front)" in *FakeGameActivity*) give_up while-playing "the game to close when the minutes are over" ;; esac
echo "OK: the minutes end even when the guard's process ended while the child was playing."

# An app that arrives later is locked too, until a parent has looked at it.
adb uninstall $GAME
sleep 2
adb install -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
sleep 3
meets_guard new-app 30
adb shell "run-as $APP cat $STATE" | grep -q "\"newPackages\":\[\"$GAME\"\]" || give_up new-app "the new app to wait for a parent"
echo "OK: an app installed later meets the guard and waits for a parent."
