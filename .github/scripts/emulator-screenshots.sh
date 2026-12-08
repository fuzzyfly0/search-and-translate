#!/usr/bin/env bash
# Screenshots of the preview build on an emulator: settings (light/dark), the overlay's
# bottom pill, selected text with its bar and ⋮ list, a circle with its bar, translate.
set -u
PKG=com.fuzzyfly0.searchandtranslate.preview
APP=com.fuzzyfly0.searchandtranslate
OUT=shots
mkdir -p "$OUT"
shot() { sleep "${2:-2}"; adb exec-out screencap -p > "$OUT/$1.png"; echo "shot $1"; }
dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb shell cat /sdcard/ui.xml; }
# Centre of the first node whose text (or content-desc) is exactly $1.
center() {
  dump | python3 -c '
import re,sys
x=sys.stdin.read(); t=sys.argv[1]
for m in re.finditer(r"<node [^>]*>", x):
    n=m.group(0)
    if f"text=\"{t}\"" in n or f"content-desc=\"{t}\"" in n:
        a=list(map(int,re.search(r"bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"",n).groups()))
        print((a[0]+a[2])//2,(a[1]+a[3])//2, a[0],a[1],a[2],a[3]); break
' "$1"
}
tap_text() { local c; c=$(center "$1"); [ -n "$c" ] && adb shell input tap $(echo $c | cut -d' ' -f1-2) && echo "tap $1 at $c" || echo "not found: $1"; }

adb install -r -g app.apk || exit 1
adb shell settings put global window_animation_scale 1
adb shell cmd uimode night no

# Settings, light and dark
adb shell am start -n $PKG/$APP.MainActivity
shot 01-settings-light 5
adb shell input swipe 540 1800 540 700 300
shot 02-settings-light-scrolled 2
adb shell cmd uimode night yes
sleep 2
adb shell am force-stop $PKG
adb shell am start -n $PKG/$APP.MainActivity
shot 03-settings-dark 5
adb shell input swipe 540 1800 540 700 300
shot 04-settings-dark-scrolled 2
adb shell cmd uimode night no
adb shell am force-stop $PKG

# Assistant + accessibility, so the overlay gets a screenshot.
adb shell cmd role add-role-holder android.app.role.ASSISTANT $PKG 0 || true
adb shell settings put secure voice_interaction_service $PKG/$APP.SearchAndTranslateVoiceService
adb shell settings put secure assistant $PKG/$APP.SearchAndTranslateVoiceService
adb shell settings put secure voice_recognition_service $PKG/$APP.SearchAndTranslateRecognitionService
adb shell settings put secure enabled_accessibility_services $PKG/$APP.SearchAndTranslateAccessibilityService
adb shell settings put secure accessibility_enabled 1
sleep 3

open_overlay() {
  # Something with text behind the overlay: the system Settings app.
  adb shell am start -a android.settings.SETTINGS
  sleep 3
  adb shell am start -n $PKG/$APP.AssistEntryActivity -a android.intent.action.ASSIST
  sleep 8
}

for mode in light dark; do
  if [ $mode = dark ]; then adb shell cmd uimode night yes; sleep 2; fi
  adb shell am start -a android.settings.SETTINGS; sleep 3
  # Video of the whole run in this mode (screenrecord stops by itself after 170 s).
  adb shell screenrecord --bit-rate 8000000 --time-limit 170 /sdcard/rec-$mode.mp4 &
  REC=$!
  sleep 1
  # Where a word sits in Settings (before the overlay covers it).
  WORD=$(center "Network & internet"); [ -z "$WORD" ] && WORD=$(center "Battery")
  echo "word: $WORD"
  open_overlay
  shot 10-$mode-overlay 1
  # Long press a word: text selection with its bar.
  if [ -n "$WORD" ]; then
    set -- $WORD
    adb shell input swipe $1 $2 $1 $2 900
    shot 11-$mode-text-selected 2
    SA=$(center "Select all")
    if [ -n "$SA" ]; then
      set -- $SA
      # ⋮ sits right of "Select all": 22dp ≈ 60px past its right edge.
      adb shell input tap $(( $5 + 60 )) $2
      shot 12-$mode-text-overflow 2
    fi
    adb shell input keyevent KEYCODE_BACK; sleep 1
    adb shell input keyevent KEYCODE_BACK; sleep 1
  fi
  # Draw a circle in the upper half: the bar must sit below it.
  W=$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1); SW=${W%x*}; SH=${W#*x}
  cx=$(( SW / 2 )); cy=$(( SH / 4 )); r=$(( SW / 4 ))
  adb shell input motionevent DOWN $(( cx + r )) $cy
  for a in $(seq 10 10 370); do
    x=$(python3 -c "import math;print(int($cx+$r*math.cos(math.radians($a))))")
    y=$(python3 -c "import math;print(int($cy+$r*0.6*math.sin(math.radians($a))))")
    adb shell input motionevent MOVE $x $y
  done
  adb shell input motionevent UP $(( cx + r )) $cy
  shot 13-$mode-circle-upper 3
  adb shell input keyevent KEYCODE_BACK; sleep 1
  # Circle in the lower half: the bar above it.
  cy=$(( SH * 3 / 5 ))
  adb shell input motionevent DOWN $(( cx + r )) $cy
  for a in $(seq 10 10 370); do
    x=$(python3 -c "import math;print(int($cx+$r*math.cos(math.radians($a))))")
    y=$(python3 -c "import math;print(int($cy+$r*0.6*math.sin(math.radians($a))))")
    adb shell input motionevent MOVE $x $y
  done
  adb shell input motionevent UP $(( cx + r )) $cy
  shot 14-$mode-circle-lower 3
  adb shell input keyevent KEYCODE_BACK; sleep 1
  # Translate the whole screen: language pill above the bottom pill.
  tap_text "Translate"
  shot 15-$mode-translate 8
  dump > "$OUT/15-$mode-translate.xml"
  adb shell input keyevent KEYCODE_BACK; sleep 2
  adb shell input keyevent KEYCODE_BACK; sleep 2
  tap_text "Close"; sleep 2
  adb shell pkill -INT screenrecord || true
  sleep 3
  wait $REC 2>/dev/null || true
  adb pull /sdcard/rec-$mode.mp4 "$OUT/video-$mode.mp4" || echo "no video for $mode"
  adb shell am force-stop $PKG
  adb shell input keyevent KEYCODE_HOME; sleep 1
done
adb logcat -d | grep -iE "searchandtranslate|AndroidRuntime" | tail -300 > "$OUT/logcat.txt"
ls -l "$OUT"
