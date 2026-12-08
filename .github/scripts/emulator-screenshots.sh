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

# Let the freshly booted emulator settle, and close "… isn't responding" dialogs.
sleep 45
dismiss_anr() { for t in Wait "Close app"; do c=$(center "$t"); [ -n "$c" ] && adb shell input tap $(echo $c | cut -d' ' -f1-2); done; true; }
dismiss_anr
adb install -r -g app.apk || exit 1
adb shell settings put global window_animation_scale 1
adb shell cmd uimode night no

# Settings, light and dark
adb shell am start -n $PKG/$APP.MainActivity
sleep 4; dismiss_anr
shot 01-settings-light 2
tap_text "Search"; sleep 1
adb shell input swipe 540 1800 540 700 300
shot 02-settings-light-scrolled 2
adb shell cmd uimode night yes
sleep 2
adb shell am force-stop $PKG
adb shell am start -n $PKG/$APP.MainActivity
shot 03-settings-dark 5
tap_text "Search"; sleep 1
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
sleep 20
echo "--- role";  adb shell cmd role get-role-holders android.app.role.ASSISTANT
echo "--- a11y";  adb shell dumpsys accessibility | grep -i -A2 "searchandtranslate" | head -8
echo "--- voice"; adb shell dumpsys voiceinteraction | grep -iE "ServiceComponent|mBound|mService=" | head -8

open_overlay() {
  # Something with text behind the overlay: the system Settings app.
  adb shell am start -a android.settings.SETTINGS
  sleep 3
  adb shell am start -n $PKG/$APP.AssistEntryActivity -a android.intent.action.ASSIST
  sleep 10
  dismiss_anr
}

# A closed path in one shell call (one gesture), centred at $1,$2, radii $3 x $4.
circle() {
  local cmd="input motionevent DOWN $(( $1 + $3 )) $2"
  for a in $(seq 15 15 375); do
    x=$(python3 -c "import math;print(int($1+$3*math.cos(math.radians($a))))")
    y=$(python3 -c "import math;print(int($2+$4*math.sin(math.radians($a))))")
    cmd="$cmd; input motionevent MOVE $x $y"
  done
  adb shell "$cmd; input motionevent UP $(( $1 + $3 )) $2"
}
close_overlay() { tap_text "Close"; sleep 3; }

# The Pixel Launcher stalls ("isn't responding") under the load and pushes the overlay
# away: off while the overlay is shown (Settings stays in front instead).
adb shell pm disable-user --user 0 com.google.android.apps.nexuslauncher || true
dismiss_anr
W=$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1); SW=${W%x*}; SH=${W#*x}
for mode in light dark; do
  if [ $mode = dark ]; then adb shell cmd uimode night yes; else adb shell cmd uimode night no; fi
  sleep 2
  adb shell am start -a android.settings.SETTINGS; sleep 3
  # Where a word sits in Settings (before the overlay covers it).
  WORD=$(center "Battery")
  echo "word: $WORD"

  # 1. Bottom pill; then selected text with its bar and the ⋮ list.
  open_overlay; sleep 40
  shot 10-$mode-overlay 1
  if [ -n "$WORD" ]; then
    set -- $WORD
    adb shell input swipe $1 $2 $1 $2 900
    sleep 2
    SA=$(center "Select all")
    if [ -z "$SA" ]; then adb shell input tap $1 $2; sleep 2; SA=$(center "Select all"); fi
    shot 11-$mode-text-selected 1
    if [ -n "$SA" ]; then
      # The system toolbar's ⋮ button.
      tap_text "More options"
      shot 12-$mode-text-overflow 2
    else
      echo "no text bar"
    fi
  fi
  close_overlay

  # 2. Circle in the upper half: the bar below it.
  adb shell am start -a android.settings.SETTINGS; sleep 3
  open_overlay; sleep 40
  circle $(( SW / 2 )) $(( SH / 4 )) $(( SW / 4 )) $(( SH / 12 ))
  shot 13-$mode-circle-upper 4
  tap_text "More options"
  shot 13b-$mode-circle-overflow 2
  close_overlay

  # 3. Circle in the lower half: the bar above it.
  adb shell am start -a android.settings.SETTINGS; sleep 3
  open_overlay; sleep 40
  circle $(( SW / 2 )) $(( SH * 3 / 5 )) $(( SW / 4 )) $(( SH / 12 ))
  shot 14-$mode-circle-lower 4
  close_overlay

  # 4. Translate the whole screen: language pill above the bottom pill.
  adb shell am start -a android.settings.SETTINGS; sleep 3
  open_overlay; sleep 12
  tap_text "Translate"
  shot 15-$mode-translate 15
  dump > "$OUT/15-$mode-translate.xml"
  close_overlay
done
adb logcat -d | grep -v VoiceInputHelper | tail -4000 > "$OUT/logcat.txt"
ls -l "$OUT"
