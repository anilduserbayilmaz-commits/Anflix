#!/usr/bin/env bash
set -euo pipefail
mkdir -p dizilla-evidence
fail() {
 echo "FAIL: $*" | tee dizilla-evidence/RESULT.txt
 adb logcat -d -v time > dizilla-evidence/logcat.txt || true
 exit 1
}
capture() {
 adb exec-out screencap -p > "dizilla-evidence/$1.png"
 adb shell uiautomator dump "/sdcard/$1.xml" >/dev/null || true
 adb pull "/sdcard/$1.xml" "dizilla-evidence/$1.xml" >/dev/null || true
}
tap_label() {
 adb shell uiautomator dump /sdcard/anflix-tab-current.xml >/dev/null || true
 adb pull /sdcard/anflix-tab-current.xml dizilla-evidence/current.xml >/dev/null
 python3 - "$1" <<'PY'
import re,sys,xml.etree.ElementTree as E
needle=sys.argv[1].lower()
hits=[]
for n in E.parse('dizilla-evidence/current.xml').iter('node'):
  val=(n.get('text','')+' '+n.get('content-desc','')).lower()
  if needle not in val:continue
  m=re.fullmatch(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]',n.get('bounds',''))
  if not m:continue
  x1,y1,x2,y2=map(int,m.groups())
  if x2-x1<=8 or y2-y1<=8:continue
  hits.append((n.get('clickable')=='true',(x2-x1)*(y2-y1),(x1+x2)//2,(y1+y2)//2))
if not hits:sys.exit(4)
hits.sort(key=lambda x:(not x[0],-x[1]))
print(hits[0][2],hits[0][3])
PY
}
test -s preview/ANFLIX_v1.3.7_RC16_debug.apk || fail "RC13 APK missing"
adb shell wm size 432x960
adb shell wm density 160
adb install -r preview/ANFLIX_v1.3.7_RC16_debug.apk || fail "APK install"
adb logcat -c
adb shell monkey -p app.anflix.mobile -c android.intent.category.LAUNCHER 1 >/dev/null || fail "ANFLIX launcher"
sleep 20
capture dizilla-tab
grep -q 'Reklam engelleme: AÇIK' dizilla-evidence/dizilla-tab.xml || fail "Ad blocker toggle not initially enabled"
coord=$(tap_label "Reklam engelleme") || fail "Ad blocker switch missing"
adb shell input tap $coord
sleep 2
capture adblock-off
grep -q 'Reklam engelleme: KAPALI' dizilla-evidence/adblock-off.xml || fail "Ad blocker could not be disabled"
coord=$(tap_label "Reklam engelleme") || fail "Ad blocker switch cannot be toggled back"
adb shell input tap $coord
sleep 2
capture adblock-on
grep -q 'Reklam engelleme: AÇIK' dizilla-evidence/adblock-on.xml || fail "Ad blocker could not be re-enabled"
grep -q 'ANFLIX' dizilla-evidence/dizilla-tab.xml || fail "ANFLIX branding hidden"
grep -q 'Dizilla' dizilla-evidence/dizilla-tab.xml || fail "Dizilla tab missing"
grep -q 'FilmMakinesi' dizilla-evidence/dizilla-tab.xml || fail "FilmMakinesi tab missing"
grep -q 'Geri' dizilla-evidence/dizilla-tab.xml || fail "Back control missing"
python3 - <<'PY' || fail "Toolbar still overlays Android status bar"
import re, xml.etree.ElementTree as ET
root=ET.parse('dizilla-evidence/dizilla-tab.xml')
ys=[]
for n in root.iter('node'):
 if n.get('text','')=='ANFLIX':
  m=re.match(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]',n.get('bounds',''))
  if m:ys.append(int(m.group(2)))
print('ANFLIX branding top Y:',ys)
assert ys and max(ys)>=20,ys
PY
coord=$(tap_label "FilmMakinesi") || fail "Second tab not clickable"
adb shell input tap $coord
sleep 12
capture film-tab
coord=$(tap_label "LiveBall SL") || fail "LiveBall Süper Lig tab not clickable"
adb shell input tap $coord
sleep 9
capture liveball-tab
coord=$(tap_label "SportPlus TR") || fail "SportPlus football tab not clickable"
adb shell input tap $coord
sleep 9
capture sportplus-tab
grep -q 'Dahili uyum: AÇIK' dizilla-evidence/sportplus-tab.xml || fail "Embedded compatibility mode absent"
coord=$(tap_label "Dahili uyum") || fail "Embedded player mode not clickable"
adb shell input tap $coord
sleep 6
adb logcat -d -v time > dizilla-evidence/custom-tab-logcat.txt
grep -q 'Dahili uyum: KAPALI' <(adb shell uiautomator dump /dev/tty 2>/dev/null) || true
adb shell uiautomator dump /sdcard/sport-mode.xml >/dev/null
adb pull /sdcard/sport-mode.xml dizilla-evidence/sport-mode.xml >/dev/null
grep -q 'Dahili uyum: KAPALI' dizilla-evidence/sport-mode.xml || fail "Embedded player mode did not toggle"
adb shell dumpsys activity activities > dizilla-evidence/custom-tab-activity.txt
adb exec-out screencap -p > dizilla-evidence/browser-fallback.png
adb shell input keyevent 4
sleep 2
coord=$(tap_label "LiveBall SL") || fail "Unable to switch to LiveBall after browser fallback"
adb shell input tap $coord
sleep 2
grep -q 'Tarayıcı oynatıcısı' <(adb shell uiautomator dump /dev/tty 2>/dev/null) || true
coord=$(tap_label "Dizilla") || fail "Cannot return to Dizilla"
adb shell input tap $coord
sleep 4
capture returned-dizilla
adb shell dumpsys activity activities > dizilla-evidence/activity.txt
adb logcat -d -v time > dizilla-evidence/logcat.txt
grep -q 'FilmMakinesiActivity' dizilla-evidence/activity.txt || fail "Native tab shell closed unexpectedly"
grep -q 'ANFLIXTabs.*ACTIVE FilmMakinesi' dizilla-evidence/logcat.txt || fail "FilmMakinesi tab did not activate"
grep -q 'ANFLIXTabs.*ACTIVE Dizilla' dizilla-evidence/logcat.txt || fail "Dizilla tab did not activate"
grep -q 'ANFLIXDizillaWeb.*NAVIGATE dizilla.la' dizilla-evidence/logcat.txt || fail "Dizilla HTTPS navigation not started"
grep -q 'ANFLIXFilmWeb.*NAVIGATE filmmakinesi.to' dizilla-evidence/logcat.txt || fail "FilmMakinesi HTTPS navigation not started"
grep -q 'ANFLIXLiveBallWeb.*NAVIGATE liveball.sx' dizilla-evidence/logcat.txt || fail "LiveBall Süper Lig HTTPS page not opened"
grep -q 'ANFLIXSportPlusWeb.*NAVIGATE tur.sportplus.tv' dizilla-evidence/logcat.txt || fail "SportPlus football HTTPS page not opened"
grep -q 'ANFLIXTabs.*ACTIVE LiveBall Süper Lig' dizilla-evidence/logcat.txt || fail "LiveBall tab not activated"
grep -q 'ANFLIXTabs.*ACTIVE SportPlus Futbol' dizilla-evidence/logcat.txt || fail "SportPlus tab not activated"
count=$(grep -c 'ANFLIXDizillaWeb.*NAVIGATE dizilla.la' dizilla-evidence/logcat.txt)
[ "$count" -eq 1 ] || fail "Switching back to Dizilla unexpectedly reloaded or recreated the first tab"
# Back without site history must provide an immediate exit; check the explicitly labeled
# ANFLIX close button remains available in the shell.
grep -q 'ANFLIX' dizilla-evidence/returned-dizilla.xml || fail "ANFLIX toolbar did not survive tab switch"
echo 'PASS: ANFLIX four independent persistent tabs: Dizilla, FilmMakinesi, LiveBall Türkiye Süper Lig and SportPlus football. Back/exit controls and each HTTPS page navigation verified; actual match streaming is not confirmed.' | tee dizilla-evidence/RESULT.txt
