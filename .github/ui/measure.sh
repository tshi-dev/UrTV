#!/usr/bin/env bash
# Runs on the CI emulator (.github/workflows/ui-measure.yml): records the screen while the home changes look, for docs/ui/STUDY.md's audit.
#   measure.sh SAVER_APK HOME_APK OUT_DIR
# For each case: a screenrecord, the device time of the change, the activity events (a relaunch or a recreate shows there), the WebView's
# loads, and the focused view before and after (uiautomator). .github/ui/frames.py reads the videos afterwards. Best effort: nothing fails the run.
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
for s in stubs/*.apk; do adb install -r "$s" > /dev/null; done

saver() { adb shell "date +%s.%N > /sdcard/t_change; am broadcast -n sa.urtv.screensaver/.SaverReceiver -a sa.urtv.screensaver.SET $*" > /dev/null; adb shell cat /sdcard/t_change; }
start() { adb shell am start -W --activity-clear-task -n "$1" > /dev/null; }
focus() { adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1; adb shell cat /sdcard/ui.xml | grep -o '<node[^>]*focused="true"[^>]*>' | sed -E 's/.*resource-id="([^"]*)".*class="([^"]*)".*bounds="([^"]*)".*/\1 \2 \3/' | head -1; }

# one case: NAME SECONDS SETTING...   (the home is in front; the change comes from ADB like the phone or dock.sh, so the home is not paused)
case_front() {
  name=$1; secs=$2; shift 2
  echo "== $name"
  echo "focus-before: $(focus)" > "$OUT/$name.txt"
  adb logcat -c; adb logcat -b events -c
  adb shell "date +%s.%N > /sdcard/t_rec; screenrecord --bit-rate 6000000 --time-limit $secs /sdcard/$name.mp4" &
  rec=$!
  sleep 2
  echo "t_change: $(saver "$@")" >> "$OUT/$name.txt"
  wait $rec
  echo "t_rec: $(adb shell cat /sdcard/t_rec)" >> "$OUT/$name.txt"
  echo "focus-after: $(focus)" >> "$OUT/$name.txt"
  adb pull "/sdcard/$name.mp4" "$OUT/$name.mp4" > /dev/null
  adb shell rm "/sdcard/$name.mp4"
  adb logcat -b events -d -v epoch | grep -E "wm_(on_create|on_resume|on_pause|relaunch|on_restart|on_destroy)|am_relaunch|am_create_activity|am_restart" > "$OUT/$name.events.txt"
  adb logcat -d -v epoch | grep -iE "chromium|cr_|WebView|loadUrl|Choreographer.*Skipped|recreate|sa\.urtv" | head -400 > "$OUT/$name.logcat.txt"
  adb exec-out screencap -p > "$OUT/$name-end.png"
}

# the person's own path: the settings in front, the change made there, then Back to the home
case_back() {
  name=$1; secs=$2; shift 2
  echo "== $name"
  start sa.urtv.screensaver/.SettingsActivity
  sleep 6
  saver "$@" > /dev/null
  sleep 1
  adb logcat -c; adb logcat -b events -c
  adb shell "date +%s.%N > /sdcard/t_rec; screenrecord --bit-rate 6000000 --time-limit $secs /sdcard/$name.mp4" &
  rec=$!
  sleep 2
  adb shell dumpsys gfxinfo sa.urtv.home reset > /dev/null
  echo "t_change: $(adb shell 'date +%s.%N; input keyevent BACK' | head -1)" > "$OUT/$name.txt"
  for n in 1 2 3; do sleep 1.2; adb shell dumpsys activity activities | grep -q "mResumedActivity.*sa.urtv.home/" && break; echo "back: still in $(adb shell dumpsys activity activities | grep -m1 mResumedActivity | sed 's/.* //')" >> "$OUT/$name.txt"; adb shell input keyevent BACK; done
  wait $rec
  adb shell dumpsys gfxinfo sa.urtv.home | grep -E "Total frames|Janky frames|percentile|Number (Missed|Slow|Frozen)" >> "$OUT/$name.txt"
  echo "t_rec: $(adb shell cat /sdcard/t_rec)" >> "$OUT/$name.txt"
  echo "focus-after: $(focus)" >> "$OUT/$name.txt"
  adb pull "/sdcard/$name.mp4" "$OUT/$name.mp4" > /dev/null
  adb shell rm "/sdcard/$name.mp4"
  adb logcat -b events -d -v epoch | grep -E "wm_(on_create|on_resume|on_pause|relaunch|on_restart|on_destroy)|am_relaunch|am_create_activity|am_restart" > "$OUT/$name.events.txt"
  adb logcat -d -v epoch | grep -iE "chromium|cr_|WebView|loadUrl|Choreographer.*Skipped|recreate|sa\.urtv" | head -400 > "$OUT/$name.logcat.txt"
  adb exec-out screencap -p > "$OUT/$name-end.png"
}

