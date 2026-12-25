#!/usr/bin/env bash
# Installs the minified release build on the emulator and checks that it starts, opens the editor and stays up.
set -uo pipefail
APP=io.github.andoryu07.meridiem
mkdir -p report/shots
# A dead emulator must not hang the job.
adb() { timeout 60 adb "$@"; }
note() { echo "::error::$(sed 's/%/%25/g' | awk '{printf "%s%%0A", $0}')"; }

check() {
  sleep "$2"
  adb logcat -d > report/logcat.txt
  if grep -A25 "FATAL EXCEPTION" report/logcat.txt > report/crash.txt; then
    head -n 25 report/crash.txt | note
    exit 1
  fi
  if ! adb shell pidof $APP; then
    { echo "Release build is not running after: $1"; adb devices; tail -n 25 report/logcat.txt; free -m; } | note
    exit 1
  fi
  adb exec-out screencap -p > "report/shots/$1.png"
}

adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb logcat -c
adb install -g release/app-release.apk || exit 1
adb shell am start -W -n $APP/.MainActivity
check 20-release-start 4
adb shell am start -W -a $APP.NEW_TASK -n $APP/.MainActivity
check 21-release-editor 4
