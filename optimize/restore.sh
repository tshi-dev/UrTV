#!/usr/bin/env bash
# Undo everything: re-enable every package in the given debloat lists, bring back the stock launcher, Google
# TV's setup app and the stock home's helpers (lists/home-replaced.txt), and make the stock launcher home again.
# Usage: optimize/restore.sh [debloat list ...]        (no list: only the home screen)
#   STOCK_LAUNCHER=com.google.android.tvlauncher/.MainActivity optimize/restore.sh list.txt   (older Android TV)
set -euo pipefail
cd "$(dirname "$0")/.."
PY="${PY:-optimize/venv/bin/python}"
. optimize/home-journal.sh
own=0; own_record || own=$?
if [ "$own" = 2 ]; then   # R-1790
  echo "!! restore: the TV did not say which TV it is, so nothing was changed. Check that it is on, then run optimize/restore.sh again."
  echo "   To bring only its own home back, without the record: URTV_RUN_DIR=optimize/run-none optimize/restore.sh"
  exit 1
elif [ "$own" != 0 ]; then   # #90: the home still comes back; another TV's record says nothing about this one
  echo "Note: ${URTV_RUN_DIR:-optimize/run} is the record of another TV and is not used; there is none of this TV on this computer."
  export URTV_RUN_DIR=optimize/run-none
fi
# The stock home that is really on this TV: the one asked for, else the one the home switch journal recorded (found when the switch was made,
# from a good package list), else a known launcher found in the package list now. A package that is not installed is never named.
STOCK_LAUNCHER="${STOCK_LAUNCHER:-$(jget stock)}"
if [ -z "$STOCK_LAUNCHER" ]; then
  pkglist=$("$PY" -I optimize/tv.py "pm list packages" 2> /dev/null | tr -d '\r') || pkglist=""
  if ! grep -qx "package:android" <<< "$pkglist"; then   # the answer must hold the android package itself, else it is «the TV did not say»
    echo "!! restore: could not read the TV's package list, so its own home could not be found: the home was not touched and the safety switch (if any) was left armed. Run the same command again."
  elif grep -qx "package:com.google.android.apps.tv.launcherx" <<< "$pkglist"; then STOCK_LAUNCHER=com.google.android.apps.tv.launcherx/.home.HomeActivity
  elif grep -qx "package:com.google.android.tvlauncher" <<< "$pkglist"; then STOCK_LAUNCHER=com.google.android.tvlauncher/.MainActivity
  else   # R-1444: removed for the user with a computer, and still in the system image; only where no home of the TV's own answers
    image=$("$PY" -I optimize/tv.py "pm list packages -s -u" 2> /dev/null | tr -d '\r') || image=""
    others=$("$PY" -I optimize/tv.py "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME" 2> /dev/null | tr -d '\r' \
      | { grep -oE '[A-Za-z0-9_.]+/[A-Za-z0-9_.$]+' || true; } | { grep -vE '^(sa\.urtv\.|sa\.yourtv\.|com\.abdullah\.|com\.google\.android\.tungsten\.setupwraith/|com\.android\.settings/|com\.android\.tv\.settings/)' || true; }) || others="?"
    if [ -z "$others" ] && grep -qx "package:com.google.android.apps.tv.launcherx" <<< "$image"; then STOCK_LAUNCHER=com.google.android.apps.tv.launcherx/.home.HomeActivity
    elif [ -z "$others" ] && grep -qx "package:com.google.android.tvlauncher" <<< "$image"; then STOCK_LAUNCHER=com.google.android.tvlauncher/.MainActivity; fi
  fi
fi
# R-1444: Google's home, removed for the user (not only turned off): is it away? A TV that did not say its packages: no
away=no
case "${STOCK_LAUNCHER%%/*}" in com.google.android.apps.tv.launcherx|com.google.android.tvlauncher)
  [ -n "${pkglist:-}" ] || pkglist=$("$PY" -I optimize/tv.py "pm list packages" 2> /dev/null | tr -d '\r') || pkglist=""
  if grep -qx "package:android" <<< "$pkglist" && ! grep -qxF "package:${STOCK_LAUNCHER%%/*}" <<< "$pkglist"; then away=yes; fi ;;
