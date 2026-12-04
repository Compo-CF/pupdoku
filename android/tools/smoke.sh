#!/usr/bin/env bash
# Emulator smoke test: install, open each screen via the debug demo extra, screenshot, fail on a crash.
#   bash android/tools/smoke.sh app-debug.apk outdir
set -u
APK=$1; OUT=$2; PKG=com.compofelice.pupdoku
mkdir -p "$OUT"
adb wait-for-device
adb install -r "$APK" || exit 1
adb logcat -c
fail=0
for screen in home game picker shop themes challenge win; do
  adb shell am force-stop $PKG
  adb shell am start -W -n $PKG/.MainActivity --es demo $screen > /dev/null
  sleep 6
  if ! adb shell pidof $PKG > /dev/null; then echo "::error::app not running after opening $screen"; fail=1; fi
  adb exec-out screencap -p > "$OUT/$screen.png"
  echo "shot $screen"
done
# Tap through a few cells of the demo board to exercise the game loop.
adb shell am force-stop $PKG
adb shell am start -W -n $PKG/.MainActivity --es demo game > /dev/null
sleep 5
for xy in "300 900" "300 900" "500 1000" "700 1100" "700 1100"; do adb shell input tap $xy; sleep 0.5; done
sleep 2
adb exec-out screencap -p > "$OUT/game_taps.png"
adb shell input keyevent KEYCODE_BACK; sleep 2
adb exec-out screencap -p > "$OUT/after_back.png"
adb logcat -d > "$OUT/logcat.txt"
if grep -E "FATAL EXCEPTION|AndroidRuntime: Process: $PKG" "$OUT/logcat.txt"; then
  grep -A 30 "FATAL EXCEPTION" "$OUT/logcat.txt" | head -60
  fail=1
fi
[ $fail -eq 0 ] && echo "Smoke OK - no crashes"
exit $fail
