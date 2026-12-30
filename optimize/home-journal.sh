# Sourced by install.sh, run.sh and restore-home.sh (needs PY). The journal of a home switch: optimize/run/home-switch.json.
# install.sh writes it before it changes anything on the TV (the stock home, the setup wizard and the HOME role holder as they
# were), so a restart of the TV in the middle of the switch (it kills the safety switch with the shell) can be undone from here.
#   state: switching (changes may be on the TV) · done (the new home was confirmed) · restored · aborted (nothing was changed)
#   step (the last field, after the fields the app's SetupEngine writes too): the step of the switch that is about to act, written BEFORE it acts (armed, wizard_off, wifi_check, home_start,
#         stock_off, switch, verify): after a cut-off the journal says how far the switch got
TV_TMP=/data/local/tmp
jfile() { echo "${URTV_RUN_DIR:-optimize/run}/home-switch.json"; }
jget() { [ -f "$(jfile)" ] || return 0; sed -n "s/^  \"$1\": \"\(.*\)\",*\$/\1/p" "$(jfile)" | sed -n 1p; }
jwrite() {   # nonce state stock role_holder_before wizard_before stock_before
  local f; f=$(jfile); mkdir -p "$(dirname "$f")"
  printf '{\n  "nonce": "%s",\n  "state": "%s",\n  "stock": "%s",\n  "role_holder_before": "%s",\n  "wizard_before": "%s",\n  "stock_before": "%s",\n  "safety_switch": "armed",\n  "written": "%s",\n  "step": "armed"\n}\n' \
    "$1" "$2" "$3" "$4" "$5" "$6" "$(date '+%Y-%m-%d %H:%M:%S')" > "$f.tmp" && mv "$f.tmp" "$f"
}

# #90: two TVs set up from one folder. The run folder's record (what was turned off, the backup, the journals) is another TV's when both ids are known and differ; an
# address or a placeholder says nothing about which TV it is. Read-only on the TV, and nothing is asked when the folder has no id.
other_tv() {   # prints this TV's id when the record in the run folder is another TV's. 1: it is this TV's, or nobody can tell; 2: the folder has a real id and the TV did not answer (R-1790)
  local saved now
  saved=$(cat "${URTV_RUN_DIR:-optimize/run}/.tv" 2> /dev/null | tr -d '\r\n ' || true)
  [ -n "$saved" ] || return 1
  now=$("$PY" -I optimize/tv.py --id 2> /dev/null | tr -d '\r\n ' || true)
  [ "$now" != "$saved" ] || return 1
  local id
  for id in "$saved" ${now:+"$now"}; do
    ! [[ "$id" =~ ^[0-9]+(\.[0-9]+){3}(:[0-9]+)?$ || "$id" =~ ^[A-Za-z0-9.-]+:[0-9]+$ && "$id" != aid:* ]] || return 1
    ! "$PY" -I optimize/tv.py --is-placeholder "$id" 2> /dev/null || return 1
  done
  [ -n "$now" ] || return 2
  echo "$now"
}
# The record to undo from: the run folder's when it is this TV's (or nobody can tell), else the newest one set aside for this TV. 1: the folder is another TV's and this TV has none here. 2: the TV did not say which one it is: nothing is undone from a record that may be another TV's.
# Only a record that was not undone yet (.aside: run.sh sets it, a finished reset.sh takes it away). A folder with no id (another TV was reset since) says nothing: this TV's own is looked for first
own_record() {
  local now d mine="" free=""
  if [ -s "${URTV_RUN_DIR:-optimize/run}/.tv" ]; then now=$(other_tv) || { [ "$?" = 2 ] && return 2; return 0; }
  else
    free=1; compgen -G "${URTV_RUN_DIR:-optimize/run}-*/.aside" > /dev/null || return 0
    now=$("$PY" -I optimize/tv.py --id 2> /dev/null | tr -d '\r\n ' || true); [ -n "$now" ] || return 0
  fi
  for d in "${URTV_RUN_DIR:-optimize/run}"-*/; do   # their names end with the date: the last is the newest
    if [ -f "$d.aside" ] && [ "$(cat "$d.tv" 2> /dev/null | tr -d '\r\n ' || true)" = "$now" ]; then mine=${d%/}; fi
  done
  if [ -z "$mine" ]; then [ -n "$free" ]; return; fi
  export URTV_RUN_DIR=$mine
  echo "Note: this TV's own record is $mine, and that one is used."
}

jstate() {   # new state, if there is a journal
  local f; f=$(jfile); [ -f "$f" ] || return 0
  sed "s/^  \"state\": \".*\",/  \"state\": \"$1\",/" "$f" > "$f.tmp" && mv "$f.tmp" "$f"
}

