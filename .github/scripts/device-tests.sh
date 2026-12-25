#!/usr/bin/env bash
# Runs test classes on the emulator and collects their pictures. The clock is set to 15:10 first.
set -uo pipefail
APP=io.github.andoryu07.meridiem
CLASS=$*
CLASSES=$(printf "$APP.%s," "$@")
OUT=report
mkdir -p $OUT/shots
fail=0
# A dead emulator must not hang the job.
adb() { timeout 60 adb "$@"; }

adb root; adb wait-for-device; sleep 2
adb shell settings put global auto_time 0
adb shell settings put system time_12_24 24
adb shell "date $(date +%m%d)1510$(date +%Y).00"
adb shell svc power stayon true
# The launcher sometimes stalls while the emulator boots, and its dialog would cover the app.
adb shell settings put global hide_error_dialogs 1
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null
adb shell input keyevent KEYCODE_HOME; sleep 3
adb shell mkdir -p /data/local/tmp/shots
adb shell chmod 777 /data/local/tmp/shots
adb shell input keyevent 82
adb exec-out screencap -p > $OUT/shots/00-before.png
adb logcat -c

adb install -r -g debug/debug/app-debug.apk || exit 1
adb install -r -g debug/androidTest/debug/app-debug-androidTest.apk || exit 1
timeout 420 adb shell am instrument -w -e class "${CLASSES%,}" $APP.test/androidx.test.runner.AndroidJUnitRunner | tee $OUT/tests.txt
grep -q '^OK (' $OUT/tests.txt || fail=1
adb pull /data/local/tmp/shots/. $OUT/shots
adb shell "run-as $APP tar c -C files frames 2>/dev/null" | tar x -C $OUT 2>/dev/null || echo "No animation frames"
adb shell "run-as $APP tar c -C files shots 2>/dev/null" | tar x -C $OUT 2>/dev/null || true
adb logcat -d > $OUT/logcat.txt
if grep -E "ANR in $APP|Process: $APP," $OUT/logcat.txt; then echo "::error::Meridiem crashed or froze during $CLASS"; fail=1; fi
if [ $fail -ne 0 ]; then
  echo "::error::$(grep -E '^[0-9]+\) |Error|Exception|timed out|not on screen|at io.github|FAILURES|Tests run' $OUT/tests.txt | awk '!s[$0]++' | head -n 40 | sed 's/%/%25/g' | awk '{printf "%s%%0A", $0}')"
fi
exit $fail
