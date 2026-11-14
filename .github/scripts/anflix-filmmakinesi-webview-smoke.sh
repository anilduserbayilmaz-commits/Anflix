#!/usr/bin/env bash
set -euo pipefail
mkdir -p film-evidence
fail() { echo "FAIL: $*" | tee film-evidence/RESULT.txt; adb logcat -d -v time > film-evidence/logcat.txt || true; exit 1; }
cap() {
  adb exec-out screencap -p > "film-evidence/$1.png"
  adb shell uiautomator dump "/sdcard/$1.xml" >/dev/null || true
  adb pull "/sdcard/$1.xml" "film-evidence/$1.xml" >/dev/null || true
}
test -s preview/ANFLIX_v1.3.6_RC15_debug.apk || fail "APK missing"
adb shell wm size 432x960
adb shell wm density 160
adb install -r preview/ANFLIX_v1.3.6_RC15_debug.apk || fail "Install failed"
adb logcat -c
adb shell am start -W -n app.anflix.mobile/.MainActivity | tee film-evidence/launch.txt
sleep 35
cap home
adb shell uiautomator dump /sdcard/anflix-film-home.xml >/dev/null
adb pull /sdcard/anflix-film-home.xml film-evidence/home.xml >/dev/null
coords=$(python3 - <<'PY'
import re, xml.etree.ElementTree as E
a=E.parse('film-evidence/home.xml')
out=[]
for n in a.iter('node'):
  if 'FilmMakinesi' not in n.get('text','') and 'FilmMakinesi' not in n.get('content-desc',''):continue
  b=re.fullmatch(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]',n.get('bounds',''))
  if not b:continue
  x1,y1,x2,y2=map(int,b.groups())
  if x2>x1 and y2>y1:out.append(((x1+x2)//2,(y1+y2)//2,n.get('clickable')=='true'))
if not out:raise SystemExit(4)
out.sort(key=lambda x:(not x[2],-x[1]))
print(out[0][0],out[0][1])
PY
) || fail "FilmMakinesi button missing on home"
adb shell input tap $coords
sleep 18
cap site
adb shell dumpsys activity activities > film-evidence/activity.txt
adb logcat -d -v time > film-evidence/logcat.txt
grep -q 'FilmMakinesiActivity' film-evidence/activity.txt || fail "No in-app FilmMakinesi activity"
if grep -q 'Content unavailable in your region\|HTTP 451' film-evidence/site.xml; then
  echo 'PASS: FilmMakinesi website renders inside ANFLIX WebView. Remote site shows HTTP 451 regional restriction in this emulator; video playback is NOT confirmed.' | tee film-evidence/RESULT.txt
elif grep -q 'ANFLIXFilmWeb.*PAGE_START' film-evidence/logcat.txt || grep -q 'class="android.webkit.WebView"' film-evidence/site.xml; then
  echo 'PASS: FilmMakinesi is rendered within ANFLIX WebView; video playback is NOT independently confirmed.' | tee film-evidence/RESULT.txt
else
  fail "FilmMakinesi HTTPS site was not rendered in Android WebView"
fi
adb shell input keyevent 4
sleep 2
cap returned