jstep() {   # the step about to act (see «step» above); called before the step changes anything on the TV
  local f; f=$(jfile); [ -f "$f" ] || return 0
  sed "s/^  \"step\": \"[^\"]*\"/  \"step\": \"$1\"/" "$f" > "$f.tmp" && mv "$f.tmp" "$f"   # (a journal of an older version, or the app's, has no step: left as it is)
}

jsafety() {   # armed | unavailable: whether a safety switch could be kept running on the TV (some TVs end background jobs with the ADB session)
  local f; f=$(jfile); [ -f "$f" ] || return 0
  sed "s/^  \"safety_switch\": \".*\",/  \"safety_switch\": \"$1\",/" "$f" > "$f.tmp" && mv "$f.tmp" "$f"
}

# Put the home back as the journal says. $1 full: also the stock home's helpers (restore-home.sh); anything else: only what
# the switch itself changed. The setup wizard is only ever turned ON here, never off.
# The ONE check for «restored» (install.sh, restore.sh, restore-home.sh and below), after PKG was asked back: it is on, it holds Home, and Home really brings it to the front.
# Only then the safety switch goes off and the journal says so. 16: the TV answered, and it is not so; 1: the TV did not answer, or the time is up. Then the journal stays as it is and the
# switch stays armed. The limit is real time for everything: connecting, the commands, their retries (tv.py ends itself at URTV_UNTIL); a caller that set one shares it.
# R-1499: PKG ends and Android starts it again without end (a third process, or none again, nobody pressing anything): Home goes to the rescue app's own screen (turned on first where it is not)
# and PKG is ended, as the app does (RescueHome.hold). It stays on. The safety switch of this home switch goes off then: it would open PKG again. No rescue app, or another trouble: nothing
# 3: Home is with the rescue and the safety switch was told to stop; 0: anything else
jhold() {
  local pkg=$1 nonce=$2 homes="cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME" on="" i
  # R-1578: two processes are a suspicion only (Android may end a home that works once): then it is looked at as long again, and a third, or none again («-»), is the loop
  for i in 1 2; do
    on+=$("$PY" -I optimize/tv.py "echo PIDS; for i in 1 2 3 4 5 6 7 8 9 10 11 12; do pidof $pkg || echo -; sleep 0.4 2> /dev/null || sleep 1; done" 2> /dev/null | tr -d '\r')$'\n' || true
    case $(awk '/^[0-9 ]+$|^-$/ { if (b != "") { if ($0 != b) loop = 1 } else if ($0 != "-") { if (a == "") a = $0; else if ($0 != a) b = $0 } } END { print b == "" ? "one" : loop ? "loop" : "two" }' <<< "$on") in
      loop) break ;;
      two) [ "$i" = 1 ] || return 0 ;;
      *) return 0 ;;
    esac
  done
  on=""
  for i in 1 2; do
    on=$("$PY" -I optimize/tv.py "$homes" 2> /dev/null | tr -d '\r') || return 0
    if grep -qF "sa.urtv.rescue/" <<< "$on"; then break; fi
    [ "$i" = 1 ] || return 0
    "$PY" -I optimize/tv.py "am broadcast -n sa.urtv.rescue/sa.urtv.home.setup.RescueHomeReceiver --user 0 --include-stopped-packages -a sa.urtv.rescue.HOME_ON 2> /dev/null" > /dev/null || return 0
  done
  printf '%s\n' "cmd role add-role-holder --user 0 android.app.role.HOME sa.urtv.rescue" "cmd package set-home-activity --user 0 'sa.urtv.rescue/sa.urtv.home.setup.RescueHome'" \
    "am force-stop $pkg" "input keyevent KEYCODE_HOME" | "$PY" -I optimize/tv.py --batch > /dev/null || return 0
  "$PY" -I optimize/tv.py "cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN" 2> /dev/null | grep -F "sa.urtv.rescue/" > /dev/null || return 0
  [ -z "$nonce" ] || "$PY" -I optimize/tv.py "touch $TV_TMP/home_ok.$nonce" > /dev/null || return 0
  echo "!! $pkg crashes at its start and Android started it again without end. It was stopped, and the rescue app's own screen is the TV's home for now."
  [ -z "$nonce" ] || return 3
}

