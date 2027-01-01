#!/usr/bin/env bash
# The home screen's favourites row, for agents and scripts: no remote, no long-press.
#   optimize/dock.sh show                  the current order, first to last. The row reads like Arabic: the FIRST app is on the RIGHT
#                                          (in English, on the left); `set` takes them in the same order
#   optimize/dock.sh apps                  every app that can go in it: package | name
#   optimize/dock.sh set PKG1 PKG2 ...     a new order, first to last: PKG1 on the right in Arabic (up to 10; exactly those, never topped up)
#   optimize/dock.sh reset                 back to the defaults in android/launcher/.../config.xml
#   optimize/dock.sh hidden                apps left off the home screen, and why: package | reason
#   optimize/dock.sh hide PKG ...          take these off the home screen (all its lists)
#   optimize/dock.sh show PKG ...          put these on it, even against the rules (the TV's own home doesn't list them)
#   optimize/dock.sh names                 every app's name: package | shown | its own | from (agent, own, table)
#   optimize/dock.sh name PKG 'الاسم' ...   give apps an Arabic name on this TV (pairs; '' = its usual name again)
#   optimize/dock.sh names-clear           every app back to its usual name
#   optimize/dock.sh input-names           the TV's inputs: id | shown | the TV's own name | ours | CEC device name | state (connected/standby/disconnected)
#   optimize/dock.sh input-name ID 'PS5'   name an input in the sources list on this TV (ID from input-names; '' = the TV's own name again)
#   optimize/dock.sh sleep 30              «مؤقت النوم» for the whole TV: 15 30 60 90, or any 1 to 600 minutes; then the TV goes to sleep
#   optimize/dock.sh sleep                 how the timer stands: minutes left, and what its end will do
#   optimize/dock.sh sleep cancel          stop it
#   optimize/dock.sh backsaver on|off        «الرجوع يفتح شاشة التوقف»: Back on our home starts the screensaver (off by default; the TV row in «الشاشة الرئيسية» is set too); no argument says how it stands
#   optimize/dock.sh message on|off          «رسائل الجوال» (4.3 #53): a paired phone's short message shown on the screen for 20 s (on by default); no argument says how it stands
#   optimize/dock.sh message overapps on|off «فوق التطبيقات»: also over a film or a match (on by default); off = only on our home and the screensaver
#   optimize/dock.sh overlay on|off|status   4.4 «فوق تطبيق آخر» of the kick-off alert: lets the add-on «إضافات تلفزيونك» draw the corner notice over another app (SYSTEM_ALERT_WINDOW of sa.urtv.extras, the home holds none; off by default)
#   optimize/dock.sh familydns on|off|status|grant   «حماية العائلة (DNS)»: Private DNS to AdGuard Family, checked and undone by optimize/familydns.sh
#   optimize/dock.sh cast on|off|status    «البث من الجوال» on a Chromecast with Google TV: casting and the Google Home remote kept (on, the default) or our home first (off); optimize/cast.sh
#   optimize/dock.sh extras-setup          turn on «إضافات تلفزيونك» (UrTV Extras, optimize/install.sh addon first; once): the sleep timer's screen-off, the phone remote's
#                                          keys and typing in other apps, the Settings key outside the home, the Home button on a Google TV
#                                          (sleep-setup and type-setup: the old names, the same step)
#   optimize/dock.sh home-watch on|off|status   4.4 Google TV: «the person's home is ours» for the add-on's Home watch (the role alone never moves
#                                          the Home key there: TCL G10/G08, Changhong Android 14, Sony BRAVIA VH21, Xiaomi MiTV-AFMU0/1); after extras-setup
#   optimize/dock.sh home-key on|off|status    4.4 «زر الرئيسية يفتح تلفزيونك مباشرة»: the add-on catches the remote's Home key (on by default on a Google TV,
#                                          only while the person's home is ours; the window watch stays as the fallback)
#   optimize/dock.sh saver-keep on|off|status  4.4 (R-475): while on (set by our own hand-off: the setup, saver.sh on, install.sh saver), the home puts our
#                                              screensaver back once when the TV resets it (with WRITE_SECURE_SETTINGS), else says so once; a choice the person makes clears it
#   optimize/dock.sh boot-home on|off|status   4.4 «ابدأ بالرئيسية بعد التشغيل» (R-410): UrTV in front a few seconds after the TV starts (on by default on Changhong and
#                                          Skyworth, which boot into Live TV after a power cut; the TV's own «boot input» setting is the better way where it has one)
#   optimize/dock.sh key-filter on|off|status  4.4 «فلتر أزرار الريموت» (R-408): off = the add-on never filters the remote's keys (a key remapper of the person's
#                                          gets them all; the Home catch, the Settings key outside the home and the remote buttons over apps stop; on is the default)
#   optimize/dock.sh key                   «أزرار الريموت»: this remote's app buttons (YouTube, Netflix…: the ones its brand has) and the app each opens
#   optimize/dock.sh key BUTTON PKG        give one of this remote's buttons (the ids `key` lists: youtube, netflix…) another app; `default` = as before. Over other apps with «إضافات تلفزيونك» (extras-setup)
#   optimize/dock.sh key list              4.4 «علّم زر»: the buttons the person taught, CODE:SCAN=what each opens
#   optimize/dock.sh key learn             the TV waits 10 seconds for a press («اضغط الزر»), then the person chooses on the TV what it opens
#   optimize/dock.sh key learn CODE:SCAN TARGET   the same from here: a package, @settings (the TV's), @center, @inputs, @home or @none. At most 12; never Home, Back, OK,
#                                          the arrows, volume, power, digits, voice or a game controller. Over other apps with «إضافات تلفزيونك» (extras-setup)
#   optimize/dock.sh key forget CODE:SCAN|all   the button is as before
#   optimize/dock.sh pin set 1234         «الرقابة الأبوية»: the master PIN (4 digits), set or changed from here without the old one; never printed back
#   optimize/dock.sh pin lock PKG          lock one app (its package, e.g. com.netflix.ninja), a pill (@inputs @wifi @tvsettings @tasks @saver @listen @sleep @center) or @urtv (our settings); `pin unlock PKG` opens it again
#   optimize/dock.sh pin status            what is set: PIN or not, what is locked, kids mode, wrong tries (never the PIN)
#   optimize/dock.sh pin off               no PIN: nothing asks, kids mode ends; the apps chosen stay for the next PIN
#   optimize/dock.sh pin reset             the PIN was forgotten: everything parental back to nothing (the PIN, the locks, kids mode, the wrong tries), and «محفظتي» is wiped
#   optimize/dock.sh ramtier low|mid|normal|auto   a test switch: the memory tier the home uses (auto = the TV's real one); counts from the next start of the home
#   optimize/dock.sh whatsnew again|status   4.4 «الجديد في التحديث»: again = the home opens the page of what is new once more by itself at its next calm start
#                                          (as after an update), status = what was decided and for which build. A tester's switch; nothing else changes
#   optimize/dock.sh lite-signals clear|status   4.4: the signs of a weak TV, for which the home offers «الوضع الخفيف» (never on by itself). clear: forgotten,
#                                          the TV as before a test (an answer already given stays); counts from the next start of the home
#   optimize/dock.sh debug traynoglass|nopillpanel|nowifimark|nosnapshot|nocardglass|nokeyfilter|keytrace|nolift|noglow|noshine|noscale|notitle|plainfocus|nobackdrop|radioslow|fullmeasure [on|off]   a tester's switch: one piece of the home's drawing off (on is the default word); `debug all off` puts every one back, `debug show` lists them; the home starts over at each change
# The home screen redraws at once; the sleep timer's pill too. Only ADB can do this (sa.urtv.home/.DockReceiver needs the shell's DUMP).
set -euo pipefail
cd "$(dirname "$0")/.."
PY="${PY:-optimize/venv/bin/python}"
send() {   # $1 action, $2 extra arguments; prints the receiver's answer (the "data" of am broadcast); fails when there is none or it is an error
  local raw out
  raw=$("$PY" -I optimize/tv.py "am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.$1 ${2:-}" | tr -d '\r') || raw=""
  # no «data=» at all = the receiver never ran (app missing, another signature, just updated): that is not «done»
  if ! grep -q 'data=' <<< "$raw"; then
    echo "!! dock.sh: no answer from the TV's home app (it is not installed, was just updated, or the connection dropped), so nothing is known to have changed. Run optimize/install.sh launcher, then the same command again." >&2
    return 1
  fi
  out=$(sed -n '/data="/,$p' <<< "$raw" | sed '1s/.*data="//; $s/"$//')
  echo "$out"
  [[ "$out" != error:* ]]
}
case "${1:-}:$#" in
  familydns:*) shift; exec optimize/familydns.sh "$@" ;;
  cast:*) shift; exec optimize/cast.sh "$@" ;;
  show:1) send GET_DOCK && echo "(first = the row's start: the rightmost app on the TV in Arabic, the leftmost in English)" ;;
  apps:*)  send LIST_APPS ;;
  reset:*) send RESET_DOCK ;;
  ramtier:2) case "$2" in low|mid|normal|auto) send RAM_TIER "--es tier $2" ;; *) echo "usage: optimize/dock.sh ramtier low|mid|normal|auto"; exit 1 ;; esac ;;
  ramtier:*) echo "usage: optimize/dock.sh ramtier low|mid|normal|auto"; exit 1 ;;
  whatsnew:2) case "$2" in again|status) send WHATSNEW "--es mode $2" ;; *) echo "usage: optimize/dock.sh whatsnew again|status"; exit 1 ;; esac ;;
  whatsnew:*) echo "usage: optimize/dock.sh whatsnew again|status"; exit 1 ;;
  lite-signals:2) case "$2" in clear|status) send LITE_SIGNALS "--es mode $2" ;; *) echo "usage: optimize/dock.sh lite-signals clear|status"; exit 1 ;; esac ;;
  lite-signals:*) echo "usage: optimize/dock.sh lite-signals clear|status"; exit 1 ;;
  debug:1) echo "usage: optimize/dock.sh debug traynoglass|nopillpanel|nowifimark|nosnapshot|nocardglass|nokeyfilter|keytrace|nolift|noglow|noshine|noscale|notitle|plainfocus|nobackdrop|radioslow|fullmeasure [on|off] | all off | show"; exit 1 ;;
  debug:*) case "$2" in
      show) send DEBUG "--es flag show" ;;
      all) [ "${3:-}" = off ] || { echo "usage: optimize/dock.sh debug all off"; exit 1; }; send DEBUG "--es flag all --es value off" ;;
      traynoglass|nopillpanel|nowifimark|nosnapshot|nocardglass|nokeyfilter|keytrace|nolift|noglow|noshine|noscale|notitle|plainfocus|nobackdrop|radioslow|fullmeasure) case "${3:-on}" in on|off) send DEBUG "--es flag $2 --es value ${3:-on}" ;; *) echo "usage: optimize/dock.sh debug $2 on|off"; exit 1 ;; esac ;;
      *) echo "usage: optimize/dock.sh debug traynoglass|nopillpanel|nowifimark|nosnapshot|nocardglass|nokeyfilter|keytrace|nolift|noglow|noshine|noscale|notitle|plainfocus|nobackdrop|radioslow|fullmeasure [on|off] | all off | show"; exit 1 ;;
    esac ;;
  hidden:*) send HIDDEN ;;
  hide:*|show:*)
    what=$(tr '[:lower:]' '[:upper:]' <<< "$1")
    shift
    [ $# -gt 0 ] || { echo "usage: optimize/dock.sh hide|show PKG ..."; exit 1; }
    for p in "$@"; do [[ "$p" =~ ^(@games|[A-Za-z0-9_.]+)$ ]] || { echo "not a package name: $p"; exit 1; }; done
    send "$what" "--es apps $(IFS=,; echo "$*")" ;;
  set:*)
    shift
    [ $# -gt 0 ] || { echo "usage: optimize/dock.sh set PKG1 PKG2 ..."; exit 1; }
    for p in "$@"; do [[ "$p" =~ ^(@games|[A-Za-z0-9_.]+)$ ]] || { echo "not a package name: $p"; exit 1; }; done
    send SET_DOCK "--es apps $(IFS=,; echo "$*")" ;;
  key:1) send KEY_APP ;;
  key:2)
    case "$2" in
      list) send KEY_TEACH "--es op list" ;;
      learn)
        # the TV's own screen waits for the press: our home comes to the front first (Android lets no app in the background open a screen)
        "$PY" -I optimize/tv.py "am start -n sa.urtv.home/.MainActivity" > /dev/null 2>&1 || true
        sleep "${DOCK_WAIT:-2}"
        send KEY_TEACH "--es op learn" ;;
      *) echo "usage: optimize/dock.sh key [BUTTON PKG|default] | key list | key learn [CODE:SCAN TARGET] | key forget CODE:SCAN|all"; exit 1 ;;
    esac ;;
  key:4)
    usage="usage: optimize/dock.sh key learn CODE:SCAN PKG|@settings|@center|@inputs|@home|@none (the numbers: \`adb logcat -s UrTVKeys\` prints them at a press)"
    [[ "$2" == learn && "$3" =~ ^[0-9]{1,5}:[0-9]{1,5}$ ]] || { echo "$usage"; exit 1; }
    [[ "$4" =~ ^@(settings|center|inputs|home|none)$ || "$4" =~ ^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z0-9_]+)+$ ]] || { echo "$usage"; exit 1; }
    send KEY_TEACH "--es op learn --es key $3 --es app $4" ;;
  key:3)
    if [[ "$2" == forget ]]; then
      [[ "$3" == all || "$3" =~ ^[0-9]{1,5}:[0-9]{1,5}$ ]] || { echo "usage: optimize/dock.sh key forget CODE:SCAN|all (from optimize/dock.sh key list)"; exit 1; }
      send KEY_TEACH "--es op forget --es key $3"; exit
    fi
    [[ "$2" =~ ^[a-z]+$ ]] || { echo "usage: optimize/dock.sh key [BUTTON PKG|default] (BUTTON from optimize/dock.sh key)"; exit 1; }
    [[ "$3" == default || "$3" =~ ^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z0-9_]+)+$ ]] || { echo "usage: optimize/dock.sh key $2 PKG|default (PKG from optimize/dock.sh apps)"; exit 1; }
    send KEY_APP "--es key $2 --es app $3" || exit 1
    "$PY" -I optimize/tv.py "am broadcast -n sa.urtv.screensaver/.SaverReceiver -a sa.urtv.screensaver.SET --es keyapp $2=$3" > /dev/null 2>&1 || true ;;   # the TV's row says the same
  backsaver:1) send BACK_SAVER "--es mode status" ;;
  backsaver:2)
    # the home's switch, then the same on the screensaver's row (its settings show it; the home follows that row only when it changes)
    case "$2" in on|off) send BACK_SAVER "--es mode $2"; "$PY" -I optimize/tv.py "am broadcast -n sa.urtv.screensaver/.SaverReceiver -a sa.urtv.screensaver.SET --es backsaver $2" > /dev/null 2>&1 || true ;; *) echo "usage: optimize/dock.sh backsaver [on|off]"; exit 1 ;; esac ;;
  message:1) send PHONE_MESSAGE "--es mode status" ;;
  message:2)
    case "$2" in on|off) send PHONE_MESSAGE "--es mode $2" ;; *) echo "usage: optimize/dock.sh message [on|off] | message overapps on|off"; exit 1 ;; esac ;;
  message:3)
    [ "$2" = overapps ] || { echo "usage: optimize/dock.sh message overapps on|off"; exit 1; }
    case "$3" in on|off) send PHONE_MESSAGE "--es mode status --es overapps $3" ;; *) echo "usage: optimize/dock.sh message overapps on|off"; exit 1 ;; esac ;;
  overlay:2)
    # 4.4: the appop behind «الظهور فوق التطبيقات», for the ADD-ON «إضافات تلفزيونك» (sa.urtv.extras draws the notice; the home holds no overlay permission: Play Protect).
    # On some TVs the Settings screen for it is hidden, so the person's choice is set from here. Without the add-on there is nothing to allow: say so, change nothing.
    case "$2" in
      on|status)
        if ! "$PY" -I optimize/tv.py "pm list packages sa.urtv.extras" | tr -d '\r' | grep -x "package:sa.urtv.extras" > /dev/null; then
          echo "overlay: «إضافات تلفزيونك» is not installed on this TV: it draws the notice over another app. Offer it to the person: optimize/install.sh addon (or the add-on's install screen on the TV), then run this again"; exit 1
        fi ;;
    esac
    case "$2" in
      on) "$PY" -I optimize/tv.py "appops set sa.urtv.extras SYSTEM_ALERT_WINDOW allow" > /dev/null; echo "overlay: on (the kick-off notice may show over another app when «فوق تطبيق آخر» is نعم)" ;;
      off) "$PY" -I optimize/tv.py "appops set sa.urtv.extras SYSTEM_ALERT_WINDOW default" > /dev/null 2>&1 || true; "$PY" -I optimize/tv.py "appops set sa.urtv.home SYSTEM_ALERT_WINDOW default" > /dev/null 2>&1 || true; echo "overlay: off" ;;
      status) "$PY" -I optimize/tv.py "appops get sa.urtv.extras SYSTEM_ALERT_WINDOW" | tr -d '\r' ;;
      *) echo "usage: optimize/dock.sh overlay on|off|status"; exit 1 ;;
    esac ;;
  overlay:*) echo "usage: optimize/dock.sh overlay on|off|status"; exit 1 ;;
  sleep:1) send SLEEP_TV ;;
  sleep:2)
    case "$2" in
      cancel) minutes=0 ;;
      ""|*[!0-9]*) echo "usage: optimize/dock.sh sleep [MINUTES | cancel]"; exit 1 ;;
      *) minutes=$2; [ "$minutes" -le 600 ] || { echo "minutes: 1 to 600"; exit 1; } ;;
    esac
    send SLEEP_TV "--ei minutes $minutes" ;;
  extras-setup:1|sleep-setup:1|type-setup:1)
    # 4.3.3: the home has no accessibility service any more; the one service is in the optional add-on «إضافات تلفزيونك» (sa.urtv.extras, optimize/install.sh addon):
    # the sleep timer's screen-off, the phone remote's keys and typing in other apps, the Settings key outside our home, the Home-button watch on a Google TV.
    # sleep-setup and type-setup are the old names of the same step.
    svc="sa.urtv.extras/sa.urtv.home.ExtrasA11yService"; what="«إضافات تلفزيونك» (UrTV Extras)"
    done_msg="«إضافات تلفزيونك» is on: the end of «وقت المشاهدة» turns the screen off, the phone remote presses keys and types in the app in front, the Settings key works in other apps, and on a Google TV the Home button comes back to UrTV"
    if ! "$PY" -I optimize/tv.py "pm list packages sa.urtv.extras" | tr -d '\r' | grep -x "package:sa.urtv.extras" > /dev/null; then
      echo "!! «إضافات تلفزيونك» (sa.urtv.extras) is not installed on the TV: optimize/install.sh addon first, then the same command again. (Play Protect may ask: the person presses «تثبيت على أي حال».)"
      exit 1
    fi
    cur=$("$PY" -I optimize/tv.py "settings get secure enabled_accessibility_services; settings get secure accessibility_enabled" | tr -d '\r')
    now=$(sed -n 1p <<< "$cur")
    # «null» means no service is on. So does an empty line over a switch that is a number (R-1000: Android 8 and 9 leave the list empty when an app with such a service is
    # removed), asked twice; otherwise the TV did not say, and the person's own list must not be overwritten
    if [ -z "$now" ] && [[ "$(sed -n 2p <<< "$cur")" =~ ^[0-9]+$ ]]; then
      cur=$("$PY" -I optimize/tv.py "settings get secure enabled_accessibility_services; settings get secure accessibility_enabled" | tr -d '\r')
      now=$(sed -n 1p <<< "$cur")
      if [ -z "$now" ] && [[ "$(sed -n 2p <<< "$cur")" =~ ^[0-9]+$ ]]; then now=null; fi
    fi
    if [ -z "$now" ] || [ -z "$(sed -n 2p <<< "$cur")" ]; then
      echo "!! enabled_accessibility_services: the TV did not say which accessibility services are on, so $what was NOT added and nothing was changed. Run the same command again."
      exit 1
    fi
    # what the TV had, once (optimize/reset.sh takes our entry out again and puts the switch back as it was)
    if [ ! -f "${URTV_RUN_DIR:-optimize/run}/accessibility-before.txt" ]; then
      mkdir -p "${URTV_RUN_DIR:-optimize/run}"
      printf 'accessibility_enabled=%s\n' "$(sed -n 2p <<< "$cur")" > "${URTV_RUN_DIR:-optimize/run}/accessibility-before.txt"
    fi
    # the list goes to the TV's shell in single quotes (a service like pkg/.Svc$Inner must not have its $Inner expanded)
    case "$now" in
      *"$svc"*)
        # in the list but maybe not running: after an update of the app Android unbinds it and binds it again only when the list changes
        # (or at a boot). Only when the TV's own answer says which services are bound and ours is not among them, the same list goes back
        # through a change Android listens to: ours out for a moment, then the list exactly as it was (other apps' entries untouched).
        bound=$("$PY" -I optimize/tv.py "dumpsys accessibility" | tr -d '\r' | grep -m1 'Bound services:' || true)
        if [ -n "$bound" ] && [[ "$bound" != *"$svc"* && ( "$svc" != sa.urtv.extras/* || "$bound" != *"label=إضافات تلفزيونك"* ) ]] && [[ "$now" =~ ^[A-Za-z0-9_.\$/:]+$ ]]; then
          rest=$(tr ':' '\n' <<< "$now" | grep -vxF "$svc" | paste -sd: - || true)
          if [ -n "$rest" ]; then "$PY" -I optimize/tv.py "settings put secure enabled_accessibility_services '$rest'" >/dev/null
          else "$PY" -I optimize/tv.py "settings delete secure enabled_accessibility_services" >/dev/null; fi
          "$PY" -I optimize/tv.py "settings put secure enabled_accessibility_services '$now'" >/dev/null
          echo "$what was already on in the list but Android was not running it: the same list was written again so Android binds it"
        else echo "$what was already on"; fi ;;
      null|"") "$PY" -I optimize/tv.py "settings put secure enabled_accessibility_services '$svc'" >/dev/null ;;
      *) if [[ "$now" =~ ^[A-Za-z0-9_.\$/:]+$ ]]; then
           now=$(tr ':' '\n' <<< "$now" | grep -v '^sa\.urtv\.home/' | grep . | paste -sd: - || true)   # the home's own services of 4.3.2 and before are gone: their dead entries leave
           "$PY" -I optimize/tv.py "settings put secure enabled_accessibility_services '${now:+$now:}$svc'" >/dev/null
         else echo "!! enabled_accessibility_services: the list on this TV has a character this script does not send, so $what was not added"; exit 1; fi ;;
    esac
    "$PY" -I optimize/tv.py "settings put secure accessibility_enabled 1" >/dev/null
    after=$("$PY" -I optimize/tv.py "settings get secure enabled_accessibility_services" | tail -n 1 | tr -d '\r')
    case "$after" in *"$svc"*) ;; *) echo "!! enabled_accessibility_services: this TV did not take $what (it says ${after:-nothing})" ;; esac
    # 4.4: in the list is not running. A TCL's TclAppBoot refused the first bind («forbid bind service sa.urtv.extras/…»), and a force-stopped add-on is not bound
    # again by itself: Android's own answer (Bound services) is read, and while ours is not in it the list goes off and on again (a change Android listens to),
    # twice at most. A TV that does not say what is bound is left as it is (nothing guessed). TCL's boot manager is also told the add-on may start and be
    # bound at boot (AUTO_START, ASSOC_START), written to disk at once (appops write-settings: AppOps flushes 30 min later, a restart before lost it; 4.4 T3).
    "$PY" -I optimize/tv.py "appops set sa.urtv.extras AUTO_START allow 2> /dev/null; appops set sa.urtv.extras APP_AUTO_START allow 2> /dev/null; cmd appops set sa.urtv.extras AUTO_START allow 2> /dev/null; cmd appops set sa.urtv.extras APP_AUTO_START allow 2> /dev/null; cmd appops set sa.urtv.extras ASSOC_START allow 2> /dev/null; appops set sa.urtv.extras ASSOC_START allow 2> /dev/null; appops write-settings 2> /dev/null" > /dev/null 2>&1 || true
    bound=unknown
    for try in 1 2 3; do
      sleep 2
      b=$("$PY" -I optimize/tv.py "dumpsys accessibility" | tr -d '\r' | grep -m1 'Bound services:' || true)
      [ -n "$b" ] || break
      if [[ "$b" == *"$svc"* || ( "$svc" == sa.urtv.extras/* && "$b" == *"label=إضافات تلفزيونك"* ) ]]; then bound=yes; break; fi   # plain Android names a bound service by its label only
      bound=no
      [ "$try" = 3 ] && break
      now=$("$PY" -I optimize/tv.py "settings get secure enabled_accessibility_services" | tail -n 1 | tr -d '\r')
      [[ "$now" == *"$svc"* ]] && [[ "$now" =~ ^[A-Za-z0-9_.\$/:]+$ ]] || break
      rest=$(tr ':' '\n' <<< "$now" | grep -vxF "$svc" | paste -sd: - || true)
      if [ -n "$rest" ]; then "$PY" -I optimize/tv.py "settings put secure enabled_accessibility_services '$rest'" >/dev/null
      else "$PY" -I optimize/tv.py "settings delete secure enabled_accessibility_services" >/dev/null; fi
      "$PY" -I optimize/tv.py "settings put secure enabled_accessibility_services '$now'" >/dev/null
      echo "$what is in the list but Android did not run it (a TV may refuse the first bind): the list was turned off and on again ($try)"
    done
    if [ "$bound" = no ]; then
      echo "!! $what is in the list but Android does not run it, even after turning it off and on twice. Ask the person, in Arabic: «افتح إعدادات التلفزيون ← تسهيل الاستخدام ← إضافات تلفزيونك، أطفئها وشغّلها من جديد». Then optimize/dock.sh extras-setup again to check."
      exit 1
    fi
    [ "$bound" = yes ] && echo "Android runs it (Bound services)."
    echo "$done_msg" ;;
  home-key:2)
    case "$2" in
      on|off|status) send HOME_KEY "--es mode $2" ;;
      *) echo "usage: optimize/dock.sh home-key on|off|status"; exit 1 ;;
    esac ;;
  home-key:*) echo "usage: optimize/dock.sh home-key on|off|status"; exit 1 ;;
  key-filter:2)
    case "$2" in
      on|off|status) send KEY_FILTER "--es mode $2" ;;
      *) echo "usage: optimize/dock.sh key-filter on|off|status"; exit 1 ;;
    esac ;;
  key-filter:*) echo "usage: optimize/dock.sh key-filter on|off|status"; exit 1 ;;
  saver-keep:2)   # 4.4 (R-475): the screensaver keeper, see the usage above
    case "$2" in
      on|off|status) send SAVER_KEEP "--es mode $2" ;;
      *) echo "usage: optimize/dock.sh saver-keep on|off|status"; exit 1 ;;
    esac ;;
  saver-keep:*) echo "usage: optimize/dock.sh saver-keep on|off|status"; exit 1 ;;
  boot-home:2)
    case "$2" in
      on|off|status) send BOOT_HOME "--es mode $2" ;;
      *) echo "usage: optimize/dock.sh boot-home on|off|status"; exit 1 ;;
    esac ;;
  boot-home:*) echo "usage: optimize/dock.sh boot-home on|off|status"; exit 1 ;;
  home-watch:2)
    case "$2" in
      on|off|status) send HOME_WANTED "--es mode $2" ;;
      *) echo "usage: optimize/dock.sh home-watch on|off|status"; exit 1 ;;
    esac ;;
  home-watch:*) echo "usage: optimize/dock.sh home-watch on|off|status"; exit 1 ;;
  pin:*)
    shift
    case "${1:-}:$#" in
      set:2) [[ "$2" =~ ^[0-9]{4}$ ]] || { echo "usage: optimize/dock.sh pin set <4 digits>"; exit 1; }
             send PIN_SET "--es pin $2" ;;
      lock:2|unlock:2) [[ "$2" =~ ^(@[a-z]+|[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z][A-Za-z0-9_]*)+)$ ]] || { echo "usage: optimize/dock.sh pin lock|unlock <package, e.g. com.example.app, or a pill like @wifi, or @urtv>"; exit 1; }
             send "PIN_$(printf '%s' "$1" | tr '[:lower:]' '[:upper:]')" "--es target $2" ;;
      status:1) send PIN_STATUS ;;
      off:1) send PIN_OFF ;;
      reset:1) send PIN_RESET ;;
      *) echo "usage: optimize/dock.sh pin set <4 digits> | lock <target> | unlock <target> | status | off | reset"; exit 1 ;;
    esac ;;
  names:1) send NAMES ;;
  names-clear:1) send CLEAR_NAMES ;;
  name:*)
    shift
    [ $# -gt 0 ] && [ $(( $# % 2 )) -eq 0 ] || { echo "usage: optimize/dock.sh name PKG 'الاسم' [PKG 'الاسم' ...]"; exit 1; }
    pairs=""
    while [ $# -gt 0 ]; do
      [[ "$1" =~ ^[A-Za-z0-9_.]+$ ]] || { echo "not a package name: $1"; exit 1; }
      case "$2" in *"'"*|*";"*|*"|"*) echo "no ' ; or | in a name: $2"; exit 1 ;; esac
      pairs="$pairs${pairs:+;}$1|$2"
      shift 2
    done
    send SET_NAMES "--es names '$pairs'" ;;
  input-names:1) send INPUT_NAMES ;;
  input-name:3)
    # the id goes to the TV's shell in single quotes, so a $ in it (com.x/.Svc$Inner/HDMI1) is not expanded there
    id_ok='^[A-Za-z0-9._/%:\$-]+$'
    [[ "$2" =~ $id_ok ]] || { echo "not an input id (use one from: optimize/dock.sh input-names)"; exit 1; }
    bytes=$(printf '%s' "$3" | LC_ALL=C wc -c)
    plain=$(printf '%s' "$3" | LC_ALL=C tr -d '\000-\037\177' | LC_ALL=C wc -c)
    [ "$bytes" -eq "$plain" ] || { echo "a name is one line with no control characters"; exit 1; }   # (the names are the owner's: no error line repeats one)
    chars=$(printf '%s' "$3" | LC_ALL=C tr -d '\200-\277' | LC_ALL=C wc -c)   # letters, not bytes (an Arabic letter is two bytes)
    [ "$chars" -le 20 ] || { echo "a name is up to 20 characters"; exit 1; }
    esc=$(printf '%s' "$3" | sed "s/'/'\\\\''/g")   # an apostrophe inside the quotes, as optimize/type.sh does; the app decides whether the name is kept
    send SET_INPUT_NAME "--es id '$2' --es name '$esc'" ;;
  input-name:*) echo "usage: optimize/dock.sh input-name ID 'الاسم'   (ID from: optimize/dock.sh input-names; '' = the TV's own name)"; exit 1 ;;
  *) sed -n '2,/^# The home screen redraws/p' "$0"; exit 1 ;;
esac
