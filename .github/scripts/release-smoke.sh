#!/usr/bin/env bash
# Installs the minified release build on the emulator and checks that it starts and stays up.
set -uo pipefail
APP=io.github.andoryu07.meridiem
mkdir -p report/shots
fail=0
adb logcat -c
adb install -g release/app-release.apk || exit 1
adb shell am start -W -n $APP/.MainActivity
sleep 5
adb shell am start -W -a $APP.NEW_TASK -n $APP/.MainActivity
sleep 4
adb exec-out screencap -p > report/shots/20-release.png
adb shell pidof $APP || { echo "::error::The release build is not running"; fail=1; }
adb logcat -d > report/logcat.txt
if grep -A25 "FATAL EXCEPTION" report/logcat.txt > report/crash.txt; then
  echo "::error::$(head -n 25 report/crash.txt | sed 's/%/%25/g' | awk '{printf "%s%%0A", $0}')"
  fail=1
fi
exit $fail