jback() {
  local pkg=$1 nonce o n was="" pid
  local -x URTV_UNTIL=${URTV_UNTIL:-$(($(date +%s) + 120))}
  [[ $pkg =~ ^[A-Za-z0-9_.]+$ ]] || return 16
  nonce=$(jget nonce)
  n=0
  while [ "$n" -lt 3 ]; do
    sleep 3
    o=$("$PY" -I optimize/tv.py "echo BACK_LIST; pm list packages -d; echo BACK_OFF; cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN; echo BACK_HOLDS; dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity'; echo BACK_PID; pidof $pkg; echo BACK_END" 2> /dev/null | tr -d '\r') || return 1
    grep -qx BACK_END <<< "$o" || return 1
    if ! grep -qxF "package:$pkg" <<< "$o" && sed '1,/^BACK_OFF$/d; /^BACK_HOLDS$/,$d' <<< "$o" | grep -F "$pkg/" > /dev/null && sed '1,/^BACK_HOLDS$/d' <<< "$o" | grep -F " $pkg/" > /dev/null; then
      # R-1495: seen again a moment later and in the same process: a home that ends and is started again without end stands in front at every look
      pid=$(sed '1,/^BACK_PID$/d; /^BACK_END$/,$d' <<< "$o")
      [ "$was" = "seen $pid" ] || { [ -z "$was" ] || n=$((n + 1)); was="seen $pid"; continue; }
      [ -z "$nonce" ] || "$PY" -I optimize/tv.py "touch $TV_TMP/home_ok.$nonce" > /dev/null || return 1
      jstate restored
      return 0
    fi
    was=""; n=$((n + 1))
    "$PY" -I optimize/tv.py "input keyevent KEYCODE_HOME" > /dev/null || return 1
  done
  jheld=0
  jhold "$pkg" "$nonce" || jheld=$?
  if [ "$jheld" = 3 ]; then echo "!! Nothing is written as restored. The safety switch of the last home switch was told to stop: it would open $pkg again."
  else echo "!! The TV answers, but $pkg is not its home on the screen: nothing is written as restored, and a safety switch that is armed on the TV stays so."; fi
  return 16
}

jholder() { local h; h=$(jget role_holder_before); { [ -n "$h" ] && [ "$h" != sa.urtv.home ]; } || h=$(jget stock); echo "${h%%/*}"; }   # who gets Home back

jrestore() {
  local stock pkg holder cmds=() l
  local -x URTV_UNTIL=${URTV_UNTIL:-$(($(date +%s) + 180))}
  stock=$(jget stock); holder=$(jholder); pkg=${stock%%/*}
  [ -n "$stock" ] || { echo "!! The journal $(jfile) has no stock home in it: use optimize/restore.sh"; return 1; }
  cmds=("pm enable $pkg" "pm enable com.google.android.tungsten.setupwraith")
  if [ "${1:-}" = full ]; then
    while read -r l; do cmds+=("pm enable $l"); done < <(grep -vE '^[[:space:]]*(#|$)' optimize/lists/home-replaced.txt | awk '{print $1}')
  fi
  [ "$holder" = "$pkg" ] || cmds+=("pm enable $holder")   # another launcher that was home before
  cmds+=("cmd role add-role-holder --user 0 android.app.role.HOME $holder")
  [ "$holder" != "$pkg" ] || cmds+=("cmd package set-home-activity --user 0 $stock")
  cmds+=("input keyevent KEYCODE_HOME")
  printf '%s\n' "${cmds[@]}" | "$PY" -I optimize/tv.py --batch > /dev/null || return 1
  jback "$holder"
}

# At the start of install.sh and run.sh: a switch that was cut off (the TV or this computer restarted in the middle) is undone
# from the journal, but only when Home is not ours and the switch never confirmed itself.
jrecover() {
  local st res
  st=$(jget state)
  case "$st" in switching) ;; *) return 0 ;; esac
  res=$("$PY" -I optimize/tv.py "cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN" 2> /dev/null) \
    || { echo "(An earlier home switch was cut off, but the TV did not answer: it is checked on the next run.)"; return 0; }
  if grep -q sa.urtv.home <<< "$res"; then return 0; fi   # ours is home: the install goes on and checks it
  if "$PY" -I optimize/tv.py "[ -f $TV_TMP/home_ok.$(jget nonce) ] && echo MARKER" 2> /dev/null | grep MARKER > /dev/null; then
    jback "$(jholder)" || true; return 0   # it had confirmed itself, and Home went elsewhere since: only looked at, nothing is moved
  fi
  echo "An earlier home switch was cut off (the TV or this computer restarted) and Home is not ours: putting the home back from optimize/run/home-switch.json."
  if jrestore; then echo "Stock home restored. The home switch starts again if it is a step of this run."
  else echo "!! Could not restore the home from the journal (the TV did not answer, or its home did not come). Run optimize/restore-home.sh when it is on and on Wi-Fi."; return 1; fi
}
