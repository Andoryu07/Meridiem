#!/usr/bin/env bash
# Runs on the emulator: device tests on the debug build, then a smoke test of the release build.
set -uo pipefail
APP=io.github.andoryu07.meridiem
OUT=report
mkdir -p $OUT/shots
fail=0

adb root; sleep 3; adb wait-for-device
adb shell settings put global auto_time 0
adb shell settings put system time_12_24 24
adb shell "date $(date +%m%d)1510$(date +%Y).00"
adb shell svc power stayon true
adb shell mkdir -p /data/local/tmp/shots
adb shell chmod 777 /data/local/tmp/shots
adb shell input keyevent 82
adb logcat -c

adb install -r -g app/build/outputs/apk/debug/app-debug.apk
adb install -r -g app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w $APP.test/androidx.test.runner.AndroidJUnitRunner | tee $OUT/tests.txt
grep -q '^OK (' $OUT/tests.txt || fail=1
adb pull /data/local/tmp/shots/. $OUT/shots
adb shell "run-as $APP tar c -C files frames" | tar x -C $OUT || echo "no frames"
adb uninstall $APP.test; adb uninstall $APP

adb install -g app/build/outputs/apk/release/app-release.apk
adb shell am start -W -n $APP/.MainActivity
sleep 6
adb shell pidof $APP || { echo "Release build is not running"; fail=1; }
adb exec-out screencap -p > $OUT/shots/20-release.png
adb logcat -d > $OUT/logcat.txt
if grep -q "FATAL EXCEPTION" $OUT/logcat.txt; then echo "Crash in log"; fail=1; fi
exit $fail
