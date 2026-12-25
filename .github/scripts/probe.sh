#!/usr/bin/env bash
# Finds out what makes the emulator itself go away.
APP=io.github.andoryu07.meridiem
adb() { timeout 40 adb "$@"; }
say() { echo "::notice::$1"; }
version=$("$ANDROID_HOME"/emulator/emulator -version 2>/dev/null | head -1)
adb shell wm dismiss-keyguard
if [ "$1" = contacts ]; then
  adb shell am start -W -a android.intent.action.INSERT -t vnd.android.cursor.dir/contact
  sleep 4
  adb shell input tap 540 900; sleep 2; adb shell input tap 540 1100
else
  [ "$1" = editor-nokeyboard ] && adb shell settings put secure show_ime_with_hard_keyboard 0
  adb install -g release/app-release.apk
  adb shell am start -W -n $APP/.MainActivity; sleep 4
  adb shell am start -W -a $APP.NEW_TASK -n $APP/.MainActivity
fi
sleep 6
alive=no; pgrep -f qemu-system >/dev/null && alive=yes
ime=$(adb shell dumpsys input_method 2>/dev/null | grep -oE 'mInputShown=(true|false)' | head -1)
front=$(adb shell dumpsys window 2>/dev/null | grep mCurrentFocus | head -1 | xargs)
kernel=$(sudo dmesg 2>/dev/null | grep -iE 'segfault|trap|oom|killed' | tail -2 | tr '\n' ' ')
say "$1: emulator alive=$alive; $ime; $front; $kernel; $version"
exit 0