esac
RUN="${URTV_RUN_DIR:-optimize/run}"
LEDGER="$RUN/disabled-by-us.txt"
problems=""
RESULT=""
# A list's packages, one per line, in $RESULT (no subshell: a file that cannot be read is added to $problems, said at the end). No match (an
# empty file, only comments) is a valid empty set; only a read error is a problem. The home recovery below never depends on any of this.
words_of() {   # file -> its first words, comments and blank lines dropped
  local txt; RESULT=""
  txt=$(cat "$1" 2> /dev/null) || { problems="$problems $1"; return 0; }
  RESULT=$({ grep -vE '^[[:space:]]*(#|$)' <<< "$txt" || true; } | awk '{print $1}')
}
ledger_pkgs() {   # the ledger's package names (anything else on a line is dropped)
  local txt; RESULT=""
  txt=$(cat "$1" 2> /dev/null) || { problems="$problems $1"; return 0; }
  RESULT=$({ grep -E '^[A-Za-z0-9_.]+$' <<< "$txt" || true; } | sort -u)
}
minus() {   # $1 without the lines of $2 (awk, not grep -f: an empty pattern file matches everything on some greps)
  awk 'NR==FNR { if ($0 != "") s[$0] = 1; next } !($0 in s)' <(printf '%s\n' "$2") <(printf '%s\n' "$1")
}
legacy=""
for LIST in "$@"; do words_of "$LIST"; legacy="$legacy"$'\n'"$RESULT"; done
words_of optimize/lists/home-replaced.txt; home_helpers=$RESULT
# What the TV had off before UrTV, from a real backup (a saved package list of 20 or more): those stay off.
backup="$RUN/backup.txt"; backup_ok=no; before_off=""
if [ -r "$backup" ] && [ "$(grep -c '^package:' "$backup" || true)" -ge 20 ]; then
  backup_ok=yes
  before_off=$(awk '/^== disabled packages/{s=1; next} /^== /{s=0} s' "$backup" | tr -d '\r' | sed -n 's/^package://p')
fi
# What to turn back on. The ledger lists what our disable runs turned off (installed, and not already off before them). An install from before
# the ledger turned its first packages off without it, and a later run then found them already off: so with a real backup the lists count too,
# minus what the TV had off before UrTV. With no ledger: the same lists, and with no backup either every package of them, and it says so.
# The stock home's helpers (lists/home-replaced.txt) are part of the home recovery and always come.
enable=""
if [ -e "$LEDGER" ]; then
  ledger_pkgs "$LEDGER"; enable=$RESULT
  if [ "$backup_ok" = yes ] && [ "$#" -gt 0 ]; then enable="$enable"$'\n'"$(minus "$legacy" "$before_off")"; fi
elif [ "$#" -gt 0 ]; then
  if [ "$backup_ok" = yes ]; then enable=$(minus "$legacy" "$before_off")
  else
    enable=$legacy
    echo "Note: there is no record of what our setup turned off and no backup of what the TV had off before it, so every package of the lists is turned on (including any the TV itself had off)."
  fi
fi
# 1. the home recovery first: it never waits for, or depends on, the package part
{
  { printf '%s\n' "$home_helpers" | { grep -E '^[A-Za-z0-9_.]+$' || true; } | sort -u | awk '{print "pm enable " $1}'; } || true
  echo "pm enable com.google.android.tungsten.setupwraith"
  if [ -n "$STOCK_LAUNCHER" ]; then
    [ "$away" = no ] || echo "cmd package install-existing --user 0 ${STOCK_LAUNCHER%%/*}"   # Android puts it back from its system image
    echo "pm enable ${STOCK_LAUNCHER%%/*}"
  fi
} | "$PY" -I optimize/tv.py --batch
# R-1384: is it here and on? Asked before anything is moved: while it is not, Home, the rescue's own screen and an armed safety switch stay exactly as they are
stands=""
if [ -n "$STOCK_LAUNCHER" ]; then
  stands=unknown
  have=$("$PY" -I optimize/tv.py "pm list packages" 2> /dev/null | tr -d '\r') || have=""
  if grep -qx "package:android" <<< "$have"; then
    if ! grep -qxF "package:${STOCK_LAUNCHER%%/*}" <<< "$have"; then stands=no
    elif offs=$("$PY" -I optimize/tv.py "pm list packages -d" 2> /dev/null | tr -d '\r'); then
      if grep -qxF "package:${STOCK_LAUNCHER%%/*}" <<< "$offs"; then stands=no; else stands=yes; fi
    fi
  fi
