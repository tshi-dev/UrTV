#!/usr/bin/env bash
# «الريموت ما يستجيب وتلفزيونك هو الشاشة الرئيسية» (R-560, report rows 765 and 846: a TCL «Percee TV» OTT box on Android 8.0). One run, about 6 minutes,
# the TV on and on ADB, the person at the TV pressing the remote's arrows and OK now and then the whole time.
# It only READS, except the Home: it makes UrTV the Home (phase U), then the TV's own home (phase S, where UrTV is also opened from its tile: phase T),
# and at the end gives Home back to whichever app had it when the run started (the TV's own home when that was ours or unknown), also when the
# run is stopped half way (a trap). Nothing is turned on or off, nothing is installed or removed.
# Each phase keeps: who has the focus and what the input dispatcher waits for (dumpsys input / window), the activities, the accessibility services,
# the TCL processes that run, keys injected over ADB (timed) against the keys the remote really sends (getevent), the home's threads (kill -3,
# /data/anr when the TV lets it be read) and the logs. Everything goes to one folder optimize/run/diag-remote-<time>/, and a short digest of it
# is put in a problem report: optimize/share.sh --preview --problem (shown, never sent by this script). Then the agent shows the person the text and,
# on their word, runs optimize/share.sh --send.
#   optimize/diag-remote.sh                  the whole run
#   optimize/diag-remote.sh --owner "<the person's words>"
set -uo pipefail
cd "$(dirname "$0")/.."
PY="${PY:-optimize/venv/bin/python}"
[ -x "$PY" ] || PY="$(command -v python3 || command -v python)"
OWNER=""
[ "${1:-}" != --owner ] || OWNER="${2:-}"
. optimize/home-journal.sh
OURS=sa.urtv.home/.MainActivity
TILE=sa.urtv.home/.HomeTile   # the «تلفزيونك» tile: an alias of MainActivity with no HOME category
D="${URTV_RUN_DIR:-optimize/run}/diag-remote-$(date +%Y%m%d-%H%M%S)"
mkdir -p "$D"
DIG="$D/digest.txt"
tv() { "$PY" -I optimize/tv.py "$1" 2> /dev/null | tr -d '\r'; }
say() { echo "$*"; echo "$*" >> "$DIG"; }
now_ms() { local n; n=$(date +%s%N 2> /dev/null); case "$n" in *N|"") echo $(( $(date +%s) * 1000 )) ;; *) echo $(( n / 1000000 )) ;; esac; }

if ! tv "getprop ro.build.version.sdk" | grep -E '^[0-9]+$' > /dev/null; then
  echo "!! The TV did not answer over ADB. Check it is on and on Wi-Fi (optimize/find-tv.sh if its address changed), then run the same command again."
  exit 1
fi
SDK=$(tv "getprop ro.build.version.sdk" | sed -n 1p)
say "diag-remote: $(tv "getprop ro.product.manufacturer" | head -n 1) $(tv "getprop ro.product.model" | head -n 1), device $(tv "getprop ro.product.device" | head -n 1), Android $(tv "getprop ro.build.version.release" | head -n 1) (SDK $SDK), build $(tv "getprop ro.build.id" | head -n 1)"
say "versions: home $(tv "dumpsys package sa.urtv.home | grep -m 1 versionCode" | sed 's/^ *//' | cut -d' ' -f1), extras $(tv "dumpsys package sa.urtv.extras | grep -m 1 versionCode" | sed 's/^ *//' | cut -d' ' -f1)"

# R-560 (a second user: a clean reinstall, the screensaver app first and the home after, brought the remote back): the two apps' versions, install
# times and signers, and whether the screensaver's settings provider answers, timed (the home reads it at its start)
for pkg in sa.urtv.screensaver sa.urtv.home sa.urtv.extras; do
  tv "dumpsys package $pkg" > "$D/package-$pkg.txt"
  say "$pkg: $(grep -m 4 -E 'versionCode=|versionName=|firstInstallTime=|lastUpdateTime=' "$D/package-$pkg.txt" | sed 's/^ *//' | tr '\n' ' ' | head -c 240)signer $(grep -m 1 -oE 'signatures=PackageSignatures\{[^}]*\}|Signatures: \[[^]]*\]' "$D/package-$pkg.txt" | grep -oE '[0-9a-f]{6,}' | head -n 1)"
done
provider_test() {   # $1: phase. The screensaver's settings provider asked once from the shell, timed (a refusal for the shell is an answer too)
  local t0 t1 o
  t0=$(now_ms); o=$(tv "content query --uri content://sa.urtv.screensaver.config 2>&1 | grep -oE '^Row: [0-9]+|SecurityException|Permission Denial|Could not find provider|Exception' | sort | uniq -c | head -n 5"); t1=$(now_ms)
  say "[$1] screensaver provider: $((t1 - t0)) ms, $(grep -c 'Row:' <<< "$o") rows; $(grep -v 'Row:' <<< "$o" | sed 's/^ *//' | tr '\n' ' ')"   # never the values: they hold the person's settings
}
provider_test start

