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
apk=${1:?Pass the path to the x86_64 ANFLIX APK}
test -s "$apk" || fail "Gecko APK missing"
adb shell wm size 432x960
adb shell wm density 160
adb install -r "$apk" || fail "Gecko APK install"
adb shell monkey -p app.anflix.mobile -c android.intent.category.LAUNCHER 1 >/dev/null || fail "ANFLIX launcher"
sleep 12
snap home

for site in sportplus liveball; do
  case "$site" in
    sportplus) label='SportPlus TR'; domain='tur.sportplus.tv' ;;
    liveball) label='LiveBall SL'; domain='liveball.sx' ;;
  esac
  adb logcat -c
  coord=$(tap_label "$label") || fail "$label missing"
  read -r x y <<< "$coord"
  adb shell input tap "$x" "$y"
  for attempt in {1..20}; do
    adb logcat -d -v time > "gecko-evidence/$site.log"
    if grep -q 'ANFLIXAdAudit.*ads=' "gecko-evidence/$site.log"; then break; fi
    sleep 2
  done
  snap "$site"
  adb shell dumpsys activity activities > "gecko-evidence/$site-activity.txt"
  grep 'ResumedActivity' "gecko-evidence/$site-activity.txt" | grep -q 'app.anflix.mobile/.SportsGeckoActivity' || fail "$label is not the active ANFLIX activity"
  grep -Fq "PAGE_START $domain" "gecko-evidence/$site.log" || fail "$label did not start its pinned page"
  grep -q 'ANFLIXGecko.*ADFILTER_READY' "gecko-evidence/$site.log" || fail "$label ad extension did not load"
  grep -q 'ANFLIXAdAudit.*ads=' "gecko-evidence/$site.log" || fail "$label ad script did not run"
  coord=$(tap_label '✕') || fail "$label close button missing"
  read -r x y <<< "$coord"
  adb shell input tap "$x" "$y"
  sleep 2
done

echo 'PASS: both sports tabs opened in ANFLIX and ran the ad filter.' | tee gecko-evidence/RESULT.txt
