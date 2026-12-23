#!/usr/bin/env bash
# Disable every package in a debloat list (one pm call per shell command; chained pm calls can stop early).
# Packages are disabled for user 0, never uninstalled. Undo with optimize/restore.sh <same list>.
# Refuses anything in optimize/lists/keep.txt, Android's own core (optimize/lists/core.txt) and the TV's inputs and keyboards
# (optimize/lists/inputs.txt), with no override. And asks the TV itself, in one round trip, which of the packages drive its HDMI, AV or tuner
# inputs or are a keyboard (TV_INPUT_HARDWARE asked for, a TvInputService or an input method served: Clean Your TV's input-driver guard,
# github.com/Gathin23/cleanyourtv, MIT): those stay on, and so does one whose answer cannot be read (fail closed).
# 4.4: on a TV whose firmware is not on optimize/lists/tested-tvs.txt nothing is turned off (what an older run turned off by mistake still comes back).
# URTV_TV_TESTED=1 says this TV is a tested one: for the tests and for the maintainer trying a firmware, never for a person's TV.
# Usage: optimize/disable.sh optimize/lists/tcl-safe.txt
set -euo pipefail
cd "$(dirname "$0")/.."
LIST="${1:?usage: optimize/disable.sh <debloat list>}"
PY="${PY:-optimize/venv/bin/python}"
KEEP=optimize/lists/keep.txt
pkgs=$(grep -vE '^[[:space:]]*(#|$)' "$LIST" | awk '{print $1}')
blocked=$(printf '%s\n' "$pkgs" | grep -Fxf <(grep -vE '^[[:space:]]*(#|$)' "$KEEP" | awk '{print $1}') || true)
if [ -n "$blocked" ]; then
  echo "Refusing: these are in $KEEP (features people use, or the TV needs them):"
  printf '%s\n' "$blocked" | sed 's/^/  /'
  exit 1
fi
core=$(printf '%s\n' "$pkgs" | grep -Ef <(grep -vE '^[[:space:]]*(#|$)' optimize/lists/core.txt | sed 's/.*/^(&)$/') || true)
if [ -n "$core" ]; then
  echo "Refusing: these are Android's own core, and a TV may not start again without them (optimize/lists/core.txt):"
  printf '%s\n' "$core" | sed 's/^/  /'
  exit 1
fi
inputs=$(printf '%s\n' "$pkgs" | grep -Ef <(grep -vE '^[[:space:]]*(#|$)' optimize/lists/inputs.txt | awk '{print $1}' | sed 's/.*/^(&)$/') || true)
if [ -n "$inputs" ]; then
  echo "Refusing: these are the TV's inputs (HDMI, AV, sources, the tuner) or a keyboard; disabled, a port can stay black for good (optimize/lists/inputs.txt):"
  printf '%s\n' "$inputs" | sed 's/^/  /'
  exit 1
fi
# what the person asked to keep on (optimize/keep.sh restore) stays on, also on a later `run.sh again`
keptpkgs=$("$PY" -I optimize/offlist.py kept) || exit 1   # an unreadable kept.txt is not «nothing kept»: it stops here, with its own !! line
if [ -n "$keptpkgs" ]; then
  skipped=$(printf '%s\n' "$pkgs" | grep -Fxf <(printf '%s\n' "$keptpkgs") || true)
  [ -z "$skipped" ] || echo "Left on, as the person asked: $(paste -sd' ' - <<< "$skipped")" >&2
  pkgs=$(printf '%s\n' "$pkgs" | grep -Fxvf <(printf '%s\n' "$keptpkgs") || true)
