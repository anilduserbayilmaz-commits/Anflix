#!/usr/bin/env bash
# The build is NOT proven until real, populated UI reaches the emulator.
set -euo pipefail
mkdir -p emulator-evidence
fail() {
    echo "FAIL: $*" | tee emulator-evidence/RESULT.txt
    exit 1
}
capture() {
    local name="$1"
    adb exec-out screencap -p > "emulator-evidence/$name.png"
    adb shell uiautomator dump "/sdcard/anflix-$name.xml" > /dev/null
    adb pull "/sdcard/anflix-$name.xml" "emulator-evidence/$name.xml" > /dev/null
}
tap_desc() {
    python3 - "$1" "$2" <<'PY'
import re,sys,xml.etree.ElementTree as ET
desc,path=sys.argv[1:]
for node in ET.parse(path).iter("node"):
    if node.get("content-desc")==desc:
        b=re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]",node.get("bounds",""))
        if b:
            x1,y1,x2,y2=map(int,b.groups())
            print((x1+x2)//2,(y1+y2)//2)
            sys.exit(0)
sys.exit("Missing navigation: "+desc)
PY
}
tap_edit_text() {
    python3 - "$1" <<'PY'
import re,sys,xml.etree.ElementTree as ET
for node in ET.parse(sys.argv[1]).iter("node"):
    if node.get("class")=="android.widget.EditText":
        b=re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]",node.get("bounds",""))
        if b:
            x1,y1,x2,y2=map(int,b.groups())
            print((x1+x2)//2,(y1+y2)//2)
            sys.exit(0)
sys.exit("No search edit box")
PY
}
test -s preview/ANFLIX_NativePreview_v0.2_debug.apk || fail "No preview APK"
adb shell wm size 432x960
adb install -r preview/ANFLIX_NativePreview_v0.2_debug.apk
adb shell pm grant app.anflix.nativepreview.debug android.permission.POST_NOTIFICATIONS || true
adb logcat -c
adb shell am start -W -n app.anflix.nativepreview.debug/com.ivor.openstream.MainActivity | tee emulator-evidence/launch.txt
sleep 8
adb shell input keyevent KEYCODE_BACK
sleep 28
capture home
adb logcat -d -v time > emulator-evidence/logcat.txt
if grep -qiE "Couldn't reach the catalog|Check your connection and try again" emulator-evidence/home.xml; then
    fail "Home catalog failed (HTTP evidence captured)"
fi
if grep -qiE "Welcome to OpenStream|Start watching|Allow notifications" emulator-evidence/home.xml; then
    fail "Welcome/permission dialog still blocking catalog"
fi
if ! grep -qiE 'Top 10 this week|Popular movies|Trending now|Trending anime|Top charts' emulator-evidence/home.xml; then
    fail "No populated film/TV shelf on Home"
fi
nav_xy=$(tap_desc "Search" emulator-evidence/home.xml) || fail "Search navigation missing"
adb shell input tap $nav_xy
sleep 4
capture search-before
edit_xy=$(tap_edit_text emulator-evidence/search-before.xml) || fail "Search input missing"
adb shell input tap $edit_xy
adb shell input text "Batman"
adb shell input keyevent KEYCODE_ENTER
sleep 22
capture search
adb logcat -d -v time > emulator-evidence/logcat.txt
adb shell dumpsys activity activities > emulator-evidence/activities.txt
if grep -qiE "Search didn't go through|Couldn't reach the catalog" emulator-evidence/search.xml; then
    fail "Search returned error"
fi
if ! grep -qiE "Batman" emulator-evidence/search.xml; then
    fail "Batman query and search results not visible"
fi
if grep -qiE "api_key=DEMO_KEY|api.themoviedb.org.*(HTTP|returned).*401" emulator-evidence/logcat.txt; then
    fail "TMDB 401 Unauthorized in emulator"
fi
echo "PASS: film home and typed search load in emulator. Actual streaming playback NOT yet tested." | tee emulator-evidence/RESULT.txt