# inside the settings: the change made while they are in front (what the person sees there: the row, any preview)
case_settings() {
  name=$1; secs=$2; shift 2
  echo "== $name"
  start sa.urtv.screensaver/.SettingsActivity
  sleep 6
  echo "focus-before: $(focus)" > "$OUT/$name.txt"
  adb logcat -c; adb logcat -b events -c
  adb shell "date +%s.%N > /sdcard/t_rec; screenrecord --bit-rate 6000000 --time-limit $secs /sdcard/$name.mp4" &
  rec=$!
  sleep 2
  echo "t_change: $(saver "$@")" >> "$OUT/$name.txt"
  wait $rec
  echo "t_rec: $(adb shell cat /sdcard/t_rec)" >> "$OUT/$name.txt"
  echo "focus-after: $(focus)" >> "$OUT/$name.txt"
  adb pull "/sdcard/$name.mp4" "$OUT/$name.mp4" > /dev/null
  adb shell rm "/sdcard/$name.mp4"
  adb logcat -b events -d -v epoch | grep -E "wm_(on_create|on_resume|on_pause|relaunch|on_restart|on_destroy)|am_relaunch|am_create_activity|am_restart" > "$OUT/$name.events.txt"
  adb logcat -d -v epoch | grep -iE "chromium|cr_|WebView|loadUrl|Choreographer.*Skipped|recreate|sa\.urtv" | head -400 > "$OUT/$name.logcat.txt"
  adb exec-out screencap -p > "$OUT/$name-end.png"
}

# a known start: «تلفزيونك», photos, the plain clock, the coloured tiles; a card so the home is not empty
# 4.4 beta 2: the new look items are switches, off by default; this run measures them on (MEASURE_OFF=1: as a TV that only updated)
if [ -z "${MEASURE_OFF:-}" ]; then
  adb shell "am broadcast -n sa.urtv.screensaver/.SaverReceiver -a sa.urtv.screensaver.SET --es settingsstyle couch --es lookpanelrow on --es lookundo on --es smoothlook on" > /dev/null
fi
adb shell "am broadcast -n sa.urtv.screensaver/.SaverReceiver -a sa.urtv.screensaver.SET --es preset tv --es home_panel prayerrow,hourly" > /dev/null
start sa.urtv.home/.MainActivity
sleep 15
adb exec-out screencap -p > "$OUT/start.png"
key() { for k in "$@"; do adb shell input keyevent "$k"; sleep 0.6; done; }
pk=$(adb shell pm list packages urtv.stub | sed "s/package://" | tr -d "\r" | head -7 | paste -sd,)
adb shell "am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.SET_DOCK --es apps $pk" > /dev/null
sleep 3
key DPAD_DOWN   # the focus on the apps row, so a lost focus shows

# the home in front, the change from outside (70 s: the home may only read it at its next minute)
case_front 01-preset-tv-to-couch 100 --es preset couch
case_front 02-preset-couch-to-tv 70 --es preset tv
case_front 03-bg-photos-to-scenes 70 --es background scenes
case_front 04-bg-scenes-to-photos 70 --es background photos
case_front 05-apps-tiles-to-banners 70 --es appsstyle banners
case_front 06-apps-banners-to-icons 70 --es appsstyle icons
case_front 07-apps-icons-to-tiles 70 --es appsstyle tiles
case_front 08-clock-plain-to-glass 70 --es clock glass
case_front 09-clock-glass-to-plain 70 --es clock plain
case_front 10-layout-classic-to-football 70 --es homelayout football
case_front 11-layout-football-to-classic 70 --es homelayout classic
# the person's path: chosen in the settings, then Back
case_back 20-back-after-couch 12 --es preset couch
case_back 21-back-after-tv 12 --es preset tv
case_back 22-back-after-apps-banners 12 --es appsstyle banners
case_back 23-back-after-apps-tiles 12 --es appsstyle tiles
# cold start after a look change: is the first frame (HomeSnapshot's stand-in) the old look?
case_cold() {
  name=$1; secs=$2; shift 2
  echo "== $name"
  saver "$@" > /dev/null
  sleep 4
  adb shell am force-stop sa.urtv.home
  adb shell input keyevent HOME > /dev/null; sleep 2; adb shell am force-stop sa.urtv.home
  adb logcat -c
  adb shell "date +%s.%N > /sdcard/t_rec; screenrecord --bit-rate 6000000 --time-limit $secs /sdcard/$name.mp4" &
  rec=$!
  sleep 2
  echo "t_change: $(adb shell 'date +%s.%N; am start -n sa.urtv.home/.MainActivity > /dev/null' | head -1)" > "$OUT/$name.txt"
  wait $rec
  adb pull "/sdcard/$name.mp4" "$OUT/$name.mp4" > /dev/null
  adb shell rm "/sdcard/$name.mp4"
  adb logcat -d -v epoch | grep -iE "snapshot|first photo|sa\.urtv" | head -200 > "$OUT/$name.logcat.txt"
  adb exec-out screencap -p > "$OUT/$name-end.png"
}
case_cold 40-cold-after-couch 14 --es preset couch
case_cold 41-cold-after-tv 14 --es preset tv