# who has Home now (given back at the end), and the TV's own home: the journal first, else the one app besides ours that answers Home
START_HOME=$(tv "cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN" | grep -E '^[A-Za-z0-9_.]+/' | tail -n 1)
STOCK=$(jget stock 2> /dev/null || true)
if [ -z "$STOCK" ]; then
  STOCK=$(tv "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME" | sed 's/^[[:space:]]*//' \
    | grep -E '^[A-Za-z0-9_.]+/[A-Za-z0-9_.$]+$' | grep -vE '^(sa\.urtv\.|com\.google\.android\.tungsten\.setupwraith|com\.android\.settings|com\.android\.tv\.settings|android/)' \
    | grep -vE '/([A-Za-z0-9_.]*\.)?FallbackHome$' | sort -u)
  [ "$(grep -c . <<< "$STOCK")" = 1 ] || STOCK=""
fi
say "Home at the start: ${START_HOME:-none}; the TV's own home: ${STOCK:-not found}"
# R-560: where Home goes back, written down before anything changes: the Home at the start, never ours (on this box ours as Home loses the
# remote); else the TV's own home. A run stopped half way (Ctrl+C, a closed window, a crash) still puts it back (the trap below), and
# optimize/restore-home.sh reads this file when there is no journal of a home switch.
BACK_HOME=$START_HOME
case "$BACK_HOME" in ""|sa.urtv.*) BACK_HOME=$STOCK ;; esac
printf 'start=%s\nstock=%s\nback=%s\n' "$START_HOME" "$STOCK" "$BACK_HOME" > "$D/start-home.txt"
printf '%s\n' "$BACK_HOME" > "${URTV_RUN_DIR:-optimize/run}/diag-remote-home.txt"
tv "pm list packages -d" > "$D/disabled.txt"
say "off now (TCL and Google): $(grep -E 'com\.(tcl|google)' "$D/disabled.txt" | sed 's/package://' | tr '\n' ' ')"
tv "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME" > "$D/home-answerers.txt"
# 4.4 (R-595): what decides a dead remote besides the focus: may ours be the home here (the app's own word), a home of the TV that is off, a boot
# animation that never ended (Android drops keys then), who listens to keys
TRUST=$(tv "content query --uri content://sa.urtv.home.setupstate/home-trust" | grep -oE 'state=[A-Z]+' | head -n 1)
say "home trial: ${TRUST:-the app did not say}; homes that are off: $(grep -iE 'launcher|\.home$|setupwraith|leanback' "$D/disabled.txt" | sed 's/package://' | tr '\n' ' ')"
case "$TRUST" in state=PASSED|state=EXISTING|"") ;; *) say "UrTV may not be the home on this TV yet: in phase U it passes Home on to the TV's own home, so phase U shows that one" ;; esac
say "boot animation ended: $(tv "getprop service.bootanim.exit" | head -n 1), boot completed: $(tv "getprop sys.boot_completed" | head -n 1); accessibility services on: $(tv "settings get secure enabled_accessibility_services" | head -n 1 | head -c 300)"

set_home() {   # $1: a component. The role from Android 10 (tv.py skips it before), the home activity always, then Home
  printf '%s\n' "cmd role add-role-holder --user 0 android.app.role.HOME ${1%%/*}" "cmd package set-home-activity --user 0 $1" "input keyevent KEYCODE_HOME" \
    | "$PY" -I optimize/tv.py --batch > /dev/null 2>&1
}

keys_test() {   # $1: phase. Four arrows injected over ADB, each timed (the dispatcher waits for the window to take it), and the focus before and after
  local p=$1 k t0 t1 f0 f1 ms=""
  f0=$(tv "dumpsys window windows | grep -m 1 mCurrentFocus" | sed 's/^ *//')
  for k in DPAD_DOWN DPAD_UP DPAD_RIGHT DPAD_LEFT; do
    t0=$(now_ms); tv "input keyevent KEYCODE_$k" > /dev/null; t1=$(now_ms); ms="$ms $((t1 - t0))"
  done
  f1=$(tv "dumpsys window windows | grep -m 1 mCurrentFocus" | sed 's/^ *//')
  say "[$p] injected arrows, ms each (with the ADB round trip):$ms; focus before: $f0; after: $f1"
}

