#!/usr/bin/env bash
# Everything that is tried on a running Android: the tests of the lock, then a restart.
# A fresh emulator says it has booted before it can install an app, so this waits for that first.
set -euo pipefail
cd "$(dirname "$0")/.."

for _ in $(seq 60); do
  if adb shell pm path android 2>/dev/null | grep -q package: && adb shell service check settings | grep -q found; then break; fi
  sleep 2
done

./gradlew :app:connectedDebugAndroidTest
./scripts/check-after-reboot.sh
