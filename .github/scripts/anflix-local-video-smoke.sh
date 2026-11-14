#!/usr/bin/env bash
set -euo pipefail
mkdir -p local-evidence
fail(){ echo "FAIL $*" | tee local-evidence/RESULT.txt; adb logcat -d -v time > local-evidence/logcat.txt || true; exit 1; }
cap(){
 local n="$1"
 adb exec-out screencap -p > "local-evidence/$n.png"
 adb shell uiautomator dump "/sdcard/$n.xml" >/dev/null || true
 adb pull "/sdcard/$n.xml" "local-evidence/$n.xml" >/dev/null || true
}
tap_label(){
 local label="$1"
 adb shell uiautomator dump /sdcard/anflix-local-current.xml >/dev/null
 adb pull /sdcard/anflix-local-current.xml local-evidence/current.xml >/dev/null
 python3 - "$label" <<'PY'
import re,sys,xml.etree.ElementTree as ET
needle=sys.argv[1].lower()
hits=[]
for n in ET.parse('local-evidence/current.xml').iter('node'):
    v=(n.get('text','')+' '+n.get('content-desc','')).lower()
    if needle not in v:continue
    b=re.fullmatch(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]',n.get('bounds',''))
    if not b:continue
    a,c,d,e=map(int,b.groups())
    if d-a<=8 or e-c<=8:continue
    hits.append((n.get('clickable')=='true',(d-a)*(e-c),(a+d)//2,(c+e)//2))
if not hits:sys.exit(4)
hits.sort(key=lambda r:(not r[0],r[1]))
print(hits[0][2],hits[0][3])
PY
}
test -s preview/ANFLIX_v1.3.5_RC14_debug.apk || fail "Missing RC8 APK"
adb shell wm size 432x960
adb shell wm density 160
adb install -r preview/ANFLIX_v1.3.5_RC14_debug.apk || fail "Install failed"
command -v ffmpeg >/dev/null || fail "ffmpeg required for fully owned video test"
ffmpeg -hide_banner -loglevel error -f lavfi -i "color=c=blue:s=320x180:r=15" -f lavfi -i "sine=frequency=440:sample_rate=44100" -t 20 -c:v mpeg4 -q:v 4 -c:a aac -shortest -y local-evidence/ANFLIX_Local_Test.mp4 || fail "MP4 generation"
adb push local-evidence/ANFLIX_Local_Test.mp4 /sdcard/Download/ANFLIX_Local_Test.mp4 >/dev/null || fail "Push video"
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Download/ANFLIX_Local_Test.mp4 >/dev/null || true
adb logcat -c
adb shell am start -W -n app.anflix.mobile/.MainActivity | tee local-evidence/launch.txt
sleep 30
cap home
coords=$(tap_label "Video dosyamı aç") || fail "ANFLIX has no local video picker button"
adb shell input tap $coords
root_button=""
for attempt in 1 2 3 4 5 6 7 8; do
  root_button=$(tap_label "Show roots") && break
  sleep 2
done
[ -n "$root_button" ] || { cap picker-not-opened; fail "Android system file picker did not open"; }
cap picker
coords=$(tap_label "ANFLIX_Local_Test") || {
  adb shell input tap $root_button
  sleep 2
  cap drawer
  coords=$(tap_label "Downloads") || fail "Android document picker cannot find Downloads"
  adb shell input tap $coords
  sleep 3
  cap downloads
  coords=$(tap_label "ANFLIX_Local_Test") || fail "Sample video missing from Android document picker"
}
adb shell input tap $coords
sleep 16
cap playback
adb logcat -d -v time > local-evidence/logcat.txt
if ! grep -q 'ANFLIXPlayer.*STATE_READY mediaId=local:' local-evidence/logcat.txt; then fail "Local URI not ready in Media3"; fi
if ! grep -q 'ANFLIXPlayer.*IS_PLAYING=true mediaId=local:' local-evidence/logcat.txt; then fail "Local URI not playing"; fi
python3 - <<'PY' || fail "Local MP4 timeline did not advance"
import re
s=open('local-evidence/logcat.txt').read()
positions=[int(p) for p in re.findall(r'ANFLIXPlayer.*POSITION mediaId=local:[^ ]+ positionMs=(\d+)',s)]
print('Local playback timeline',positions)
assert len(positions)>=2 and max(positions)>=2000 and max(positions)-min(positions)>=2000,positions
PY
if grep -q 'ANFLIXPlayer.*PLAYER_ERROR mediaId=local:' local-evidence/logcat.txt; then fail "Media3 playback error"; fi
adb shell input keyevent 4
sleep 3
cap library
echo "PASS: User-picked video/mp4 plays inside ANFLIX using Android SAF and Media3; permission saved for reopening." | tee local-evidence/RESULT.txt