fi
[ -n "$pkgs" ] || exit 0
# Which packages are ours to put back: installed on the TV, not already off before this run (a maker's own «disabled» package must not be turned
# ON by a restore, and a package that is not on the TV, or was removed for the user, is not ours at all). Each list is read with an end marker:
# an empty answer is «the TV did not say», not «none».
tvlist() {   # command -> package names, one per line; fails when the end marker is missing
  local raw; raw=$("$PY" -I optimize/tv.py "$1; echo END_OF_LIST" 2> /dev/null | tr -d '\r') || return 1
  [ "$(tail -n 1 <<< "$raw")" = END_OF_LIST ] || return 1
  sed -n 's/^package://p' <<< "$raw"
}
# F142: turns these packages (one per line) on and takes out of the ledger only the ones the TV no longer lists as off: one it refused, or a TV
# that did not answer, stays in the ledger, so a restore still knows it (SetupEngine.healKept does the same on the TV).
turn_back_on() {   # names, the words to say
  local off on
  printf '%s\n' "$1" | awk '{print "pm enable --user 0 " $1}' | "$PY" -I optimize/tv.py --batch
  off=$(tvlist "pm list packages -d") || { echo "The TV did not say what is off now, so the list of what we turned off stays as it is: $(paste -sd' ' - <<< "$1")" >&2; return 0; }
  on=$(printf '%s\n' "$1" | awk 'NR==FNR { if ($0 != "") s[$0] = 1; next } !($0 in s)' <(printf '%s\n' "$off") -)
  [ -n "$on" ] || return 0
  echo "$2: $(paste -sd' ' - <<< "$on")" >&2
  grep -Fxv -f <(printf '%s\n' "$on") "$LEDGER" > "$LEDGER.tmp" || true
  mv "$LEDGER.tmp" "$LEDGER"
}
RUN="${URTV_RUN_DIR:-optimize/run}"
mkdir -p "$RUN"
LEDGER="$RUN/disabled-by-us.txt"
known=yes
installed=$(tvlist "pm list packages") || known=no
was_off=$(tvlist "pm list packages -d") || known=no
intended=""
if [ "$known" = yes ] && grep -qx android <<< "$installed"; then
  intended=$(printf '%s\n' "$pkgs" | awk 'NR==FNR { s[$0] = 1; next } ($0 in s)' <(printf '%s\n' "$installed") - \
    | awk 'NR==FNR { if ($0 != "") s[$0] = 1; next } !($0 in s)' <(printf '%s\n' "$was_off") -)   # (awk, not grep -f: an empty pattern file matches everything on some greps)
else
  # without these two lists a restore could not be exact (a package the TV itself had off would be turned ON): nothing is turned off, and it can be run again
  echo "!! disable.sh: the TV did not say which packages it has or which were already off, so NOTHING was turned off (a restore could not be exact). Run the same command again." >&2
  exit 1
fi
# 4.4 (report row 765, R-362): an app an earlier run turned off (the ledger) that keep.txt names now (com.tcl.partnercustomizer: a TCL OTT box on Android 8 lost its
# remote; 4.4: the accounts, sign-in, sync and Assistant apps, SetupEngine.HEAL) is turned back on and leaves the ledger; only what the ledger holds and the TV says is off now, never what the maker had off
if [ -s "$LEDGER" ]; then
  healed=$(grep -E '^[A-Za-z0-9_.]+$' "$LEDGER" | grep -Fx -f <(grep -vE '^[[:space:]]*(#|$)' "$KEEP" | awk '{print $1}') | grep -Fx -e com.tcl.partnercustomizer -e com.google.android.partnersetup -e com.google.android.syncadapters.calendar -e com.google.android.syncadapters.contacts -e com.google.android.sss.authbridge -e com.google.android.backuptransport -e com.tcl.usercenter -e com.tcl.assistant -e com.google.android.tvrecommendations -e com.google.android.apps.tv.dreamx -e com.mitv.overseaservice -e com.xiaomi.tvqs.overseas.y24 -e com.xiaomi.mitv.smartpanel -e com.tianci.user -e com.tianci.ipc -e com.sony.dtv.sensingfusionservice -e com.sony.dtv.customersupport -e com.mediatek.backgrounddetection | grep -Fx -f <(printf '%s\n' "$was_off" | grep . || echo '#none#') || true)
  if [ -n "$healed" ]; then
    turn_back_on "$healed" "Turned back on, they are on the never-turn-off list now"
  fi
fi
# 4.3.8 (reports 858, 859: «the Wi-Fi turns itself off», «Play Store says there is no Wi-Fi though the Wi-Fi works»): a package of the connectivity path
# (core.txt: Wi-Fi, connectivity, captive portal, network recommendation and scoring, carrier config; SetupEngine.healed does the same on the TV) that a setup before
# 4.3.7 turned off is turned back on and leaves the ledger. Only what the ledger holds and the TV says is off now.
if [ -s "$LEDGER" ]; then
  netback=$(grep -E '^[A-Za-z0-9_.]+$' "$LEDGER" | grep -E '^(.*(wifi|connectivity|captiveportal|networkrecommendation|networkscor|carrierconfig).*|com\.mediatek\.network)$' | grep -Fx -f <(printf '%s\n' "$was_off" | grep . || echo '#none#') || true)
  if [ -n "$netback" ]; then
    turn_back_on "$netback" "Turned back on, they are the Wi-Fi and connectivity path (never turned off now)"
  fi