remote_test() {   # $1: phase, $2: seconds. What the remote really sends while the person presses: the kernel's view (getevent)
  local p=$1 s=$2 n names
  mkdir -p "$D/$p"
  echo ">>> [$p] الحين اضغط الأسهم و OK في الريموت كم مرة ($s ثانية) / press the remote's arrows and OK now ($s s)"
  tv "getevent -lt > /data/local/tmp/urtv-ge.txt 2>&1 & p=\$!; sleep $s; kill \$p" > /dev/null & WAITING=$!; wait $WAITING
  tv "cat /data/local/tmp/urtv-ge.txt; rm -f /data/local/tmp/urtv-ge.txt" > "$D/$p/getevent.txt"
  n=$(grep -c 'EV_KEY.*DOWN' "$D/$p/getevent.txt" || true)
  names=$(grep 'EV_KEY.*DOWN' "$D/$p/getevent.txt" | awk '{for (i = 1; i <= NF; i++) if ($i == "EV_KEY") print $(i + 1)}' | sort | uniq -c | awk '{printf "%s×%s ", $2, $1}')
  say "[$p] remote key presses the kernel saw in ${s}s: $n ${names:+($names)}; devices: $(grep -E '^add device|^  name:' "$D/$p/getevent.txt" | grep 'name:' | sed 's/.*name: *//' | tr '\n' ',' | head -c 200)"
}

collect() {   # $1: phase
  local p=$1 pid
  mkdir -p "$D/$p"
  tv "dumpsys input" > "$D/$p/input.txt"
  tv "dumpsys window windows" > "$D/$p/window.txt"
  tv "dumpsys window" | grep -E 'mCurrentFocus|mFocusedApp|mObscuringWindow|mInputMethodTarget|mHoldScreenWindow' > "$D/$p/window-focus.txt"
  tv "dumpsys activity activities" > "$D/$p/activities.txt"
  tv "dumpsys activity top" > "$D/$p/top.txt"
  tv "dumpsys activity services" > "$D/$p/services.txt"
  tv "dumpsys accessibility" > "$D/$p/accessibility.txt"
  tv "ps -A" > "$D/$p/ps.txt"
  [ -s "$D/$p/ps.txt" ] || tv "ps" > "$D/$p/ps.txt"
  say "[$p] Home now: $(tv "cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN" | grep -E '^[A-Za-z0-9_.]+/' | tail -n 1)"
  say "[$p] $(sed 's/^ *//' "$D/$p/window-focus.txt" | tr '\n' ';' | head -c 380)"
  say "[$p] resumed: $(grep -m 2 -E 'mResumedActivity|mFocusedActivity' "$D/$p/activities.txt" | sed 's/^ *//' | tr '\n' ';' | head -c 300)"
  say "[$p] input: $(grep -E 'FocusedApplication|FocusedWindow|PendingEvent|[Ww]aiting because|InboundQueue|ANR|isInputDispatcherPaused|DispatchEnabled|DispatchFrozen' "$D/$p/input.txt" | sed 's/^ *//' | tr '\n' ';' | head -c 380)"
  say "[$p] focused window: $(grep -m 1 mCurrentFocus "$D/$p/window-focus.txt" | sed 's/^ *//' | head -c 160)"
  say "[$p] the last keys' policy flags: $(grep -oE 'KeyEvent\(.*policyFlags=0x[0-9a-f]+' "$D/$p/input.txt" | grep -oE 'policyFlags=0x[0-9a-f]+' | sort | uniq -c | sed 's/^ *//' | tr '\n' ',' | head -c 200)"
  say "[$p] input devices: $(grep -E '^ *[0-9]+: ' "$D/$p/input.txt" | sed 's/^ *//' | tr '\n' ',' | head -c 300)"
  say "[$p] accessibility: $(grep -E 'Bound services|Enabled services|KeyEventDispatcher|touchExploration|mIsFilterKeyEventsEnabled|flags=' "$D/$p/accessibility.txt" | sed 's/^ *//' | tr '\n' ';' | head -c 380)"
  say "[$p] TCL processes: $(grep -oE '(com\.tcl|com\.android\.tv|com\.google\.android\.(tvlauncher|leanbacklauncher|tv\.remote))[A-Za-z0-9_.:]*' "$D/$p/ps.txt" | sort -u | tr '\n' ' ')"
  # the home's threads: where its main thread is
  pid=$(tv "pidof sa.urtv.home" | sed -n 1p)
  if [ -n "$pid" ]; then
    tv "kill -3 $pid" > /dev/null; pause 3
    tv "ls -l /data/anr" > "$D/$p/anr-list.txt"
    tv "cat /data/anr/traces.txt" > "$D/$p/traces.txt"
    [ -s "$D/$p/traces.txt" ] || "$PY" -I optimize/tv.py --pull /data/anr "$D/$p/anr" > /dev/null 2>&1 || true
    say "[$p] home pid $pid; its main thread: $(awk '/Cmd line: sa.urtv.home$/{h=1} h && /^"main"/{m=1} m{print; if (++n >= 8) exit}' "$D/$p/traces.txt" 2> /dev/null | sed 's/^ *//' | tr '\n' ';' | head -c 380)"
    [ -s "$D/$p/traces.txt" ] || say "[$p] /data/anr: $(head -c 200 "$D/$p/anr-list.txt" | tr '\n' ' ')"
  else
    say "[$p] home not running"
  fi
}