fi
{
  if [ "$stands" = yes ]; then
    echo "cmd role add-role-holder --user 0 android.app.role.HOME ${STOCK_LAUNCHER%%/*}"
    echo "cmd package set-home-activity --user 0 $STOCK_LAUNCHER"
    # Google TV's home can come back without its notification access (seen on other TVs); give it back
    [ "${STOCK_LAUNCHER%%/*}" != com.google.android.apps.tv.launcherx ] || echo "cmd notification allow_listener com.google.android.apps.tv.launcherx/.coreservices.notificationlistener.TvNotificationListenerService"
  fi
  # 2. then the packages
  { printf '%s\n' "$enable" | { grep -E '^[A-Za-z0-9_.]+$' || true; } | sort -u | awk '{print "pm enable " $1}'; } || true
  case "$stands" in no|unknown) ;; *) echo "input keyevent KEYCODE_HOME" ;; esac
} | "$PY" -I optimize/tv.py --batch
back=0
if [ "$stands" = yes ]; then
  jback "${STOCK_LAUNCHER%%/*}" || back=$?   # «restored» only when it was read back: on, holds Home, on the screen. (It stops the safety switch of the last home switch itself)
  # only now the nets go: an old safety switch, and the rescue's own screen (4.4 R7, RescueHome.DISARM)
  if [ "$back" = 0 ]; then
    printf '%s\n' "touch /data/local/tmp/home_ok" "am broadcast -n sa.urtv.rescue/sa.urtv.home.setup.RescueHomeReceiver --user 0 --include-stopped-packages -a sa.urtv.rescue.HOME_OFF 2> /dev/null" | "$PY" -I optimize/tv.py --batch || true
    # R-1496: read back. The rescue's screen still answers Home, or the TV did not list its homes: said, never taken for done
    homes=$("$PY" -I optimize/tv.py "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME" 2> /dev/null | tr -d '\r') || homes=""
    if grep -qxF "package:sa.urtv.rescue" <<< "$have" && { ! grep -qF "${STOCK_LAUNCHER%%/*}/" <<< "$homes" || grep -qF "sa.urtv.rescue/" <<< "$homes"; }; then
      echo "Note: the TV's own home is back, but it was not confirmed that the rescue app's own screen is off. If the TV asks which home to open, choose its own. Run optimize/restore.sh again."
    fi
  fi
fi
optimize/settle.sh mark 2> /dev/null || true
[ -n "$STOCK_LAUNCHER" ] || echo "!! restore: could not tell which app is this TV's own home, so no home was set: press Home on the remote; if nothing opens, tell the person to use the TV's own settings (Apps, Default apps, Home app)."
if [ "$stands" = no ] || [ "$stands" = unknown ]; then
  echo "!! restore: $([ "$stands" = no ] && echo "the TV did not bring its own home (${STOCK_LAUNCHER%%/*}) back: it is not installed, or it stays turned off" || echo "the TV did not say whether its own home is installed and turned on"). So nothing was moved: Home, the rescue app's own screen and the safety switch (if any) are as they were. Do not remove UrTV or the rescue app. Run optimize/restore.sh again."
fi
if [ -n "$problems" ]; then
  echo "!! restore: $([ "$stands" = yes ] && [ "$back" = 0 ] && echo "the home was put back, but these" || echo "these") files could not be read, so their packages were NOT turned on:$problems. Fix the file (or its permissions) and run optimize/restore.sh again."
  exit 1
fi
case "$stands" in no|unknown) exit 1 ;; esac
if [ "$back" != 0 ]; then
  echo "!! restore: the commands were sent, but $([ "$back" = 16 ] && echo "the TV's own home did not come to the front: turn the screen on and press Home on the remote" || echo "the TV stopped answering: check it is on and on Wi-Fi"), then run optimize/restore.sh again. Until then the rescue app's own screen $([ "${jheld:-0}" = 3 ] && echo "stays" || echo "and the safety switch (if any) stay")."
  exit 1
fi
[ -n "$STOCK_LAUNCHER" ] || exit 1   # R-1583: said above; nothing was given Home, so it is not «restored»
echo "Restored. Press Home on the remote."