fi
# 4.4: only on a tested firmware (tested-tvs.txt; the same rule as HomeKeep.tested on the TV)
if [ "${URTV_TV_TESTED:-}" != 1 ]; then
  IFS='|' read -r tdev tsdk tbuild _ <<< "$("$PY" -I optimize/tv.py "getprop ro.product.device; echo '|'; getprop ro.build.version.sdk; echo '|'; getprop ro.build.id; echo '|'" 2> /dev/null | tr -d '\r\n')|" || true
  tested=no
  while IFS='@' read -r edev esdk ebuild; do
    if [ -n "$edev" ] && [ -n "$ebuild" ] && [ "$edev" = "$tdev" ] && [ "$esdk" = "$tsdk" ] && [[ "$tbuild" == "$ebuild"* ]]; then tested=yes; fi
  done < <(grep -vE '^[[:space:]]*(#|$)' optimize/lists/tested-tvs.txt | awk '{print $1}')
  if [ "$tested" = no ]; then
    echo "Nothing turned off: this TV's firmware is not on optimize/lists/tested-tvs.txt, and some of these apps drive the remote or the inputs on other TVs (ما أوقفنا أي تطبيق في هذا التلفزيون: ما جرّبنا نظامه بعد)." >&2
    printf '%s\n' "$pkgs" > "$RUN/inputs-left.txt"   # community.sh: none of them was applied
    exit 0
  fi
fi
# 4.3.3: whatever a list says, an app that answers Home on this TV (its stock home, the setup wizard, a maker's home) stays on: with it off some
# TVs cannot start (a blank screen and a restart loop; couch-tv's TROUBLESHOOTING.md, github.com/Seagey/couch-tv, MIT). keep.txt names the Google
# ones; this asks the TV for the rest. Ours (sa.urtv.*) is never in a list. If the TV does not say, keep.txt and core.txt still hold.
if [ -n "$intended" ]; then
  homes=$("$PY" -I optimize/tv.py "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME 2> /dev/null" 2> /dev/null | tr -d '\r' \
          | sed 's/^[[:space:]]*//' | sed -n -E 's#^([A-Za-z0-9_.]+)/[A-Za-z0-9_.$]+$#\1#p' | grep -v '^sa\.urtv\.' | sort -u || true)
  homeheld=$(printf '%s\n' "$intended" | grep -Fx -f <(printf '%s\n' "$homes" | grep . || echo '#none#') || true)
  if [ -n "$homeheld" ]; then
    echo "Left on, the TV starts with them (they answer Home): $(paste -sd' ' - <<< "$homeheld")" >&2
    pkgs=$(printf '%s\n' "$pkgs" | awk 'NR==FNR { if ($0 != "") s[$0] = 1; next } !($0 in s)' <(printf '%s\n' "$homeheld") -)
    intended=$(printf '%s\n' "$intended" | awk 'NR==FNR { if ($0 != "") s[$0] = 1; next } !($0 in s)' <(printf '%s\n' "$homeheld") -)
    [ -n "$pkgs" ] || exit 0
  fi
