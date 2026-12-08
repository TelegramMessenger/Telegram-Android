#!/usr/bin/env bash
# Runs inside the Android emulator: install the APK, launch it, collect logcat + screenshot.
APK=$(ls out/*.apk | head -1)
AAPT2=$(ls -d "$ANDROID_HOME"/build-tools/*/aapt2 | sort -V | tail -1)
PKG=$("$AAPT2" dump packagename "$APK")
{
  echo "apk=$APK"
  echo "package=$PKG"
  echo "android=$(adb shell getprop ro.build.version.release)"
} > status.txt

adb install -r -g "$APK" > install.txt 2>&1 || true
cat install.txt >> status.txt

adb logcat -c
adb shell monkey -p "$PKG" -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1 || true
sleep 30

if adb shell pidof "$PKG" > /dev/null; then
  echo "process: RUNNING after 30s" >> status.txt
else
  echo "process: NOT RUNNING after 30s" >> status.txt
fi

adb logcat -d > full.txt
adb exec-out screencap -p > screen.png || true
