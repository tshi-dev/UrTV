#!/usr/bin/env bash
# The layout pass (docs/design/LAYOUT.md, LAYOUT-QA.md): the home in its three layouts and the settings in each of their styles, in both modes,
# on the CI emulator (1920x1080), each shot with the screen's view tree (uiautomator) and the layout lines the debug apps log (tag UrTVLayout).
#   shoot.sh SAVER_APK HOME_APK OUT_DIR        (.github/workflows/layout-shots.yml; .github/layout/measure.py reads OUT_DIR afterwards)
# Best effort: a shot that cannot be taken is skipped, never fails the run (measure.py says what is missing).
set +e
SAVER_APK=$1; HOME_APK=$2; OUT=$3
mkdir -p "$OUT"
exec > >(tee -a "$OUT/log.txt") 2>&1

adb wait-for-device
adb shell settings put global device_provisioned 1
adb shell settings put secure user_setup_complete 1
adb shell wm size 1920x1080
adb shell wm density 320
adb install -r -g "$SAVER_APK" || adb install -r "$SAVER_APK"
adb install -r -g "$HOME_APK" || adb install -r "$HOME_APK"
for s in stubs/*.apk; do adb install -r "$s" > /dev/null; done   # the apps of the owner's dock, by their real names (their couch faces)

key() { for k in "$@"; do adb shell input keyevent "$k"; sleep 0.6; done; }
dump() { adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1; adb exec-out cat /sdcard/ui.xml > "$OUT/$1.xml"; }
shot() {   # name, seconds to wait: the picture, the view tree, and the layout lines logged since the last shot
  sleep "${2:-1.5}"
  adb exec-out screencap -p > "$OUT/$1.png"
  dump "$1"
  adb logcat -d -s UrTVLayout:I chromium:I | grep -E "UrTVLayout|UrTVRects" > "$OUT/$1.layout.txt"   # since the screen was opened (home, settings): the last line of each block is now
  echo "shot $1 $(stat -c %s "$OUT/$1.png" 2>/dev/null)"
}
start() { adb shell am start -W --activity-clear-task -n "$1" > /dev/null; }
saver() { adb shell "am broadcast -n sa.urtv.screensaver/.SaverReceiver -a sa.urtv.screensaver.SET $*" > /dev/null; }
home() { start sa.urtv.home/.MainActivity; sleep 8; adb logcat -c; start sa.urtv.home/.MainActivity; sleep 6; }   # twice: the big clock is up from the first start

saver --es start same
saver --es teams 136013:Al-Hilal --es stocks 2222 --es cardstyle glass1
sleep 2

for mode in light dark; do
  saver --es appearance $mode
  # «كنبة», the owner's screen: the big clock over the skyline, the three side cards (B), a strip of one card (the stocks, one ticker), the dock
  saver --es homelayout couch --es couch on --es clock glass --es home_panel stocks --es sidecards b
  saver --es appearance $mode   # after «كنبة»: the preset is dark by design, and the owner then switched it to light
  home
  shot home-couch-$mode 2
  key DPAD_RIGHT DPAD_RIGHT
  shot home-couch-$mode-dock3 1.5
  key DPAD_UP
  shot home-couch-$mode-strip 1.5
  # the same with a strip of two cards and the column's two (A)
  saver --es home_panel stocks,verse --es sidecards a
  home
  shot home-couch2-$mode 2
  # «كلاسيكي»: the cards beside the clock
  saver --es homelayout classic --es couch off --es clock plain --es sidecards off
  saver --es home_panel matches,prayerrow,hourly --es appearance $mode
  home
  shot home-classic-$mode 2
  key DPAD_UP
  shot home-classic-$mode-card 1.5
  # «مباريات»
  saver --es homelayout football
  home
  shot home-football-$mode 2
  saver --es homelayout classic
  # the settings, every style: the first screen, a row focused (the third), and the list at its end
  for st in buttons couch tvos; do
    saver --es settingsstyle $st
    adb logcat -c
    start sa.urtv.screensaver/.SettingsActivity
    shot settings-$st-$mode 3
    key DPAD_DOWN DPAD_DOWN
    shot settings-$st-$mode-row3 1.5
    for i in 1 2 3 4 5 6 7 8 9 10 11 12; do key DPAD_DOWN; done
    shot settings-$st-$mode-end 1.5
    key BACK BACK BACK
  done
  saver --es settingsstyle buttons
  # the owner's TV: an accent of his own and the framed focus, in tvOS (its focused row turned square and brown there)
  saver --es settingsstyle tvos --es accent amber --es focusstyle frame
  adb logcat -c
  start sa.urtv.screensaver/.SettingsActivity
  key DPAD_DOWN DPAD_DOWN
  shot settings-tvos-$mode-accent 3
  key BACK BACK
  saver --es settingsstyle buttons --es accent default --es focusstyle solid
done
# the owner's TV exactly (the tester's saver.sh show, the supervisor's message): graphite, light, tvOS settings, solid focus, the cards glass, zoom apps;
# his focused row was «صوري والخلفيات» (the third), brown and square-cornered on build 3.725
saver --es look graphite --es accent default --es focusstyle solid --es baropacity 100 --es looksync on --es appsstyle zoom --es favbar 5 --es cardstyle glass1
saver --es homelayout couch --es couch on --es clock glass --es home_panel stocks --es sidecards b
saver --es look graphite --es appearance light
home
shot home-owner-graphite-light 2
saver --es settingsstyle tvos
adb logcat -c
start sa.urtv.screensaver/.SettingsActivity
key DPAD_DOWN DPAD_DOWN
shot settings-owner-graphite-light-tvos 3
key BACK BACK
saver --es look glass --es settingsstyle buttons
# the TV's large font (a user on 4.4 beta: «الخط كبير يضيع جزء من النص في المستطيل»): 1.3, both modes, the home and every settings style; no word cut
adb shell settings put system font_scale 1.3
for mode in light dark; do
  saver --es appearance dark --es homelayout couch --es couch on --es clock glass --es home_panel stocks --es sidecards b
  saver --es appearance $mode
  home
  shot font13-home-couch-$mode 2
  saver --es homelayout classic --es couch off --es clock plain --es sidecards off
  saver --es home_panel matches,prayerrow,hourly --es appearance $mode
  home
  shot font13-home-classic-$mode 2
  for st in buttons couch tvos; do
    saver --es settingsstyle $st
    adb logcat -c
    start sa.urtv.screensaver/.SettingsActivity
    shot font13-settings-$st-$mode 3
    key DPAD_DOWN DPAD_DOWN
    shot font13-settings-$st-$mode-row3 1.5
    key BACK BACK BACK
  done
done
adb shell settings put system font_scale 1.0
saver --es settingsstyle buttons
saver --es appearance dark --es homelayout classic --es home_panel matches,prayerrow,hourly --es sidecards off
adb logcat -d -s AndroidRuntime:E > "$OUT/crashes.txt"
ls "$OUT"
exit 0