fi
# The TV's own answer: a package that asks for TV_INPUT_HARDWARE (its own «requested permissions» block, not a shared user's), or serves
# android.media.tv.TvInputService or an input method, stays on whatever its name. From Android 6 (SDK 23) a readable dump with no permission block
# asks for nothing, so it passes; an older one, or a dump that cannot be read, stays on (NOCHK). «hung system process» is Android's watchdog
# switching every dump off: nothing is turned off then, and a restart clears it. The same command is sent by the setup on the TV
# (InputGuard.java; tests/input_guard_test.py keeps them equal).
GUARD='s=$(getprop ro.build.version.sdk); for p in @PKGS@; do d=$(dumpsys package $p 2>/dev/null); case "$d" in *"hung system process"*) echo "HUNG $p";; *"requested permissions:"*) printf "%s\n" "$d" | sed -n -E "/requested permissions:/,/(install|runtime) permissions:|User [0-9]+:/p" | grep -q TV_INPUT_HARDWARE && echo "INPUT $p";; *"grantedPermissions:"*) printf "%s\n" "$d" | sed -n -E "/grantedPermissions:/,/(install|runtime) permissions:|User [0-9]+:/p" | grep -q TV_INPUT_HARDWARE && echo "INPUT $p";; *"Package [$p]"*) [ "${s:-0}" -ge 23 ] 2>/dev/null || echo "NOCHK $p";; *"Unable to find"*) ;; *) echo "NOCHK $p";; esac; printf "%s\n" "$d" | grep -qE "android\.media\.tv\.TvInputService|android\.view\.InputMethod" && echo "INPUT $p"; done; echo END_OF_LIST'
rm -f "$RUN/inputs-left.txt"   # what the guard left on in this run (community.sh does not count them as applied)
# 4.4: what opens the TV's Settings, its channels (Live TV) or the setup of its inputs stays on, whatever a list says: the TV is asked which apps
# answer android.settings.SETTINGS, the VIEW intent of a TV channel or input (content://android.media.tv/...) and android.media.tv.action.SETUP_INPUTS.
# A vendor's Settings or Live TV app taken off leaves no way back to the inputs or the network (the handler guard of Clean Your TV, tools/disable.sh,
# github.com/Gathin23/cleanyourtv, MIT; it names a Sony that lost its inputs and one that lost its Settings). Fail closed: a TV that does not answer
# (no end marker, or not even its Home apps: the «== home» part only proves the question was answered) gets NOTHING turned off. Android 6 and older
# have no `cmd package`, so there nothing from a list is turned off, with a note, not a stop (the rest of the setup goes on). The same command is sent by the setup on the TV (InputGuard.HANDLERS; tests/input_guard_test.py).
HANDLERS='echo "== sdk $(getprop ro.build.version.sdk)"; echo "== settings"; cmd package query-activities --brief -a android.settings.SETTINGS 2>/dev/null; echo "== tv"; for d in content://android.media.tv/channel/1 content://android.media.tv/passthrough/1; do cmd package query-activities --brief -a android.intent.action.VIEW -d $d 2>/dev/null; done; cmd package query-activities --brief -a android.intent.action.VIEW -d content://android.media.tv/channel/1 -t vnd.android.cursor.item/channel 2>/dev/null; cmd package query-activities --brief -a android.media.tv.action.SETUP_INPUTS 2>/dev/null; cmd package query-activities --brief -a com.android.tv.action.VIEW_INPUTS 2>/dev/null; cmd package query-receivers --brief -a android.intent.action.GLOBAL_BUTTON 2>/dev/null; echo "== home"; cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME 2>/dev/null; echo END_OF_LIST'
if [ -n "$intended" ]; then
  raw=$("$PY" -I optimize/tv.py "$HANDLERS" 2> /dev/null | tr -d '\r') || raw=""
  sdk=$(sed -n -E 's/^== sdk ([0-9]+)$/\1/p' <<< "$raw" | sed -n 1p)
  if [ -n "$sdk" ] && [ "$sdk" -lt 24 ]; then
    echo "Nothing turned off from this list: Android 6 and older cannot say which apps open the TV's Settings and channels (على أندرويد 6 وأقدم ما يقدر التلفزيون يقول أي التطبيقات تفتح إعداداته وقنواته، فما أوقفنا شيئاً من هذه القائمة)." >&2
    printf '%s\n' "$intended" > "$RUN/inputs-left.txt"   # community.sh: none of them was applied
    exit 0
  fi
  pick() { sed -n "/^== $1\$/,/^== /p" <<< "$raw" | sed 's/^[[:space:]]*//' | sed -n -E 's#^([A-Za-z0-9_.]+)/[A-Za-z0-9_.$]+$#\1#p'; }
  settings=$(pick settings); tvapps=$(pick tv); homeapps=$(pick home)
  if ! grep -qx END_OF_LIST <<< "$raw" || [ -z "$settings$homeapps" ]; then
    echo "!! disable.sh: the TV did not say which apps open its Settings and its channels, so NOTHING was turned off. Run the same command again." >&2
    exit 1
  fi
  handlers=$(printf '%s\n%s\n' "$settings" "$tvapps" | grep -v '^sa\.urtv\.' | grep . | sort -u || true)
  hheld=$(printf '%s\n' "$intended" | grep -Fx -f <(printf '%s\n' "$handlers" | grep . || echo '#none#') || true)
  if [ -n "$hheld" ]; then
    echo "Left on, the TV opens its Settings, channels or inputs with them: $(paste -sd' ' - <<< "$hheld")" >&2
    printf '%s\n' "$hheld" > "$RUN/inputs-left.txt"
    pkgs=$(printf '%s\n' "$pkgs" | awk 'NR==FNR { if ($0 != "") s[$0] = 1; next } !($0 in s)' <(printf '%s\n' "$hheld") -)
    intended=$(printf '%s\n' "$intended" | awk 'NR==FNR { if ($0 != "") s[$0] = 1; next } !($0 in s)' <(printf '%s\n' "$hheld") -)
    [ -n "$pkgs" ] || exit 0
  fi