# 4.5 «المظهر على الرئيسية»: the panel over the live home (opened from its row in the settings), a preview under the focus, OK, Back, the undo row
case_keys() {   # NAME SECONDS KEY... : the keys pressed while the screen is recorded; a picture at the end
  name=$1; secs=$2; shift 2
  echo "== $name"
  adb logcat -c; adb logcat -b events -c
  adb shell "date +%s.%N > /sdcard/t_rec; screenrecord --bit-rate 6000000 --time-limit $secs /sdcard/$name.mp4" &
  rec=$!
  sleep 2
  echo "t_change: $(adb shell "date +%s.%N; input keyevent $1" | head -1)" > "$OUT/$name.txt"
  shift
  for k in "$@"; do sleep 0.8; adb shell input keyevent "$k"; done
  wait $rec
  echo "t_rec: $(adb shell cat /sdcard/t_rec)" >> "$OUT/$name.txt"
  echo "focus-after: $(focus)" >> "$OUT/$name.txt"
  adb pull "/sdcard/$name.mp4" "$OUT/$name.mp4" > /dev/null
  adb shell rm "/sdcard/$name.mp4"
  adb logcat -d -v epoch | grep -iE "UrTVHome|look change|sa\.urtv" | head -200 > "$OUT/$name.logcat.txt"
  adb exec-out screencap -p > "$OUT/$name-end.png"
}
saver --es preset tv > /dev/null
start sa.urtv.home/.MainActivity
sleep 6
adb shell "am start -n sa.urtv.screensaver/.SettingsActivity --es screen look --es want 'المظهر على الرئيسية'" > /dev/null
sleep 5
adb exec-out screencap -p > "$OUT/panel-00-settings-row.png"
case_keys 50-panel-open 6 DPAD_CENTER
adb exec-out screencap -p > "$OUT/panel-01-open.png"
case_keys 51-panel-preview-couch 6 DPAD_LEFT
adb exec-out screencap -p > "$OUT/panel-02-preview-couch.png"
case_keys 52-panel-back-saved 6 BACK
sleep 2
adb shell "am start -n sa.urtv.screensaver/.SettingsActivity --es screen look --es want 'المظهر على الرئيسية'" > /dev/null
sleep 5
case_keys 53-panel-ok-couch 8 DPAD_CENTER DPAD_LEFT DPAD_CENTER
adb exec-out screencap -p > "$OUT/panel-03-kept-couch.png"
case_keys 54-panel-close 5 BACK
sleep 2
adb shell "am start -n sa.urtv.screensaver/.SettingsActivity --es screen look --es want 'المظهر على الرئيسية'" > /dev/null
sleep 5
adb shell input keyevent DPAD_CENTER; sleep 3
adb exec-out screencap -p > "$OUT/panel-04-undo-row.png"
case_keys 55-panel-undo 8 DPAD_CENTER
adb exec-out screencap -p > "$OUT/panel-05-undone.png"
adb shell input keyevent BACK; sleep 2
adb shell "am start -n sa.urtv.screensaver/.SettingsActivity --es screen look" > /dev/null
sleep 5
adb exec-out screencap -p > "$OUT/settings-one-form-look.png"

# inside the settings: does the screen itself change at once (its rows, its look, its preview)
case_settings 30-settings-preset-couch 12 --es preset couch
case_settings 31-settings-preset-tv 12 --es preset tv

# 4.4 beta 2 (the owner's test of build 525: a look's picture was cropped, its inset over it): each look and mix on the real home, whole, no inset,
# for the pictures of «أشكال جاهزة» (android/app/src/main/assets/presets/*.jpg are made from whole screens by .github/tools/look_pictures.py)
adb shell input keyevent HOME; sleep 2
start sa.urtv.home/.MainActivity; sleep 4
for look in tv couch clean family sport calm couch-prayers clean-icons sport-night tv-glass; do
  adb shell "am broadcast -n sa.urtv.screensaver/.SaverReceiver -a sa.urtv.screensaver.SET --es preset tv --es home_panel prayerrow,hourly" > /dev/null
  [ "$look" = tv ] || adb shell "am broadcast -n sa.urtv.screensaver/.SaverReceiver -a sa.urtv.screensaver.SET --es preset $look" > /dev/null
  sleep 12
  adb exec-out screencap -p > "$OUT/look-$look.png"