logs() {   # the system's logs around it: ANRs, focus, processes that died, key handling
  tv "logcat -d -b events" > "$D/events.txt"
  tv "logcat -d" > "$D/main.txt"
  say "events: $(grep -E 'am_anr|input_focus|am_crash|am_proc_died|am_kill|am_low_memory' "$D/events.txt" | grep -E 'tcl|urtv|launcher|input_focus|am_anr' | tail -n 14 | sed 's/^.* \(am_\|input_\)/\1/' | tr '\n' ';' | head -c 1200)"
  say "main: $(grep -iE 'InputDispatcher|Input event|ANR in|Application is not responding|dropping|tclremote|keycustom|partnercustomizer|rcservice|remote' "$D/main.txt" | tail -n 14 | cut -c 19- | tr '\n' ';' | head -c 1400)"
}

RESTORED=no
restore() {   # Home back to BACK_HOME, once, whatever stopped the run
  [ "$RESTORED" = no ] || return 0
  RESTORED=yes
  if [ -n "$BACK_HOME" ] && set_home "$BACK_HOME"; then
    say "Home at the end: $(tv "cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN" | grep -E '^[A-Za-z0-9_.]+/' | tail -n 1) (given back to $BACK_HOME)"
  else
    echo "!! Home could not be given back (the TV did not answer, or its own home is not known). Run optimize/restore-home.sh now, the TV on and on Wi-Fi."
  fi
}
trap restore EXIT
WAITING=
trap '[ -z "$WAITING" ] || kill "$WAITING" 2> /dev/null; restore; exit 130' INT TERM HUP
pause() { sleep "$1" & WAITING=$!; wait $WAITING; }   # a stop signal ends the wait at once (a foreground sleep would hold the trap until it ends)
echo "للشخص: خلّ الريموت في يدك، وطول التشغيل (حوالي 6 دقايق) اضغط الأسهم و OK كل شوي، خصوصاً لما يطلع سطر يبدأ بـ >>>."
echo "Phase U: UrTV is the Home."
set_home "$OURS"; pause 5
keys_test U-start
remote_test U-start 15
echo "(waiting 75 s with UrTV as the Home: the remote moved briefly, then froze)"
pause "${URTV_DIAG_WAIT:-75}"
remote_test U 20
keys_test U
provider_test U
collect U
if [ -n "$STOCK" ]; then
  echo "Phase S: the TV's own home is the Home."
  set_home "$STOCK"; pause 8
  remote_test S 15
  keys_test S
  collect S
  echo "Phase T: UrTV opened from its tile, the TV's own home still the Home."
  tv "am start -n $TILE" > /dev/null; pause 6
  remote_test T 20
  keys_test T
  collect T
  tv "input keyevent KEYCODE_HOME" > /dev/null
  say "TCL processes only with the TV's own home (S, not U): $(comm -13 <(grep -oE 'com\.tcl[A-Za-z0-9_.:]*' "$D/U/ps.txt" | sort -u) <(grep -oE 'com\.tcl[A-Za-z0-9_.:]*' "$D/S/ps.txt" | sort -u) | tr '\n' ' ')"
  say "TCL services only with the TV's own home (S, not U): $(comm -13 <(grep -oE 'ServiceRecord\{[^ ]+ [^ ]+ com\.tcl[^}]*' "$D/U/services.txt" | awk '{print $3}' | sort -u) <(grep -oE 'ServiceRecord\{[^ ]+ [^ ]+ com\.tcl[^}]*' "$D/S/services.txt" | awk '{print $3}' | sort -u) | tr '\n' ' ' | head -c 600)"
else
  say "Phase S skipped: the TV's own home is not known (no journal, and not exactly one other app answers Home)"
fi
logs

restore   # Home back now (the trap does it too if the run stops before)
echo
echo "Everything is in $D (only on this computer). The digest goes into a problem report, NOT sent yet:"
bash optimize/share.sh --preview --problem --owner "$OWNER" "diag-remote (R-560): $(tr '\n' ' ' < "$DIG")"
echo
echo "Show the person the text above. Only on their word: optimize/share.sh --send"