fi
if [ -n "$intended" ]; then
  raw=$("$PY" -I optimize/tv.py "${GUARD/@PKGS@/$(paste -sd' ' - <<< "$intended")}" 2> /dev/null | tr -d '\r') || raw=""
  if ! grep -qx END_OF_LIST <<< "$raw"; then
    echo "!! disable.sh: the TV did not say which of these packages drive its HDMI inputs or keyboard, so NOTHING was turned off. Run the same command again." >&2
    exit 1
  fi
  if grep -q '^HUNG ' <<< "$raw"; then
    echo "!! disable.sh: the TV answers «Service dumps disabled due to hung system process», so it cannot say which packages drive its HDMI inputs; NOTHING was turned off. Restart the TV (optimize/venv/bin/python -I optimize/tv.py --reboot), then run the same command again." >&2
    exit 1
  fi
  held=$(sed -n -E 's/^INPUT ([A-Za-z0-9_.]+)$/\1/p' <<< "$raw" | sort -u)
  unread=$(sed -n -E 's/^NOCHK ([A-Za-z0-9_.]+)$/\1/p' <<< "$raw" | sort -u)
  [ -z "$held" ] || echo "Left on, the TV says they drive its HDMI/AV/tuner inputs or are a keyboard: $(paste -sd' ' - <<< "$held")" >&2
  [ -z "$unread" ] || echo "Left on, the TV's answer about them cannot be read (an input driver must not be guessed): $(paste -sd' ' - <<< "$unread")" >&2
  if [ -n "$held$unread" ]; then
    out=$(printf '%s\n%s\n' "$held" "$unread")
    { cat "$RUN/inputs-left.txt" 2> /dev/null; printf '%s\n' "$out"; } | grep -E '^[A-Za-z0-9_.]+$' | sort -u > "$RUN/inputs-left.tmp" && mv "$RUN/inputs-left.tmp" "$RUN/inputs-left.txt" || true
    pkgs=$(printf '%s\n' "$pkgs" | awk 'NR==FNR { if ($0 != "") s[$0] = 1; next } !($0 in s)' <(printf '%s\n' "$out") -)
    intended=$(printf '%s\n' "$intended" | awk 'NR==FNR { if ($0 != "") s[$0] = 1; next } !($0 in s)' <(printf '%s\n' "$out") -)
    [ -n "$pkgs" ] || exit 0
  fi
fi
prev=""; [ ! -f "$LEDGER" ] || prev=$(cat "$LEDGER")
# 4.4 (reports, cause 10): never a package that was already off when the TV came to us (backup.txt's «disabled packages», taken once before any change)
before_off=""; [ ! -f "$RUN/backup.txt" ] || before_off=$(sed -n '/^== disabled packages/,/^== /s/^package://p' "$RUN/backup.txt" | tr -d '\r')
remember() { { printf '%s\n' "$prev"; printf '%s\n' "$1"; } | { grep -E '^[A-Za-z0-9_.]+$' || true; } | awk 'NR==FNR { if ($0 != "") s[$0] = 1; next } !($0 in s)' <(printf '%s\n' "$before_off") - | sort -u > "$LEDGER.tmp" && mv "$LEDGER.tmp" "$LEDGER"; }
remember "$intended"   # written BEFORE the batch: a batch that dies half way is still undone by the restore
printf '%s\n' "$pkgs" | awk '{print "pm disable-user --user 0 " $1}' | "$PY" -I optimize/tv.py --batch
# confirmed by what the TV says is off now (read from the package manager, which is up to date at once)
if now_off=$(tvlist "pm list packages -d"); then
  remember "$(printf '%s\n' "$intended" | awk 'NR==FNR { s[$0] = 1; next } ($0 in s)' <(printf '%s\n' "$now_off") -)"
fi
optimize/settle.sh mark 2> /dev/null || true
