#!/usr/bin/env bash
set -euo pipefail
mkdir -p gecko-evidence
fail() {
  echo "FAIL: $*" | tee gecko-evidence/RESULT.txt
  adb logcat -d -v time > gecko-evidence/logcat.txt || true
  exit 1
}
snap() {
  adb exec-out screencap -p > "gecko-evidence/$1.png" || true
  adb shell uiautomator dump "/sdcard/$1.xml" >/dev/null || true
  adb pull "/sdcard/$1.xml" "gecko-evidence/$1.xml" >/dev/null || true
}
tap_label() {
  adb shell uiautomator dump /sdcard/gecko-current.xml >/dev/null || true
  adb pull /sdcard/gecko-current.xml gecko-evidence/current.xml >/dev/null
  python3 - "$1" <<'PY'
import re,xml.etree.ElementTree as ET,sys
needle=sys.argv[1].lower()
hits=[]
for n in ET.parse('gecko-evidence/current.xml').iter('node'):
    text=(n.get('text','')+' '+n.get('content-desc','')).lower()
    if needle not in text: continue
    m=re.fullmatch(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]',n.get('bounds',''))
    if not m:continue
    x1,y1,x2,y2=map(int,m.groups())
    hits.append((n.get('clickable')=='true',(x2-x1)*(y2-y1),(x1+x2)//2,(y1+y2)//2))
if not hits:sys.exit(4)
hits.sort(key=lambda p:(not p[0],-p[1]))
print(hits[0][2],hits[0][3])
PY
}
test -s preview/ANFLIX_v1.4.0_RC17_debug.apk || fail "Gecko RC17 APK missing"
adb shell wm size 432x960
adb shell wm density 160
adb install -r preview/ANFLIX_v1.4.0_RC17_debug.apk || fail "Gecko APK install"
adb logcat -c
adb shell monkey -p app.anflix.mobile -c android.intent.category.LAUNCHER 1 >/dev/null || fail "ANFLIX launcher"
sleep 17
snap home
coord=$(tap_label 'SportPlus TR') || fail "SportPlus tab missing"
adb shell input tap $coord
sleep 12
snap sportplus-webview
coord=$(tap_label 'Dahili futbol') || fail "Embedded Gecko motor entry not clickable"
adb shell input tap $coord
sleep 32
snap sportplus-gecko
adb shell dumpsys activity activities > gecko-evidence/activity.txt
adb logcat -d -v time > gecko-evidence/logcat.txt
grep -q 'SportsGeckoActivity' gecko-evidence/activity.txt || fail "Gecko engine activity not launched"
grep -q 'ANFLIXGecko.*PAGE_START' gecko-evidence/logcat.txt || fail "Gecko native engine did not navigate to HTTPS SportPlus"
grep -q 'ANFLIXGecko.*ADFILTER_READY' gecko-evidence/logcat.txt || fail "Firefox built-in gambling-ad filter extension did not load"
grep -q 'ANFLIXAdAudit.*ads=' gecko-evidence/logcat.txt || fail "Built-in cosmetic content script did not run and report ad counts"
grep -q 'ANFLIX' gecko-evidence/sportplus-gecko.xml || fail "ANFLIX toolbar absent in native Gecko view"
# Exploratory fixture test: discover whether a live sports player raises a real
# Gecko media session. A fixture can be unavailable or geoblocked on the CI IP,
# so don't incorrectly pass/fail the core engine test based on video rights.
adb shell input tap 170 382 || true
sleep 18
snap fixture
adb logcat -d -v time > gecko-evidence/fixture-logcat.txt
if grep -q 'ANFLIXMedia.*PLAYING' gecko-evidence/fixture-logcat.txt; then
  echo 'MediaSession PLAYING was observed (cannot independently verify which match/content)' > gecko-evidence/MEDIA_STATUS.txt
else
  echo 'No MediaSession PLAYING event observed for the sampled fixture; actual football streaming is NOT confirmed.' > gecko-evidence/MEDIA_STATUS.txt
fi
adb shell input keyevent 4
sleep 3
snap returned
echo 'PASS: ANFLIX embedded Gecko engine, in-app SportPlus navigation, built-in ad extension installed AND its page content script executed. Actual live match playback still needs real-device test.' | tee gecko-evidence/RESULT.txt
