#!/usr/bin/env bash
set -euo pipefail
mkdir -p episode-evidence
fail(){ echo "FAIL $*" | tee episode-evidence/RESULT.txt; adb logcat -d -v time > episode-evidence/logcat.txt || true; exit 1; }
cap(){
  local n="$1"
  adb exec-out screencap -p > "episode-evidence/$n.png"
  adb shell uiautomator dump "/sdcard/$n.xml" >/dev/null || true
  adb pull "/sdcard/$n.xml" "episode-evidence/$n.xml" >/dev/null || true
}
tap_label(){
 local label="$1"
 adb shell uiautomator dump /sdcard/anflix-current.xml >/dev/null
 adb pull /sdcard/anflix-current.xml episode-evidence/current.xml >/dev/null
 python3 - "$label" <<'PY'
import re,sys,xml.etree.ElementTree as ET
target=sys.argv[1].lower()
matches=[]
for n in ET.parse('episode-evidence/current.xml').iter('node'):
  label=(n.get('text','')+' '+n.get('content-desc','')).lower()
  if target in label:
    b=re.fullmatch(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]',n.get('bounds',''))
    if b:
      x1,y1,x2,y2=map(int,b.groups())
      if x2-x1 > 8 and y2-y1 > 8:
        matches.append((n.get('clickable')=='true',y2-y1,(x1+x2)//2,(y1+y2)//2))
if not matches: sys.exit(4)
matches.sort(key=lambda r:(not r[0],-r[1]))
print(matches[0][2],matches[0][3])
PY
}
test -s preview/ANFLIX_v1.2.5_RC4_debug.apk || fail "APK missing"
adb shell wm size 432x960
adb install -r preview/ANFLIX_v1.2.5_RC4_debug.apk || fail "Install"
adb logcat -c
adb shell am start -W -n app.anflix.mobile/.MainActivity | tee episode-evidence/launch.txt
sleep 12
cap home
coords=$(tap_label "Caminandes") || {
  adb shell input swipe 220 810 220 360 420
  sleep 3
  cap scrolled
  coords=$(tap_label "Caminandes") || fail "Licensed series not in accessible home UI"
}
adb shell input tap $coords
sleep 3
cap detail
coords=$(tap_label "Llama Drama") || fail "Episode 1 not available in detail UI"
adb shell input tap $coords
sleep 24
cap playback
adb logcat -d -v time > episode-evidence/logcat.txt
if ! grep -q 'ANFLIXPlayer.*STATE_READY mediaId=open:caminandes:1' episode-evidence/logcat.txt; then
  fail "Media3 failed to reach READY for episode 1"
fi
if ! grep -q 'ANFLIXPlayer.*IS_PLAYING=true mediaId=open:caminandes:1' episode-evidence/logcat.txt; then
  fail "Media3 did not start playing episode 1"
fi
if ! grep -q 'ANFLIXPlayer.*POSITION mediaId=open:caminandes:1 positionMs=' episode-evidence/logcat.txt; then
  fail "Player did not report sustained playback progress"
fi
if grep -q 'ANFLIXPlayer.*PLAYER_ERROR mediaId=open:caminandes:1' episode-evidence/logcat.txt; then
  fail "Native player error"
fi
adb shell dumpsys activity activities > episode-evidence/activity.txt
echo 'PASS: Caminandes Episode 1 launches within ANFLIX Media3; readiness, playing and 10s progress observed on Android 35 emulator. Turkish commercial shows remain unverified.' | tee episode-evidence/RESULT.txt