done
adb shell "am broadcast -n sa.urtv.screensaver/.SaverReceiver -a sa.urtv.screensaver.SET --es preset tv" > /dev/null

# 4.4 beta 2 (the owner's test of build 525, «شكل التطبيقات» and «كل التطبيقات»): the tray and the grid as drawn, at 1080 and at 720 with the
# large font (apps-*.png, published): each app with no banner on its neutral tile (TileArt), the focus ring, the grid's whole rows
shots_apps() {   # SUFFIX
  adb shell "am broadcast -n sa.urtv.screensaver/.SaverReceiver -a sa.urtv.screensaver.SET --es appsstyle tiles" > /dev/null
  start sa.urtv.home/.MainActivity; sleep 8
  key DPAD_DOWN; sleep 2
  adb exec-out screencap -p > "$OUT/apps-tray-$1.png"
  key DPAD_DOWN; sleep 2
  adb exec-out screencap -p > "$OUT/apps-grid-a-$1.png"
  key DPAD_DOWN DPAD_DOWN DPAD_DOWN; sleep 2
  adb exec-out screencap -p > "$OUT/apps-grid-b-$1.png"
  key DPAD_LEFT; sleep 2
  adb exec-out screencap -p > "$OUT/apps-grid-c-$1.png"
}

# 4.4 beta 2 (the owner's TV on build 570: «كل التطبيقات» froze, keys still arriving, no ANR): the owner's look (couch, «تكبير وظل») and 30+
# apps, the D-pad walked through the grid, up out of its first row into the tray and the control centre and back, BACK too. Each step: the
# window with the focus, the focused view (dumpsys: a view whose flags read .F) and a hash of the screen. freeze.txt; a screen that stays the
# same while the focus moves is written STUCK with its picture (freeze-NN.png)
freeze_walk() {
  adb shell "am broadcast -n sa.urtv.screensaver/.SaverReceiver -a sa.urtv.screensaver.SET --es preset couch" > /dev/null; sleep 6
  adb shell "am broadcast -n sa.urtv.screensaver/.SaverReceiver -a sa.urtv.screensaver.SET --es appsstyle zoom" > /dev/null
  adb shell am force-stop sa.urtv.home; sleep 1
  start sa.urtv.home/.MainActivity; sleep 8
  local f="$OUT/freeze.txt" last="" same=0 i=0
  : > "$f"
  for k in DPAD_DOWN DPAD_DOWN $(for r in 1 2 3 4 5 6; do echo DPAD_DOWN DPAD_DOWN DPAD_RIGHT DPAD_RIGHT DPAD_DOWN DPAD_UP DPAD_UP DPAD_UP DPAD_UP DPAD_UP DPAD_DOWN DPAD_DOWN DPAD_LEFT; done) BACK DPAD_DOWN DPAD_DOWN DPAD_UP DPAD_UP DPAD_UP DPAD_UP DPAD_DOWN; do
    i=$((i + 1)); adb shell input keyevent "$k"; sleep 1
    win=$(adb shell dumpsys window | grep -m1 mCurrentFocus | tr -d '\r' | sed 's/.*mCurrentFocus=//')
    view=$(adb shell dumpsys activity top | grep -m1 -E '\{[0-9a-f]+ [A-Z.]{9} .F[A-Z.]{6} ' | tr -d '\r' | sed 's/^ *//' | cut -c1-160)
    adb exec-out screencap -p > "$OUT/freeze-now.png"
    h=$(md5sum "$OUT/freeze-now.png" | cut -c1-12)
    if [ "$h" = "$last" ] && [ "$k" != BACK ]; then same=$((same + 1)); else same=0; fi
    flag=""; [ $same -ge 2 ] && { flag=" STUCK"; cp "$OUT/freeze-now.png" "$OUT/freeze-$(printf %02d $i).png"; }
    echo "$i $k screen=$h$flag | window=$win | view=$view" >> "$f"
    last=$h
  done
  rm -f "$OUT/freeze-now.png"
  echo "stuck steps: $(grep -c STUCK "$f")" >> "$f"
}
freeze_walk
shots_apps 1080
adb shell wm size 1280x720; adb shell wm density 213; adb shell settings put system font_scale 1.3
adb shell am force-stop sa.urtv.home; sleep 2
shots_apps 720-large
adb shell settings put system font_scale 1.0; adb shell wm size 1920x1080; adb shell wm density 320
echo done
