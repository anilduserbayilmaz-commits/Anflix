#!/usr/bin/env bash
set -euo pipefail
mkdir -p emulator-evidence

adb shell wm size 432x960
adb install -r preview/ANFLIX_NativePreview_v0.1_debug.apk

# Android 13+ notification prompt is not the catalog.
# Grant optional permission for the automated run to prevent a modal takeover.
adb shell pm grant app.anflix.nativepreview.debug android.permission.POST_NOTIFICATIONS || true

adb logcat -c
adb shell am start -W -n app.anflix.nativepreview.debug/com.ivor.openstream.MainActivity | tee emulator-evidence/launch.txt
sleep 8
# The upstream app shows a once-per-install welcome bottom sheet; dismiss it.
adb shell input keyevent 4
sleep 25

adb exec-out screencap -p > emulator-evidence/home.png
adb shell uiautomator dump /sdcard/anflix-home.xml || true
adb pull /sdcard/anflix-home.xml emulator-evidence/home.xml || true

# Bottom navigation is placed near y=915 on a 432x960 test viewport.
adb shell input tap 105 915
sleep 18
adb exec-out screencap -p > emulator-evidence/search.png
adb shell uiautomator dump /sdcard/anflix-search.xml || true
adb pull /sdcard/anflix-search.xml emulator-evidence/search.xml || true

adb logcat -d -v time > emulator-evidence/logcat.txt
adb shell dumpsys activity activities > emulator-evidence/activities.txt
if grep -qiE "Couldn't reach the catalog|Search didn't go through" emulator-evidence/*.xml; then
    echo "FAIL: catalog/search unavailable on emulator" | tee emulator-evidence/RESULT.txt
    exit 1
fi
if grep -qiE 'Welcome to OpenStream|Start watching' emulator-evidence/home.xml; then
    echo "FAIL: still on welcome sheet; catalog not tested" | tee emulator-evidence/RESULT.txt
    exit 1
fi
if grep -qiE 'Allow ANFLIX|notification' emulator-evidence/home.xml; then
    echo "FAIL: permission prompt is blocking emulator UX" | tee emulator-evidence/RESULT.txt
    exit 1
fi
echo "PASS: app launched and basic catalog/search error strings not found (not a playback test)" | tee emulator-evidence/RESULT.txt
