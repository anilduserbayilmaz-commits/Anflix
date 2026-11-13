#!/usr/bin/env bash
set -euo pipefail
mkdir -p dizilla-evidence
fail() {
  echo "FAIL: $*" | tee dizilla-evidence/RESULT.txt
  adb logcat -d -v time > dizilla-evidence/logcat.txt || true
  exit 1
}
capture() {
  local name="$1"
  adb exec-out screencap -p > "dizilla-evidence/$name.png"
  adb shell uiautomator dump "/sdcard/$name.xml" >/dev/null || true
  adb pull "/sdcard/$name.xml" "dizilla-evidence/$name.xml" >/dev/null || true
}
tap_label() {
  adb shell uiautomator dump /sdcard/dizilla-current.xml >/dev/null || true
  adb pull /sdcard/dizilla-current.xml dizilla-evidence/current.xml >/dev/null
  python3 - "$1" <<'PY'
import re,sys,xml.etree.ElementTree as E
needle=sys.argv[1].lower()
hits=[]
for node in E.parse('dizilla-evidence/current.xml').iter('node'):
  label=(node.get('text','')+' '+node.get('content-desc','')).lower()
  if needle not in label:continue
  bounds=re.fullmatch(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]',node.get('bounds',''))
  if not bounds:continue
  x1,y1,x2,y2=map(int,bounds.groups())
  if x2 <= x1 or y2 <= y1:continue
  hits.append((node.get('clickable')=='true',(x2-x1)*(y2-y1),(x1+x2)//2,(y1+y2)//2))
if not hits:sys.exit(4)
hits.sort(key=lambda v:(not v[0],v[1]))
print(hits[0][2],hits[0][3])
PY
}
test -s preview/ANFLIX_v1.3.1_RC10_debug.apk || fail "RC10 APK missing"
adb shell wm size 432x960
adb shell wm density 160
adb install -r preview/ANFLIX_v1.3.1_RC10_debug.apk || fail "APK could not install"
adb logcat -c
adb shell am start -W -n app.anflix.mobile/.MainActivity | tee dizilla-evidence/launch.txt
sleep 35
capture home
point=$(tap_label "Dizilla") || fail "Dizilla not found on home"
adb shell input tap $point
sleep 16
capture site
adb shell dumpsys activity activities > dizilla-evidence/activity.txt
adb logcat -d -v time > dizilla-evidence/logcat.txt
grep -q 'FilmMakinesiActivity' dizilla-evidence/activity.txt || fail "ANFLIX did not launch embedded site activity"
grep -q 'Dizilla' dizilla-evidence/site.xml || fail "Site view did not identify Dizilla"
grep -q 'ANFLIXDizillaWeb.*NAVIGATE dizilla.la' dizilla-evidence/logcat.txt || fail "Dizilla HTTPS URL not sent to embedded WebView"
grep -q 'ANFLIXDizillaWeb.*PAGE_START' dizilla-evidence/logcat.txt || fail "Dizilla web page did not begin loading"
if grep -Eq 'HTTP_ERROR (403|451|500|502)|net::ERR_' dizilla-evidence/logcat.txt; then
 echo "PASS: Dizilla launched inside ANFLIX and navigation began; remote site returned an access/network error. Video playback is unverified." | tee dizilla-evidence/RESULT.txt
else
 echo "PASS: Dizilla opened inside ANFLIX WebView; web navigation confirmed, video playback still unverified." | tee dizilla-evidence/RESULT.txt
fi
adb shell input keyevent 4
sleep 2
capture returned
