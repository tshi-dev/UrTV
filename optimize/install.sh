#!/usr/bin/env bash
# Download the latest APKs from GitHub and install them on the TV.
#   optimize/install.sh saver      شاشة تلفزيونك: install + make it the screensaver
#   optimize/install.sh launcher   the home screen: install + make it the default Home
#                                  (it carries the «تلاوة» screens: the Quran recitations and the radio)
#   optimize/install.sh extras     two free apps from their own GitHub releases: TV Bro (a TV web browser,
#                                  github.com/truefedex/tv-bro) and SmartTube (YouTube without ads,
#                                  github.com/yuliskov/SmartTube), the build that fits the TV's processor
#   optimize/install.sh all        both (saver, launcher)
#   optimize/install.sh addon      «إضافات تلفزيونك» (UrTV Extras, 4.3.3): the optional add-on with the accessibility service the home no longer has;
#                                  then optimize/dock.sh extras-setup turns its service on
# launcher can stop once with exit 5 and an Arabic line for the person, BEFORE anything is changed: the TV's setup wizard owns
# the saved Wi-Fi network (it would be deleted with the wizard). The person forgets the network and joins it again in the TV's
# Settings, says «كمّل», and the same command (or optimize/run.sh) reads the owner again and goes on (see «wifi-ask» below).
# An APK signed with another key cannot replace the installed one: this script stops with a !! line and never uninstalls
# by itself (that deletes the app's settings); the agent asks the person first.
set -euo pipefail
cd "$(dirname "$0")/.."
PY="${PY:-optimize/venv/bin/python}"
REL=https://github.com/tshi-dev/UrTV/releases/download/${APK_TAG:-apk-latest}   # APK_TAG=v4.0.N: that numbered build (v3.N for the old ones)
what="${1:?usage: optimize/install.sh saver|launcher|extras|addon|all|prefetch}"
case "$what" in saver|launcher|extras|addon|all|prefetch) ;; *) echo "usage: optimize/install.sh saver|launcher|extras|addon|all|prefetch" >&2; exit 2;; esac
. optimize/home-journal.sh   # the journal of the home switch (what the switch changed, to undo it after a restart)
failed=0   # an extra that did not install: the rest are still tried, then run.sh must not count the step as done

# curl with up to 3 tries (a 5xx answer included, with a longer wait each time). A Windows curl (Schannel) that can't reach the certificate revocation server fails every
# download; on that error, and only if this curl has the flag, the next try skips just that check.
curl_get() {
  local i rc=0 errf wait extra=()
  errf=$(mktemp)
  for i in 1 2 3; do
    rc=0; curl "${extra[@]+"${extra[@]}"}" "$@" 2> "$errf" || rc=$?
    [ "$rc" = 0 ] && { rm -f "$errf"; return 0; }
    # the server answered with an error: a 4xx (no such file) gives the same again; a 5xx (GitHub busy, a release being
    # published) is tried again after the wait below, up to 3 tries in all (4.4: one 503 stopped the setup)
    [ "$rc" = 22 ] && ! grep -qE 'error: 5[0-9][0-9]' "$errf" && break
    wait=$((i * 2)); [ "$rc" != 22 ] || wait=$((i * 5))   # a busy server gets longer: 5 s, then 10 s
    [ "$rc" != 22 ] || [ "$i" = 3 ] || echo "The download server answered $(grep -oE 'error: 5[0-9][0-9]' "$errf" | sed -n 1p | cut -c8-) (busy): trying again in $wait s." >&2
    if [ "${#extra[@]}" = 0 ] && grep -qiE 'revocation|CRYPT_E_' "$errf" \
       && curl -V 2> /dev/null | grep -i schannel > /dev/null && curl --help all 2> /dev/null | grep ssl-revoke-best-effort > /dev/null; then
      echo "Windows could not check the certificate revocation list: trying again without that check." >&2
      extra=(--ssl-revoke-best-effort)
    fi
    [ "$i" = 3 ] || sleep "$wait"
  done
  cat "$errf" >&2; rm -f "$errf"
  return "$rc"
}

# 4.4 setup speed: `install.sh prefetch` (run.sh starts it in the background while the TV is measured) downloads our APKs into optimize/.prefetch
# ahead of their steps; push_install takes a finished one (same build tag) instead of downloading it again. Nothing on the TV is touched.
PREFETCH=optimize/.prefetch
if [ "$what" = prefetch ]; then
  mkdir -p "$PREFETCH"
  for f in urtv-screensaver.apk urtv-home.apk; do
    [ -f "$PREFETCH/$f" ] && [ "$(cat "$PREFETCH/$f.tag" 2> /dev/null)" = "$REL" ] && continue
    rm -f "$PREFETCH/$f" "$PREFETCH/$f.tag"
    t0=$(date +%s)
    if curl_get -fsSL -o "$PREFETCH/$f.part" "$REL/$f"; then
      mv "$PREFETCH/$f.part" "$PREFETCH/$f" && echo "$REL" > "$PREFETCH/$f.tag"
      echo "timing: prefetch $f $(( $(date +%s) - t0 )) s"
    else rm -f "$PREFETCH/$f.part"; fi   # the step downloads it itself, as before
  done
  exit 0
fi
fetch_apk() {   # $1 apk name: into optimize/, from the prefetch when it has this build, else downloaded
  if [ -f "$PREFETCH/$1" ] && [ "$(cat "$PREFETCH/$1.tag" 2> /dev/null)" = "$REL" ] && [ -n "$(find "$PREFETCH/$1" -mmin -120 2> /dev/null)" ]; then   # this run's (apk-latest moves)
    mv "$PREFETCH/$1" "optimize/$1" && rm -f "$PREFETCH/$1.tag" && { echo "timing: download $1 0 s (prefetched)"; return 0; }
  fi
  local t0; t0=$(date +%s)
  curl_get -fsSL -o "optimize/$1" "$REL/$1" || return 1
  echo "timing: download $1 $(( $(date +%s) - t0 )) s"
}

# Play Protect can refuse an ADB install (INSTALL_FAILED_VERIFICATION_FAILURE, seen on a TCL Android 14): its ADB
# check is switched off for that install only, and put back as it was, whatever happens (see the EXIT trap).
VERIFIER=verifier_verify_adb_installs
verifier_old=; verifier_set=0
restore_verifier() {
  [ "$verifier_set" = 1 ] || return 0
  verifier_set=0
  if [ "$verifier_old" = null ]; then
    "$PY" -I optimize/tv.py "settings delete global $VERIFIER" > /dev/null 2>&1 \
      || echo "!! Play Protect's ADB check could not be put back (the connection dropped): it was not set before; run optimize/venv/bin/python -I optimize/tv.py \"settings delete global $VERIFIER\""
  else
    "$PY" -I optimize/tv.py "settings put global $VERIFIER $verifier_old" > /dev/null 2>&1 \
      || echo "!! Play Protect's ADB check could not be put back (the connection dropped): it was $verifier_old before; run optimize/venv/bin/python -I optimize/tv.py \"settings put global $VERIFIER $verifier_old\""
  fi
}
trap restore_verifier EXIT

pm_install() {   # $1 file name in /data/local/tmp, $2 package: pm's answer. A big APK can install silently for over a
  # minute, which ADB takes for a dead TV: it runs in the background on the TV and is polled (tv.py --bg).
  # Some operator TVs have a system service that removes apps installed from ADB seconds later; installed with the
  # Play Store as the installer they stay. So: still there after 3 s? If not, install once more that way, and say so.
  # tv.py --bg exits with pm's own exit code (1 on a failed install): that is not a failure of this function. A TV that
  # never answered gives no output at all: NO_ANSWER, which the callers turn into a clear line.
  local out
  out=$(TV_JOB_LIMIT_S=1200 "$PY" -I optimize/tv.py --bg install "pm install -r /data/local/tmp/$1") || true
  if [ -z "$out" ]; then printf '%s\n' NO_ANSWER; return 0; fi
  if grep -q Success <<< "$out"; then
    sleep 3
    if ! "$PY" -I optimize/tv.py "pm list packages $2" | tr -d '\r' | grep -x "package:$2" > /dev/null; then
      echo "$2 was removed right after the install (a service of this TV does that to apps installed over ADB): installing it again as if from the Play Store." >&2
      out=$(TV_JOB_LIMIT_S=1200 "$PY" -I optimize/tv.py --bg install "pm install -i com.android.vending -r /data/local/tmp/$1") || true
      sleep 3
      if grep -q Success <<< "$out" && ! "$PY" -I optimize/tv.py "pm list packages $2" | tr -d '\r' | grep -x "package:$2" > /dev/null; then
        out="Failure [$2 is removed by this TV right after every install]"
      fi
    fi
  fi
  printf '%s\n' "$out"
}

# 4.3.3: the APK streamed straight to `cmd package install -S` (tv.py --install-stream, as `adb install` does): no copy in /data/local/tmp, so no
# «Unable to open file», no full TV storage from a second copy, one step instead of three. Only a clear answer is taken: Success (and the app still
# there 3 s later), a newer build already on the TV, or another signature. Anything else (an Android older than 7, a dropped connection, Play Protect,
# no answer) prints nothing and the caller goes on the way it always did: upload the file, install it (an install -r of the same file twice is harmless).
# URTV_STREAM=0 turns it off.
stream_install() {   # $1 file name in optimize/, $2 package, $3 tries (1; the extras 2): pm's answer, or nothing (then the file is uploaded as before)
  local out try
  [ "${URTV_STREAM:-1}" = 1 ] || return 0
  for try in $(seq 1 "${3:-1}"); do
    out=$("$PY" -I optimize/tv.py --install-stream "optimize/$1" -r 2> /dev/null) || true
    # 4.4: a stream that gave no answer from pm (a timeout, a dropped connection; not an old Android: exit 3 with no stream at all) is tried once more
    grep -qE 'Success|Failure' <<< "$out" && break
    # an extra (more than one try) is streamed only when it is not on the TV: there now means the stream installed it
    [ "${3:-1}" -gt 1 ] && "$PY" -I optimize/tv.py "pm list packages $2" 2> /dev/null | tr -d '\r' | grep -x "package:$2" > /dev/null && { out=Success; break; }
    [ "$try" = "${3:-1}" ] || echo "   (the streamed install of $1 gave no answer: streaming it once more)" >&2
  done
  if grep -q Success <<< "$out"; then
    sleep 3
    "$PY" -I optimize/tv.py "pm list packages $2" 2> /dev/null | tr -d '\r' | grep -x "package:$2" > /dev/null || return 0   # removed again: the file way has the Play Store retry
    echo "Installed $1 by streaming it (no copy on the TV)." >&2
    printf '%s\n' "$out"
  elif grep -qE 'INSTALL_FAILED_VERSION_DOWNGRADE|UPDATE_INCOMPATIBLE|signatures do not match' <<< "$out"; then
    printf '%s\n' "$out"
  fi
  return 0
}

# 4.4 (reports, cause 3): after the file way failed twice with «Unable to open file» (Nokia Streaming Box 8000, TCL BeyondTV4), the APK is streamed
# once more whatever URTV_STREAM says (no file on the TV to open), and any answer of pm is taken
stream_again() {   # $1 file name in optimize/: pm's answer, or nothing when it could not be streamed
  "$PY" -I optimize/tv.py --install-stream "optimize/$1" -r 2> /dev/null || true
}

# 4.4 (reports, cause 4): Play Protect refused an ADB install (INSTALL_FAILED_VERIFICATION_FAILURE: the launcher, TV Bro). Its ADB check is off for this
# install only (put back by restore_verifier); still refused: Play Protect may be asking on the TV, so the person is told in Arabic, the run waits
# VERIFY_WAIT_S (60) for their «تثبيت على أي حال», and tries once more. Sets out. Returns 2 when the TV did
# not say what its ADB check is (nothing changed), else 0.
verify_retry() {   # $1 file name in /data/local/tmp, $2 package
  verifier_old=$("$PY" -I optimize/tv.py "settings get global $VERIFIER" | tr -d '\r\n' || true)
  if [ -z "$verifier_old" ]; then   # only the word «null» means «not set»; an empty answer is «the TV did not say»
    echo "!! Play Protect refused the install over ADB, but the TV did not say what its ADB check is set to, so it was not changed. Run the same command again."
    return 2
  fi
  echo "Play Protect refused the install over ADB: its ADB check is off for this install only, and put back right after (was: ${verifier_old:-not set})."
  echo "للشخص: لو طلعت على التلفزيون رسالة من Play Protect (التطبيق «غير آمن» أو «مبني لإصدار قديم»)، اضغط «تثبيت على أي حال» (Install anyway) بالريموت. هذا تطبيق تلفزيونك، والرسالة تطلع لأن الشاشة الرئيسية مبنية لإصدار أندرويد أقدم."
  verifier_set=1
  "$PY" -I optimize/tv.py "settings put global $VERIFIER 0" > /dev/null || true
  out=$(pm_install "$1" "$2")
  grep -q INSTALL_FAILED_VERIFICATION_FAILURE <<< "$out" || return 0
  echo "Play Protect still refused it: waiting ${VERIFY_WAIT_S:-60} s for the person to press «تثبيت على أي حال» on the TV, then one more try."
  echo "للشخص: على التلفزيون الحين رسالة من Play Protect؟ اضغط «تثبيت على أي حال» (Install anyway). ما طلعت؟ افتح متجر Play ← صورتك ← Play Protect ← الإعدادات، وأوقف «فحص التطبيقات» مؤقتاً، وبعدها قل لي «كمّل»."
  sleep "${VERIFY_WAIT_S:-60}"
  out=$(pm_install "$1" "$2")   # installed meanwhile through the person's answer: the same file again is a plain Success
  return 0
}

pushed_whole() {   # $1 file name: is the file on the TV (in /data/local/tmp) as big as ours? A TV that does not answer the size counts as «yes»: the install says if it is not
  local want got
  want=$(wc -c < "optimize/$1" | tr -d ' ')
  got=$("$PY" -I optimize/tv.py "wc -c < /data/local/tmp/$1" 2> /dev/null | tr -d '\r\n ' || true)
  [[ "$got" =~ ^[0-9]+$ ]] || return 0
  [ "$got" = "$want" ]
}

# 4.4: what the TV answered to each install, whole, in the run folder (the screen shows it only on a failure): share.sh and the agent read it
install_log() {   # $1 apk name, $2 the install's answer
  mkdir -p "${URTV_RUN_DIR:-optimize/run}"
  printf '%s %s: %s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$1" "$(tr -d '\r' <<< "$2" | tr '\n' ' ' | sed 's/ *$//')" >> "${URTV_RUN_DIR:-optimize/run}/install.log" 2> /dev/null || true
}

# the rescue app is pushed only when it is on the TV and older than the home (the builds of one release share their number); a TV without it gets none
update_rescue() {
  local r h
  r=$("$PY" -I optimize/tv.py "dumpsys package sa.urtv.rescue | grep -m1 versionCode" 2> /dev/null | tr -d '\r' | sed -n 's/.*versionCode=\([0-9]*\).*/\1/p;q') || r=""
  h=$("$PY" -I optimize/tv.py "dumpsys package sa.urtv.home | grep -m1 versionCode" 2> /dev/null | tr -d '\r' | sed -n 's/.*versionCode=\([0-9]*\).*/\1/p;q') || h=""
  if [ -n "$r" ] && [ -n "$h" ] && [ "$r" -lt "$h" ]; then
    if ! curl_get -fsI -o /dev/null "$REL/urtv-rescue.apk"; then   # 4.3.8: a release without its file: said, not a failed download
      echo "تنبيه: «إنقاذ تلفزيونك» مثبّت لكن النسخة ${APK_TAG:-apk-latest} ما فيها ملفه، فبقي على نسخته. حدّثه من رابط Downloader الثابت (docs/RESCUE.md)."
      return 0
    fi
    # review F157: push_install exits on a failed fetch or install; in a subshell that stops only this update, the home's install goes on
    ( push_install urtv-rescue.apk sa.urtv.rescue ) || echo "تنبيه: ما قدرنا نحدّث «إنقاذ تلفزيونك»؛ باقي التثبيت يكمل، وتقدر تعيد المحاولة لاحقاً."
  fi
  return 0
}

push_install() {   # $1 apk name, $2 package
  if [ "$2" = sa.urtv.home ]; then   # the home app targets an older SDK than Play Protect likes (seen on Android 12-14)
    echo "للشخص: بعد لحظات ممكن تطلع على التلفزيون رسالة من Play Protect؛ إذا طلعت اضغط «تثبيت على أي حال» (Install anyway)."
  fi
  # TCL: reinstalling the home app can switch the TV to an input; its TV app is stopped first (idea from Gathin23/cleanyourtv 11993bb0)
  if [ "$2" = sa.urtv.home ] && "$PY" -I optimize/tv.py "pm list packages com.tcl.tv" 2> /dev/null | tr -d '\r' | grep -x "package:com.tcl.tv" > /dev/null; then
    "$PY" -I optimize/tv.py "am force-stop com.tcl.tv" > /dev/null 2>&1 || true
  fi
  if ! fetch_apk "$1"; then
    echo "!! Could not download $REL/$1 (tag ${APK_TAG:-apk-latest}): no such build, or no internet"; exit 1
  fi
  local out t0; t0=$(date +%s)
  out=$(stream_install "$1" "$2")
  [ -z "$out" ] || echo "timing: install $1 streamed $(( $(date +%s) - t0 )) s"
  if [ -z "$out" ]; then
  "$PY" -I optimize/tv.py --push-b64 "optimize/$1" "/data/local/tmp/$1"
  if ! pushed_whole "$1"; then   # 4.3.2: a file that arrived short (a dropped upload) is sent again before pm is asked to read it
    echo "$1 reached the TV with another size than ours: sending it again."
    "$PY" -I optimize/tv.py "rm -f /data/local/tmp/$1" > /dev/null 2>&1 || true
    "$PY" -I optimize/tv.py --push-b64 "optimize/$1" "/data/local/tmp/$1"
  fi
  out=$(pm_install "$1" "$2")
  if grep -q "Unable to open file" <<< "$out"; then   # 4.3.2 (Nokia Streaming Box 8000, TCL BeyondTV4): the file did not reach /data/local/tmp whole, or the TV could not read it: sent again, installed once more
    echo "$1 did not reach the TV whole (pm said: Unable to open file): sending it again and installing once more."
    "$PY" -I optimize/tv.py "rm -f /data/local/tmp/$1" > /dev/null 2>&1 || true
    "$PY" -I optimize/tv.py --push-b64 "optimize/$1" "/data/local/tmp/$1"
    out=$(pm_install "$1" "$2")
  fi
  if grep -q "Unable to open file" <<< "$out"; then   # 4.4 (cause 3): twice: no file to open at all, the APK streamed to pm
    echo "$1: the TV still could not open the file: installing it by streaming instead (no file on the TV)."
    local streamed; streamed=$(stream_again "$1")
    [ -z "$streamed" ] || out=$streamed
  fi
  fi   # (the streamed install answered: no file was uploaded)
  install_log "$1" "$out"
  if grep -q INSTALL_FAILED_VERIFICATION_FAILURE <<< "$out"; then
    [ -n "$("$PY" -I optimize/tv.py "ls /data/local/tmp/$1 2> /dev/null" 2> /dev/null | tr -d '\r')" ] || "$PY" -I optimize/tv.py --push-b64 "optimize/$1" "/data/local/tmp/$1"   # a streamed refusal: the file for the retries
    verify_retry "$1" "$2" || exit 1
  fi
  if grep -q INSTALL_FAILED_VERSION_DOWNGRADE <<< "$out"; then
    # the TV already runs a newer build than this tag's (it updated itself, or apk-next was installed): never a downgrade, never a !!
    echo "$2: the TV already has a newer build than ${APK_TAG:-apk-latest}'s $1, so it was kept as it is (nothing installed)."
    restore_verifier
    "$PY" -I optimize/tv.py "rm -f /data/local/tmp/$1"
    return 0
  fi
  if [ "$out" = NO_ANSWER ]; then
    echo "!! The TV stopped answering while $1 was installing (some TVs take minutes and drop ADB meanwhile). Wait a minute, check the TV is on and on Wi-Fi, then run the same command again: an install that finished is found and not repeated."
    exit 1
  fi
  if ! grep -q Success <<< "$out"; then
    # an app with this name but another signature (a copy built by hand, or from another source) cannot be updated in place,
    # and removing it deletes its settings, tasks and own adhan: never done here, the person decides
    if grep -qE 'UPDATE_INCOMPATIBLE|signatures do not match' <<< "$out"; then
      echo "!! $2 is already installed, signed with another key (a copy built by hand or from another source), so ours cannot replace it. Nothing was removed."
      echo "   Removing it (pm uninstall $2) would delete its settings, tasks and own adhan, and Android cannot keep them across signatures. Ask the person first, in Arabic: «عندك نسخة من التطبيق غير الرسمية، لو أزلناها تنحذف إعداداتها ومهامها. أزيلها وأثبّت الرسمية (تتحدّث وحدها بعدين)؟». Only after a yes: pm uninstall $2, then the same command again."
      exit 1
    else
      echo "!! Install of $1 failed: $out"
      if grep -q INSTALL_FAILED_OLDER_SDK <<< "$out"; then
        echo "   This TV's Android is older than the app needs (Android 8). optimize/precheck.sh says so before anything is changed."
      fi
      if grep -q "Unable to open file" <<< "$out"; then
        echo "   The TV could not read the file even after it was sent again: its storage may be full or this TV may block /data/local/tmp. Free some space on the TV (Settings, Storage), then run the same command again."
      fi
      if grep -q INSTALL_FAILED_VERIFICATION_FAILURE <<< "$out"; then
        echo "   Play Protect still refuses it. Tell the person, in Arabic: «اضغط على التلفزيون «تثبيت على أي حال» لما تطلع رسالة Play Protect، وإذا ما طلعت: الإعدادات ← متجر Play ← Play Protect ← «فحص التطبيقات» وقف مؤقتاً، وبعدها نعيد المحاولة». Do not turn the verifier off yourself (settings put global package_verifier_enable 0): only this script changes verifier_verify_adb_installs, for the install, and puts it back."
      fi
      exit 1
    fi
  fi
  echo "timing: install $1 $(( $(date +%s) - t0 )) s in all"
  restore_verifier
  "$PY" -I optimize/tv.py "rm -f /data/local/tmp/$1"
}

pick_asset() {   # $1 asset pattern ({abi} = a processor type), $2 the TV's processor types (best first), $3 the release JSON: "url size" of the best build
  "$PY" -I -c '
import json, re, sys
assets = {a["name"]: (a["browser_download_url"], a.get("size", 0)) for a in json.load(sys.stdin)["assets"]}
for abi in [a for a in sys.argv[2].split(",") if a] + ["universal", ""]:
    pat = re.compile(sys.argv[1].replace("{abi}", re.escape(abi)) + "$")
    hit = sorted(n for n in assets if pat.search(n))
    if hit:
        print(assets[hit[0]][0], assets[hit[0]][1]); break
' "$1" "$2" <<< "$3"
}

pick_asset_older() {   # $1 asset pattern, $2 the TV's processor types, $3 the releases list JSON (newest first): "url size" of the best build in the newest full release that has one
  "$PY" -I -c '
import json, re, sys
for rel in json.load(sys.stdin):
    if rel.get("draft") or rel.get("prerelease"):
        continue
    assets = {a["name"]: (a["browser_download_url"], a.get("size", 0)) for a in rel.get("assets", [])}
    for abi in [a for a in sys.argv[2].split(",") if a] + ["universal", ""]:
        pat = re.compile(sys.argv[1].replace("{abi}", re.escape(abi)) + "$")
        hit = sorted(n for n in assets if pat.search(n))
        if hit:
            print(assets[hit[0]][0], assets[hit[0]][1]); sys.exit(0)
' "$1" "$2" <<< "$3"
}

from_github() {   # $1 owner/repo, $2 package, $3 asset pattern ({abi} = the TV's processor types, best first)
  local abis url name out code body size attempt prop
  # an extra that an earlier try already installed is not downloaded or uploaded again: a flaky Wi-Fi that dropped on the second
  # one resumes there, not from the first (an upload cut off half way is resumed by tv.py itself)
  if "$PY" -I optimize/tv.py "pm list packages $2" | tr -d '\r' | grep -x "package:$2" > /dev/null; then
    echo "$2 is already on the TV: left as it is (it updates itself)."; return 0
  fi
  body=$(curl_get -sSL -w '\n%{http_code}' "https://api.github.com/repos/$1/releases/latest") || body=$'\n000'
  code=${body##*$'\n'}; body=${body%$'\n'*}
  if [ "$code" = 403 ] || [ "$code" = 429 ]; then
    echo "!! GitHub rate limit, try later: $1 skipped"; failed=1; return 0
  elif [ "$code" != 200 ]; then
    echo "!! GitHub did not list the releases of $1 (HTTP $code): skipped"; failed=1; return 0
  fi
  # the list of processor types is read up to 3 times: a flaky TV (seen on an AFMU0) answered with nothing, or with a short list,
  # and «no build» was said for an app that has one. An empty answer is asked again (abilist, then abilist32, then abi).
  for attempt in 1 2 3; do
    abis=""
    for prop in ro.product.cpu.abilist ro.product.cpu.abilist32 ro.product.cpu.abi; do
      abis=$("$PY" -I optimize/tv.py "getprop $prop" 2> /dev/null | tr -d '\r\n ' || true)
      [ -z "$abis" ] || break
    done
    url=$(pick_asset "$3" "$abis" "$body") || url=""
    [ -z "$url" ] || break
    [ "$attempt" = 3 ] || sleep 3
  done
  if [ -z "$url" ] && [ -n "$abis" ]; then   # 4.3.2: the newest release may not carry this processor's file (yet): the newest full release that does
    local older
    older=$(curl_get -sSL "https://api.github.com/repos/$1/releases?per_page=10") || older=""
    [ -z "$older" ] || url=$(pick_asset_older "$3" "$abis" "$older") || url=""
    [ -z "$url" ] || echo "The newest release of $1 has no build for this TV ($abis): using the newest one that has."
  fi
  if [ -z "$url" ]; then echo "!! No build of $1 for this TV (${abis:-no answer about its processor}): skipped"; return 0; fi
  size=${url##* }; url=${url% *}
  name=$(basename "$url")
  if [ -f "optimize/$name" ] && [ "$size" != 0 ] && [ "$(wc -c < "optimize/$name" | tr -d ' ')" = "$size" ]; then
    echo "$name is already downloaded: not downloading it again."
  else
    local d0; d0=$(date +%s)
    if ! curl_get -fsSL -o "optimize/$name" "$url"; then echo "!! Could not download $url"; failed=1; return 0; fi
    echo "timing: download $name $(( $(date +%s) - d0 )) s"
  fi
  # An optional app never holds the setup up: the upload and the install are tried twice (an upload resumes where it stopped),
  # and a TV that did not answer both times means this app is skipped with one line and the setup goes on.
  local try t0; t0=$(date +%s)
  # a big APK (SmartTube) on a weak TV: the stream may stay silent 25 minutes while the TV verifies it, and is tried twice
  out=$(TV_STREAM_READ_S="${TV_STREAM_READ_S:-1500}" stream_install "$name" "$2" 2)
  [ -z "$out" ] || try=streamed
  [ "${try:-}" = streamed ] || for try in 1 2; do
    if "$PY" -I optimize/tv.py --push-b64 "optimize/$name" "/data/local/tmp/$name"; then out=$(pm_install "$name" "$2"); else out=NO_ANSWER; fi
    [ "$out" = NO_ANSWER ] || break
    # the install may even have finished while the TV was silent
    ! "$PY" -I optimize/tv.py "pm list packages $2" 2> /dev/null | tr -d '\r' | grep -x "package:$2" > /dev/null || break
    [ "$try" = 2 ] || sleep 5
  done
  install_log "$name" "$out"
  if grep -q INSTALL_FAILED_VERIFICATION_FAILURE <<< "$out"; then   # 4.4 (cause 4): TV Bro refused by Play Protect: the same retry and hint as our apps
    verify_retry "$name" "$2" || { failed=1; return 0; }
    restore_verifier
  fi
  if [ "$out" = NO_ANSWER ] && ! "$PY" -I optimize/tv.py "pm list packages $2" 2> /dev/null | tr -d '\r' | grep -x "package:$2" > /dev/null; then
    echo "   ${1##*/} ($2): not installed"
    echo "!! skipped after 2 timeouts: ${1##*/}; to add it later: optimize/install.sh extras"
    return 0   # the downloaded file stays, so the next try does not fetch it again
  fi
  "$PY" -I optimize/tv.py "rm -f /data/local/tmp/$name" > /dev/null 2>&1 || true
  rm -f "optimize/$name"
  echo "timing: install $name $(( $(date +%s) - t0 )) s ($([ "${try:-}" = streamed ] && echo streamed || echo "file way, try ${try:-?}"))"
  if [ "$out" = NO_ANSWER ]; then echo "Installed $name (the TV was slow to answer)"
  elif grep -q Success <<< "$out"; then echo "Installed $name"
  elif grep -qE 'UPDATE_INCOMPATIBLE|signatures do not match' <<< "$out"; then
    echo "$2 is already installed from somewhere else: left as it is (with its settings)."   # never removed
  else echo "   ${1##*/} ($2): not installed"; echo "!! Install of $name failed: $out"; failed=1; fi
}

# A home switch that a restart cut off (journal says «switching», Home is not ours, no marker) is undone first.
[ "$what" = extras ] || jrecover || exit 1

if [ "$what" = extras ]; then
  from_github truefedex/tv-bro com.phlox.tvwebbrowser 'tvbro-[0-9.]+-generic-geckoExcluded\.apk'   # light: the TV's WebView
  from_github yuliskov/SmartTube org.smarttube.stable 'SmartTube_stable_[0-9.]+_{abi}\.apk'
  [ "$failed" = 0 ] || exit 1
fi

if [ "$what" = addon ]; then
  echo "للشخص: بعد لحظات ممكن تطلع على التلفزيون رسالة من Play Protect («يطلب بيانات حساسة»)؛ إذا طلعت اضغط «تثبيت على أي حال» (Install anyway). الإضافة تعرف أي تطبيق قدامك فقط ولا ترسل شي."
  push_install urtv-extras.apk sa.urtv.extras
  echo "«إضافات تلفزيونك» is installed. Turn its service on: optimize/dock.sh extras-setup"
fi

if [ "$what" = saver ] || [ "$what" = all ]; then
  push_install urtv-screensaver.apk sa.urtv.screensaver
  # a WebView older than 58 cannot run the page: the TV keeps its own screensaver (ours is installed, not selected) until
  # the person updates «Android System WebView»; precheck.sh held exits 4 then, and 5 (or a failure) when the TV did not say: unknown holds too
  held=0; held_rc=0; PY="$PY" optimize/precheck.sh held > /dev/null 2>&1 || held_rc=$?
  if [ "$held_rc" = 4 ]; then held=1; elif [ "$held_rc" != 0 ]; then held=2; fi
  if [ "$held" = 2 ]; then
    echo "!! The screensaver is installed but this run did NOT switch it on (what the TV had selected is untouched): the TV did not say which «Android System WebView» it has, and an old one (older than 58) would not run the page. Run optimize/install.sh saver again; if it says this again, check the WebView in the TV's Play Store (optimize/precheck.sh webview-store opens it)."
  elif [ "$held" = 1 ]; then
    echo "!! The screensaver is installed but NOT switched on: this TV's WebView is older than 58 and the page would not run, so the TV keeps its own screensaver. Update «Android System WebView» in the Play Store (optimize/precheck.sh webview-store opens it), then run optimize/install.sh saver again."
  else
    printf '%s\n' \
      "settings put secure screensaver_enabled 1" \
      "settings put secure screensaver_components sa.urtv.screensaver/.ScreenDream" \
      "settings put secure screensaver_default_component sa.urtv.screensaver/.ScreenDream" \
      "am start --activity-clear-task -n sa.urtv.screensaver/.SettingsActivity" \
      | "$PY" -I optimize/tv.py --batch
    # read back: some firmware keeps its own screensaver whatever is written (reset.sh puts back what backup.sh recorded)
    got=$("$PY" -I optimize/tv.py "settings get secure screensaver_components" 2> /dev/null | tr -d '\r' | tail -n 1) || got=""
    case "$got" in
      *sa.urtv.screensaver/*) "$PY" -I optimize/tv.py "am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.SAVER_KEEP --es mode on" > /dev/null 2>&1 || true ;;   # R-475: the keeper
      *) echo "!! screensaver_components: this TV did not take our screensaver (it says ${got:-nothing}); choose it in the TV's own settings (Settings, Device Preferences, Screen saver)" ;;
    esac
    echo "Screensaver installed and selected. Its settings screen is open on the TV."
  fi
fi

if [ "$what" = launcher ] || [ "$what" = all ]; then
  # Which stock home does this TV have? Google TV sets: launcherx. Older Android TV: tvlauncher.
  # Only a package that is really installed is ever named (a guessed one would be "restored" to nothing): another maker's own home is
  # taken from the app that answers Home now, if there is exactly one besides ours and the setup wizard; else the switch is not made.
  # One read of the package list; a list without the android package itself is «the TV did not answer», not «nothing is installed».
  pkglist=$("$PY" -I optimize/tv.py "pm list packages" 2> /dev/null | tr -d '\r') || pkglist=""
  have_pkg() { grep -qx "package:$1" <<< "$pkglist"; }
  STOCK=; stock_unreadable=no
  if ! have_pkg android; then
    stock_unreadable=yes
  elif have_pkg com.google.android.apps.tv.launcherx; then
    STOCK=com.google.android.apps.tv.launcherx/com.google.android.apps.tv.launcherx.home.HomeActivity
  elif have_pkg com.google.android.tvlauncher; then
    STOCK=com.google.android.tvlauncher/.MainActivity
  else
    # query-activities prints each component indented under «Activity #n:»; the setup wizard, a bare fallback home, the settings apps and
    # Android's own core are never taken for the TV's home
    cand=$("$PY" -I optimize/tv.py "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME 2> /dev/null" 2> /dev/null \
           | tr -d '\r' | sed 's/^[[:space:]]*//' | grep -E '^[A-Za-z0-9_.]+/[A-Za-z0-9_.$]+$' \
           | grep -vE '^(sa\.urtv\.|com\.google\.android\.tungsten\.setupwraith|com\.android\.settings|com\.android\.tv\.settings)' \
           | grep -vE '/([A-Za-z0-9_.]*\.)?FallbackHome$' | sort -u || true)
    if [ -f optimize/lists/core.txt ]; then
      cand=$(grep -vEf <(grep -vE '^[[:space:]]*(#|$)' optimize/lists/core.txt | sed 's/.*/^(&)\//') <<< "$cand" || true)
    fi
    if [ "$(grep -c . <<< "$cand")" = 1 ] && have_pkg "${cand%%/*}"; then STOCK=$cand; fi
  fi
  echo "Stock home: ${STOCK:-not found}"

  # 4.3.3 (the app's switch since 4.3.2, SetupEngine.KEEP_STOCK_ON): the switch makes ours the HOME role and the home activity and turns NOTHING
  # off: not the stock home, not the setup wizard (setupwraith), not the stock home's helpers. With them off some Google TVs cannot start (a blank
  # screen and a restart loop: couch-tv's TROUBLESHOOTING.md «If your TV loops after a restart», github.com/Seagey/couch-tv, MIT), and the wizard
  # owning the saved Wi-Fi made the switch stop for the person. So there is no Wi-Fi question and no cast question any more, and a rerun turns
  # back on what an older run turned off (stock_back below, by the journal). URTV_KEEP_STOCK=0 is the old switch, kept only for the tests of its rules.
  KEEP_STOCK=${URTV_KEEP_STOCK:-1}

  # The setup wizard (setupwraith) is turned off only when it really answers Home. Disabling it can delete the Wi-Fi network
  # that was saved during the first-run wizard (CleanYourTV's README, github.com/Gathin23/cleanyourtv, MIT: a network saved
  # then belongs to the wizard, and Android removes an app's saved networks when it is disabled; two TCL sets lost their
  # Wi-Fi password at the first restart, and a Nokia refused it). Their guard asks `dumpsys wifi` who owns the networks.
  WRAITH=com.google.android.tungsten.setupwraith
  wraith_answers_home() {   # the apps that answer HOME, all of them (resolve-activity only names the winner)
    "$PY" -I optimize/tv.py "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME 2> /dev/null; cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME" \
      | grep "$WRAITH" > /dev/null   # no grep -q: with pipefail its early exit would SIGPIPE the command before it
  }
  wifi_owner() {   # owned: a saved network belongs to the wizard; other: none does; unknown: the TV did not say
    local w owners
    w=$("$PY" -I optimize/tv.py "dumpsys wifi") || { echo unknown; return; }
    owners=$(grep -o 'cname=[^ ]*' <<< "$w" || true)
    if [ -z "$owners" ]; then echo unknown
    elif grep -q setupwraith <<< "$owners"; then echo owned
    else echo other; fi
  }
  # On Google's own Chromecast with Google TV (sabrina, boreal) and the Google TV Streamer, the cast receiver (mediashell) reads its
  # factory device credentials from a provider inside the wizard (…setupwraith.libs.castinfo.CastInfoProvider). With the wizard off,
  # after the next restart the phone says «جهاز غير موثوق فيه … برامج ثابتة قديمة» (untrusted device) and the Google Home remote
  # fails until the wizard is back (a user report on 4.1; CleanYourTV's TROUBLESHOOTING.md and its keep-cast list for this device, github.com/Gathin23/cleanyourtv).
  # Such a TV is told by that provider AND a Google maker (cast_device below). There the wizard stays on (casting kept) unless the person chose
  # «البث من الجوال» off (optimize/dock.sh cast off: our home first, casting lost), recorded in cast.txt.
  CASTF="${URTV_RUN_DIR:-optimize/run}/cast.txt"
  # A Chromecast-type device: the provider in the wizard AND a Google-made device. Google TV builds of other makers share the wizard and its
  # provider (a TCL G07 has it, tester 4.2), and there the wizard goes as before. Google's own: ro.product.manufacturer «Google», or the
  # codename of one (sabrina: Chromecast with Google TV 4K, boreal: its HD, kirkwood: Google TV Streamer). Input: the TV's answer to
  # «getprop ro.product.manufacturer; getprop ro.product.device; dumpsys package <wizard> | grep -m 1 castinfo.CastInfoProvider».
  cast_device() {
    local maker device
    maker=$(sed -n 1p <<< "$1" | tr -d '\r ' | tr '[:upper:]' '[:lower:]')
    device=$(sed -n 2p <<< "$1" | tr -d '\r ' | tr '[:upper:]' '[:lower:]')
    grep castinfo.CastInfoProvider <<< "$1" > /dev/null || return 1
    [ "$maker" = google ] || [ "$device" = sabrina ] || [ "$device" = boreal ] || [ "$device" = kirkwood ]
  }
  wraith_casts() {   # 0: a Google cast device whose wizard holds the cast credentials; 1: anything else, or the TV did not say
    local o
    o=$("$PY" -I optimize/tv.py "getprop ro.product.manufacturer; getprop ro.product.device; dumpsys package $WRAITH 2> /dev/null | grep -m 1 castinfo.CastInfoProvider" 2> /dev/null) || return 1
    cast_device "$o"
  }
  CAST_KEPT=no      # yes: the wizard stays on for the cast credentials
  if [ "$KEEP_STOCK" != 1 ] && [ "$(tr -d '\r\n ' 2> /dev/null < "$CASTF")" != off ] && wraith_casts; then   # 2> first: a missing file says nothing
    if "$PY" -I optimize/tv.py "pm list packages -d" 2> /dev/null | tr -d '\r' | grep -x "package:$WRAITH" > /dev/null; then   # no grep -q (pipefail)
      echo "This TV's setup wizard holds its cast credentials (a Chromecast), but it is off (an earlier setup turned it off), so casting from a phone says «untrusted device». optimize/dock.sh cast on turns it back on."
    else
      CAST_KEPT=yes
      echo "This TV's setup wizard holds its cast credentials (a Chromecast): it stays on, so casting from a phone and the Google Home remote keep working. Our home is still asked to be Home; optimize/dock.sh cast off puts our home first and gives casting up."
    fi
  fi
  wraith_off() {   # 0: turned off; 1: left on (owns the Wi-Fi, holds the cast credentials, or it could not be told)
    if [ "$CAST_KEPT" = yes ]; then echo "The setup wizard holds this TV's cast credentials: left on (optimize/dock.sh cast off to turn casting off)."; return 1; fi
    case "$(wifi_owner)" in
      other) "$PY" -I optimize/tv.py "pm disable-user --user 0 $WRAITH" > /dev/null || true; optimize/settle.sh mark 2> /dev/null || true; return 0 ;;
      owned) echo "The setup wizard of this TV owns its saved Wi-Fi network: left on, so the network is not lost." ;;
      *)     echo "Could not tell who owns the saved Wi-Fi network: the setup wizard is left on." ;;
    esac
    return 1
  }

  # 0. The wizard owns the saved Wi-Fi (TCL G08/G10/G14, Google TV sets): the network was saved during the first-run wizard, so
  #    the wizard cannot go without it, and Home mostly stays with the stock home. Forgetting the network and joining it again in
  #    the TV's Settings moves it to the Settings app (cname com.android.tv.settings, android.uid.system after a restart; seen on a
  #    TCL G08, Android 14, AU02, which stayed on Wi-Fi and kept Home through three restarts). So the switch stops ONCE, before
  #    anything is changed (nothing installed either), and the person is asked to do that; the next run reads the owner again
  #    («wifi-ask.txt» says it was asked; 4.3.8: up to 3 asks while the network is still the wizard's) and goes on: in the safe order if the network moved, as before if it did not.
  #    Only the person touches the Wi-Fi, in the TV's own Settings: this script never forgets, deletes or changes a network.
  ASKF="${URTV_RUN_DIR:-optimize/run}/wifi-ask.txt"
  # 4.3.8 (reports 850-873): one ask was not enough. A person who forgot only the network in use, or who said «كمّل» too early, left the
  #    wizard its network, the next run did not read it again and went on with the wizard on, so Home stayed with the stock home (856, 869,
  #    873). Now every run that still finds a wizard-owned network asks again (up to 3 asks in all, each saying how many networks are still
  #    the wizard's), waits, and reads the owner again before the switch. «wifi-changed» (the safe order saw the Wi-Fi change) or
  #    URTV_WIFI_KEEP=1 (the person does not want to) ends the asking: the switch then goes on as before, with the wizard left on.
  wifi_asks=$(grep -c '^asked' "$ASKF" 2> /dev/null) || wifi_asks=0
  wifi_ask_open() { [ "${URTV_WIFI_KEEP:-}" != 1 ] && [ "${wifi_asks:-0}" -lt 3 ] && ! grep -q '^wifi-changed' "$ASKF" 2> /dev/null; }
  wifi_counts() {   # «<owned by the wizard> <saved networks that say an owner>»; no network name is read or kept
    local o; o=$("$PY" -I optimize/tv.py "dumpsys wifi" 2> /dev/null | grep -o 'cname=[^ ]*' || true)
    echo "$(grep -c setupwraith <<< "$o" || true) $(grep -c . <<< "$o" || true)"
  }
  if [ "$KEEP_STOCK" = 1 ]; then rm -f "$ASKF"   # nothing is turned off, so the Wi-Fi is never at risk: no question (an old «asked» is let go)
  elif [ -n "$STOCK" ] && wifi_ask_open && [ "$CAST_KEPT" != yes ]; then   # a Chromecast keeps its wizard anyway: nothing to ask
    res=$("$PY" -I optimize/tv.py "cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN" 2> /dev/null) || res=""
    if [ -n "$res" ] && ! grep -q sa.urtv.home <<< "$res" && wraith_answers_home && [ "$(wifi_owner)" = owned ]; then
      mkdir -p "$(dirname "$ASKF")"
      read -r own_n own_all <<< "$(wifi_counts)"
      echo "asked $(date '+%Y-%m-%d %H:%M:%S') owned=${own_n:-0}/${own_all:-0}" >> "$ASKF"
      echo "Home switch paused, nothing was changed: this TV's setup wizard (setupwraith) owns the saved Wi-Fi network, so it cannot be turned off without deleting the network, and with it on Home mostly stays with the stock home. The person can move the network to the TV's Settings: forget it and join it again. Not an error."
      echo "للشخص: انسَ كل شبكات الواي فاي المحفوظة من إعدادات التلفزيون ← الشبكة (كلها، لا الحالية فقط)، وارجع اتصل بشبكتك بنفس كلمة المرور (خلّها قدامك قبل)، وبعدها قل لي «كمّل»."
      if [ "$wifi_asks" -gt 0 ]; then
        echo "للشخص (المرة $((wifi_asks + 1)) من 3): الشبكة ما زالت باسم «وسيط الإعداد» (${own_n:-0} من ${own_all:-0} شبكات محفوظة تقول مالكها). غالباً بقيت شبكة محفوظة ما انسيتها: افتح قائمة الشبكات المحفوظة وانسَ كل واحدة فيها، لا اللي متصل فيها بس، وبعدها اتصل بشبكتك من جديد وقل لي «كمّل»."
      elif [ "${own_all:-0}" -gt 1 ]; then
        echo "للشخص: في التلفزيون ${own_all} شبكات محفوظة، منها ${own_n:-0} باسم «وسيط الإعداد»: انسَ كلها."
      fi
      # 0b. This run waits for the person (4.1 reports: about 27 setups stopped here and needed a second run): the owner is read again every
      #     15 s, for up to URTV_WIFI_WAIT seconds (600; 0 = stop at once, as before). Once the network is no longer the wizard's, the switch
      #     goes on in the safe order (below). While the TV leaves and rejoins its network it may not answer for a while: those reads are quiet
      #     («unknown») and the wait goes on. Only the person touches the Wi-Fi, in the TV's own Settings.
      wifi_wait=${URTV_WIFI_WAIT:-600}
      [[ "$wifi_wait" =~ ^[0-9]+$ ]] || wifi_wait=600
      moved=no; waited=0
      if [ "$wifi_wait" -gt 0 ]; then
        echo "Waiting up to $(( (wifi_wait + 59) / 60 )) minutes for the person, so no second run is needed: send them the Arabic line above NOW (this command is still running); it goes on by itself once the network is the TV Settings' own. The TV may not answer while it rejoins its network: that is expected."
        while [ "$waited" -lt "$wifi_wait" ]; do
          sleep 15; waited=$((waited + 15))
          if [ "$(TV_TRIES=2 wifi_owner 2> /dev/null)" = other ]; then moved=yes; break; fi
        done
      fi
      if [ "$moved" = yes ]; then
        echo "The saved Wi-Fi network is no longer the setup wizard's (the person forgot it and joined it again): the home switch goes on now, in the safe order."
      else
        [ "$wifi_wait" -gt 0 ] && echo "The network is still the setup wizard's after $(( (wifi_wait + 59) / 60 )) minutes."
        echo "After «كمّل»: the same command again (optimize/run.sh, or optimize/install.sh launcher). If the TV does not answer then, optimize/find-tv.sh first (its address may have changed). The command reads the owner again and asks again if the network is still the wizard's (up to 3 asks in all). If the person does not want to, run it with URTV_WIFI_KEEP=1: it does not ask again and goes on as before."
        exit 5
      fi
    fi
  fi

  # 1. The new home must be installed and working BEFORE anything is disabled.
  push_install urtv-home.apk sa.urtv.home
  update_rescue   # old-issues audit: «إنقاذ تلفزيونك» was never updated by install.sh (the doctor then said «تطبيقاتنا» behind)
  "$PY" -I optimize/tv.py "pm grant sa.urtv.home android.permission.ACCESS_FINE_LOCATION" || true
  # exact alarms for the adhan (Android 12 and newer; older TVs need nothing)
  # (this operation exists from Android 12, SDK 31; older Android prints «Unknown operation string» and needs nothing)
  sdk=$("$PY" -I optimize/tv.py "getprop ro.build.version.sdk" 2> /dev/null | tr -dc '0-9' || true)
  if [ "${sdk:-0}" -ge 31 ]; then "$PY" -I optimize/tv.py "appops set sa.urtv.home SCHEDULE_EXACT_ALARM allow" || true; fi
  # «تحديث تلفزيوني» (the TV's own update) hands the new apps to Android's install screen, which needs «install unknown apps» for the home app:
  # given ahead of time so the owner isn't sent to a settings screen first. The mode it had is kept, once (a second run must not take our own
  # «allow» for the original), and optimize/reset.sh puts back exactly that. It is given only over Android's default: an explicit choice
  # stays. If the TV doesn't answer, nothing is changed: the TV's update screen asks for the permission itself when it is needed.
  appop_file="${URTV_RUN_DIR:-optimize/run}/install-appop.txt"   # APPOP-BEGIN
  if [ ! -s "$appop_file" ]; then
    appop_now=$("$PY" -I optimize/tv.py "appops get sa.urtv.home REQUEST_INSTALL_PACKAGES" 2>/dev/null | tr -d '\r' || true)
    appop_mode=$(sed -nE 's/^REQUEST_INSTALL_PACKAGES: *(allow|ignore|deny|default|foreground).*/\1/p' <<< "$appop_now" | sed -n 1p)
    if [ -z "$appop_mode" ] && grep -q "No operations" <<< "$appop_now"; then appop_mode=default; fi   # never set: Android's own default
    if [ -n "$appop_mode" ]; then
      mkdir -p "$(dirname "$appop_file")"
      printf '%s\n' "$appop_mode" > "$appop_file"
    fi
  fi
  # only Android's own default is replaced: an «ignore», «deny» or «foreground» the owner (or the firmware) chose stays as it is
  if [ -s "$appop_file" ] && [ "$(tr -d '\r\n ' < "$appop_file")" = default ]; then
    "$PY" -I optimize/tv.py "appops set sa.urtv.home REQUEST_INSTALL_PACKAGES allow" || true
  fi   # APPOP-END

  # 1b. (KEEP_STOCK) A TV switched the old way gets back, once, what that switch turned off: the stock home, the setup wizard and the stock home's
  #     helpers, each one only if the journal says it was on before (never what the TV had off itself) and the TV says it is off now. The stock home
  #     and its helpers stay off when the person chose «تخلّص من واجهة المصنع» in the app (the app's own provider says so; if it does not answer,
  #     the stock home is left as it is and only the wizard comes back). Ours stays the HOME role. The mark stock-migrated.txt: never twice.
  MIGF="${URTV_RUN_DIR:-optimize/run}/stock-migrated.txt"
  stock_back() {
    local st sb wb spkg dis fac turn=() p after left=""
    st=$(jget state); sb=$(jget stock_before); wb=$(jget wizard_before); spkg=$(jget stock); spkg=${spkg%%/*}
    [ ! -s "$MIGF" ] || return 0
    case "$st" in done|restored) ;; *) return 0 ;; esac   # «switching» belongs to jrecover; no journal: nothing of ours was turned off
    { [ "$sb" = enabled ] || [ "$wb" = enabled ]; } || return 0
    dis=$("$PY" -I optimize/tv.py "pm list packages -d; echo D_END" 2> /dev/null | tr -d '\r') || dis=""
    grep -qx D_END <<< "$dis" || { echo "(Could not read which apps are off on the TV: what an older home switch turned off is checked on the next run.)"; return 0; }
    fac=$("$PY" -I optimize/tv.py "content query --uri content://sa.urtv.home.setupstate/factory 2> /dev/null" 2> /dev/null | tr -d '\r') || fac=""
    if grep -q 'off=1' <<< "$fac"; then fac=on; elif grep -q 'off=0' <<< "$fac"; then fac=off; else fac=unknown; fi
    if [ "$wb" = enabled ] && grep -qx "package:$WRAITH" <<< "$dis"; then turn+=("$WRAITH"); fi
    if [ "$sb" = enabled ] && [ "$fac" = off ]; then
      [ -z "$spkg" ] || ! grep -qx "package:$spkg" <<< "$dis" || turn+=("$spkg")
      while read -r p; do grep -qx "package:$p" <<< "$dis" && turn+=("$p"); done < <(grep -vE '^[[:space:]]*(#|$)' optimize/lists/home-replaced.txt | awk '{print $1}')
    elif [ "$sb" = enabled ] && [ -n "$spkg" ] && grep -qx "package:$spkg" <<< "$dis"; then
      left=" The stock home is still off: $([ "$fac" = on ] && echo "the person chose «تخلّص من واجهة المصنع» in the app (its «رجّع واجهة المصنع» brings it back)" || echo "the app did not say whether the person chose «تخلّص من واجهة المصنع», so it was left as it is (the next run asks again)")."
    fi
    if [ "${#turn[@]}" = 0 ]; then
      [ -n "$left" ] && { echo "${left# }"; [ "$fac" = unknown ] && return 0; }
      mkdir -p "$(dirname "$MIGF")"; echo "none $(date '+%Y-%m-%d %H:%M:%S')" > "$MIGF"; return 0
    fi
    printf '%s\n' "${turn[@]}" | awk '{print "pm enable " $1}' | "$PY" -I optimize/tv.py --batch > /dev/null \
      || { echo "!! Could not turn back on what an older home switch turned off (the TV did not answer): run the same command again."; return 1; }
    optimize/settle.sh mark 2> /dev/null || true
    after=$("$PY" -I optimize/tv.py "pm list packages -d; echo D_END" 2> /dev/null | tr -d '\r') || after=""
    grep -qx D_END <<< "$after" || { echo "!! Turned back on what an older home switch turned off, but the TV did not confirm it: run the same command again."; return 1; }
    for p in "${turn[@]}"; do
      if grep -qx "package:$p" <<< "$after"; then echo "!! The TV did not turn $p back on: run the same command again; if it says this again, report it (optimize/share.sh --preview --problem)."; return 1; fi
    done
    echo "Turned back on what an older home switch turned off (${turn[*]}): with them off some TVs cannot start. Nothing else was changed.$left"
    [ "$fac" = unknown ] && [ -n "$left" ] && return 0   # asked again next run
    mkdir -p "$(dirname "$MIGF")"; echo "done $(date '+%Y-%m-%d %H:%M:%S')" > "$MIGF"
  }
  if [ "$KEEP_STOCK" = 1 ]; then stock_back || exit 1; fi

  WIZARD_KEPT=no   # yes: the switch went on with the setup wizard left on (it owns the Wi-Fi, or the TV did not say who does)
  SAFE_ORDER=no     # yes: the network moved off the wizard after the person was asked: the wizard goes first (see switch_home)
  SAFE_STAGE=       # the step of the safe order in progress (an ADB drop before the stock home went off is undone, not retried)
  WIFI_BEFORE=; WIFI_NOW=
  # The TV's Wi-Fi, read only: «<connected> <saved>», connected yes|no|unknown, saved = how many networks are saved, or unknown.
  # No network name is kept or printed. Returns 1 when the TV did not answer.
  wifi_state() {
    local o st ls c n
    o=$("$PY" -I optimize/tv.py "cmd wifi status 2> /dev/null; echo W_END; cmd wifi list-networks 2> /dev/null; echo L_END" 2> /dev/null | tr -d '\r') || return 1
    grep -qx L_END <<< "$o" || return 1
    st=$(awk '/^W_END$/{exit} {print}' <<< "$o"); ls=$(awk '/^W_END$/{s=1; next} /^L_END$/{exit} s' <<< "$o")
    if grep -qi 'is connected to' <<< "$st"; then c=yes
    elif grep -qiE 'not connected|disconnected|wifi is disabled' <<< "$st"; then c=no
    else c=unknown; fi
    if grep -qi 'Network Id' <<< "$ls"; then n=$(grep -cE '^[[:space:]]*[0-9]+[[:space:]]' <<< "$ls" || true)
    elif grep -qi 'No networks' <<< "$ls"; then n=0
    else n=unknown; fi
    echo "$c $n"
  }
  wifi_say() { local c n; read -r c n <<< "$1"; if [ -z "$c" ]; then echo "no answer"; else echo "connected $c, saved networks $n"; fi; }
  # $1 before, $2 now: 0 when the Wi-Fi is as it was (still connected if it was, no saved network fewer, at least one)
  wifi_same() {
    local c0 n0 c1 n1
    read -r c0 n0 <<< "$1"; read -r c1 n1 <<< "$2"
    [ "$c0" != yes ] || [ "$c1" = yes ] || return 1
    [[ "$n1" =~ ^[0-9]+$ ]] && [[ "$n0" =~ ^[0-9]+$ ]] && [ "$n1" -ge "$n0" ] && [ "$n1" -ge 1 ]
  }
  # the stock home (and the wizard) back, now, not when the safety switch comes: a restart in between would stop that one. 0 only when the TV was read back so; else jback's codes
  stock_back() {
    local -x URTV_UNTIL=$(($(date +%s) + 180))
    printf '%s\n' "pm enable ${STOCK%%/*}" "pm enable $WRAITH" "cmd role add-role-holder --user 0 android.app.role.HOME ${STOCK%%/*}" \
      "cmd package set-home-activity --user 0 $STOCK" "input keyevent KEYCODE_HOME" | "$PY" -I optimize/tv.py --batch > /dev/null || return 1
    jback "${STOCK%%/*}"
  }
  # $1 (a component) is a home the person picked: not ours, not the stock one, not the wizard, the settings, Android's chooser or its bare FallbackHome (SetupEngine.realHome)
  their_home() {
    [[ "$1" =~ ^[A-Za-z0-9_.]+/[A-Za-z0-9_.]+$ ]] || return 1
    case "$1" in sa.urtv.*|"${STOCK%%/*}"/*|"$WRAITH"/*|*FallbackHome|*ResolverActivity|*ChooserActivity|android/*|com.android.*|com.google.android.permissioncontroller/*|com.google.android.packageinstaller/*|com.google.android.tv.settings/*|com.google.android.tvsettings/*|com.google.android.gms/*|com.google.android.gsf/*) return 1 ;; esac
  }
  THEIR_PICK=   # the home the person picked while the switch ended: kept through an ADB drop, so the retry never switches over it
  # only what the switch turned off goes on again; Home is not moved. Never returns 0: 17 when it is done, 1 when the TV did not answer
  their_stays() {
    printf '%s\n' "pm enable ${STOCK%%/*}" "pm enable $WRAITH" | "$PY" -I optimize/tv.py --batch > /dev/null || return 1
    jstate done; return 17
  }
  DIAG=
  home_diag() {   # why Home does not open ours: who holds the role, what Home resolves to, what is on screen after Home
    local holders res top
    holders=$("$PY" -I optimize/tv.py "cmd role get-role-holders --user 0 android.app.role.HOME 2> /dev/null" 2> /dev/null | tr -d '\r' | sed -n 1p) || holders=""
    res=$("$PY" -I optimize/tv.py "cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN" 2> /dev/null | tr -d '\r' | tail -n 1) || res=""
    top=$("$PY" -I optimize/tv.py "dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity'" 2> /dev/null | tr -d '\r' | sed -n 1p | sed 's/^ *//') || top=""
    DIAG="role holder: ${holders:-none}; Home resolves to: ${res:-unknown}; on screen after Home: ${top:-unknown}"
  }
  # an on-TV dialog (a Home chooser, a role request, a permission) is what is in front
  dialog_open() { grep -qE 'ResolverActivity|ChooserActivity|RequestRoleActivity|permissioncontroller|GrantPermissions' <<< "$1"; }

  # Steps 2-4 as one function, so an ADB drop in the middle (TCL G08: Wi-Fi fell during the batch) can be retried.
  # "verify" as $1: only step 4 (the switch is armed already and the batch may have run).
  # Returns 0: the new home is on screen and the switch is disarmed; 1: tv.py failed (connection lost);
  # 2: Home did not open the new launcher; 3: the safety switch fired first; (safe order) 11: the Wi-Fi was not the same
  # after the wizard went off; 12: the new home did not come up in front (both put back, the wizard on, the stock home never off).
  # COMMAND, sent so that the TV runs it only while the app still says ours may be the home (home_trusted, below)
  ours_if() { printf '%s' "if content query --uri content://sa.urtv.home.setupstate/home-trust 2> /dev/null | tr -d '\r' | grep -qE 'state=(PASSED|EXISTING)\$'; then $1; else echo HOME_NOT_TRUSTED; fi"; }
  switch_home() {
    local top res stepout ours=no _ wraith=no cmds alive disabled wok now front
    if [ "${1:-}" != verify ]; then
      SAFE_ORDER=no; SAFE_STAGE=
      # before anything is changed: does the wizard answer Home, and can it go without taking the Wi-Fi with it?
      if [ "$KEEP_STOCK" = 1 ]; then
        WIZARD_KEPT=yes   # KEEP_STOCK: the wizard stays on whoever owns the Wi-Fi; nothing to decide
      elif [ "$CAST_KEPT" = yes ]; then
        WIZARD_KEPT=yes   # never «listed»: the wizard is not in the batch, and the verify step's wraith_off leaves it on too
      elif wraith_answers_home; then
        # owned: the switch goes on with the wizard left on (the HOME role and set-home-activity choose ours, and the
        # check below and the safety switch catch a TV where it still wins). Stopping for good here blocked 13 of 39 setups on
        # 51b9680; now the person is asked once (step 0 above) and this run goes on either way.
        case "$(wifi_owner)" in
          owned) WIZARD_KEPT=yes
                 if [ -s "$ASKF" ]; then echo "The saved Wi-Fi network still belongs to the setup wizard (it was not forgotten and joined again in the TV's Settings): the wizard stays on, and the switch goes on without turning it off, as before."
                 else echo "The setup wizard answers Home and owns the saved Wi-Fi network: it is left on (the network stays), and the switch goes on without turning it off."; fi ;;
          other) wraith=listed
                 # the network moved off the wizard after the person was asked: the safe order (below), if the Wi-Fi can be read
                 if [ -s "$ASKF" ] && ! grep -q wifi-changed "$ASKF"; then
                   WIFI_BEFORE=$(wifi_state) || WIFI_BEFORE=""
                   if wifi_same "$WIFI_BEFORE" "$WIFI_BEFORE" && [ "${WIFI_BEFORE%% *}" != unknown ]; then
                     SAFE_ORDER=yes
                     echo "The saved Wi-Fi network no longer belongs to the setup wizard: the wizard goes first, then the Wi-Fi is checked, then the new home is started, and only then is the stock home turned off."
                   else
                     echo "The saved Wi-Fi network no longer belongs to the setup wizard, but the TV did not say what its Wi-Fi is now: switching the usual way."
                   fi
                 fi ;;
          *) WIZARD_KEPT=yes; echo "The setup wizard answers Home, but the TV did not say who owns its saved Wi-Fi: the wizard is left on, so the network is not lost." ;;   # (if Home then does not open ours, this TV keeps its own home: one plain result, rc 6)
        esac
      fi
      # 2. Arm the safety switch on the TV: it restores the stock home in 300 s unless we confirm (slow ADB needs time). A TV where the switch already fired
      #    first (the line «ADB was too slow», which leaves optimize/run/safety-slow) gets 900 s on the next try: the same command again fits it.
      SAFETY_S=300
      [ -f "${URTV_RUN_DIR:-optimize/run}/safety-slow" ] && SAFETY_S=900
      #    It carries a nonce (a marker of an older switch cannot disarm this one), and it must show it is alive before
      #    anything is changed. The journal records what the switch changes, to undo it if the TV restarts in the middle.
      local old_nonce role wiz stk
      old_nonce=$(jget nonce)
      NONCE="$(date +%s)-$$-$RANDOM"
      role=$("$PY" -I optimize/tv.py "cmd role get-role-holders --user 0 android.app.role.HOME 2> /dev/null" 2> /dev/null | tr -d '\r' | sed -n 1p) || role=""
      grep -qE '^[A-Za-z0-9_.]+$' <<< "$role" || role=""
      # a second run starts with ours as the holder: the earlier journal still knows who it was before
      if [ "$role" = sa.urtv.home ] || [ -z "$role" ]; then role=$(jget role_holder_before); fi
      if [ -z "$role" ]; then   # no role holder named (older Android, or the TV said nothing): the app that answers Home now is "who it was before"
        res=$("$PY" -I optimize/tv.py "cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN" 2> /dev/null | tr -d '\r' | tail -n 1) || res=""
        role=$(sed -n 's#^\([A-Za-z0-9_.]*\)/[A-Za-z0-9_.$]*$#\1#p' <<< "$res")
        [ -n "$res" ] || return 9   # nothing says who has Home: undoing the switch could not put the right app back
        # only the stock home counts as «before»: the chooser (android), the setup wizard or ours would send a restore to the wrong app
        [ "$role" = "${STOCK%%/*}" ] || role=""   # anything else: no one earlier is known, a restore goes to the stock home
      fi
      wiz=absent; stk=absent
      if disabled=$("$PY" -I optimize/tv.py "pm list packages -d" 2> /dev/null | tr -d '\r'); then
        grep -qx "package:$WRAITH" <<< "$disabled" && wiz=disabled || wiz=enabled
        grep -qx "package:${STOCK%%/*}" <<< "$disabled" && stk=disabled || stk=enabled
      fi
      [ "$wiz" != disabled ] || [ "$(jget wizard_before)" != enabled ] || wiz=enabled   # we turned it off in an earlier run
      [ "$stk" != disabled ] || [ "$(jget stock_before)" != enabled ] || stk=enabled
      jwrite "$NONCE" switching "$STOCK" "$role" "$wiz" "$stk"
      "$PY" -I optimize/tv.py --push-b64 optimize/deadman.sh /data/local/tmp/deadman.sh || return 1
      printf '%s\n' \
        "${old_nonce:+touch /data/local/tmp/home_ok.$old_nonce}" \
        "rm -f /data/local/tmp/home_ok /data/local/tmp/home_ok.$NONCE" \
        "for f in /data/local/tmp/home_ok.* /data/local/tmp/home_pid.* /data/local/tmp/home_hb.*; do case \$f in *.$NONCE|*.${old_nonce:-none}|*'*') ;; *) rm -f \$f ;; esac; done" \
        "if command -v setsid > /dev/null 2>&1; then setsid sh /data/local/tmp/deadman.sh $STOCK $SAFETY_S $NONCE < /dev/null > /dev/null 2>&1 & else nohup sh /data/local/tmp/deadman.sh $STOCK $SAFETY_S $NONCE < /dev/null > /dev/null 2>&1 & fi" \
        | grep . | "$PY" -I optimize/tv.py --batch || return 1
      # alive = its pid answers and its heartbeat is under 25 s old (it writes one every 10 s)
      alive=no
      for _ in 1 2 3 4 5; do
        sleep 2
        res=$("$PY" -I optimize/tv.py "p=\$(cat /data/local/tmp/home_pid.$NONCE 2> /dev/null); h=\$(cat /data/local/tmp/home_hb.$NONCE 2> /dev/null); if [ -n \"\$p\" ] && kill -0 \$p 2> /dev/null && [ -n \"\$h\" ] && [ \$((\$(date +%s) - h)) -le 25 ]; then echo WATCHDOG_ALIVE; else echo WATCHDOG_DEAD; fi") || return 1
        if grep -q WATCHDOG_ALIVE <<< "$res"; then alive=yes; break; fi
      done
      if [ "$alive" = yes ]; then
        echo "Safety switch armed and running: the stock home comes back by itself in 5 minutes unless the new home works."
      else
        # Seen on a TCL with Android 14: a background job started over ADB ends the moment the ADB session closes (setsid and nohup
        # did not help), so there is no safety switch on the TV itself. The switch is still checked and undone from this computer
        # (below), and the journal restores it on the next run if this computer stops in the middle. Not an error: it is the
        # protection every earlier install had.
        jsafety unavailable
        echo "This TV ends background jobs when the ADB session closes, so there is no safety switch on the TV itself. The switch is checked and undone from this computer, and the journal restores it on the next run."
      fi

      # 3. Switch: the HOME role (Android 10+; the classic set-home-activity for older sets and as a backup), then
      #    the setup app off, then the stock home (this order avoided the black screen).
      if [ "$SAFE_ORDER" = yes ]; then
        # The safe order (the one that held on a TCL G08 through three restarts; CleanYourTV, github.com/Gathin23/cleanyourtv, MIT):
        # a. the wizard off first, while the stock home still answers Home;
        SAFE_STAGE=wizard_off; jstep wizard_off
        "$PY" -I optimize/tv.py "pm disable-user --user 0 $WRAITH" > /dev/null || return 1
        optimize/settle.sh mark 2> /dev/null || true
        # b. the Wi-Fi still connected and the network still saved (read only; a few tries: Android removes a network in a few seconds);
        SAFE_STAGE=wifi_check; jstep wifi_check
        wok=no; now=""
        for _ in 1 2 3 4; do
          sleep 5
          now=$(wifi_state) || return 1
          if wifi_same "$WIFI_BEFORE" "$now"; then wok=yes; break; fi
        done
        if [ "$wok" != yes ]; then
          stock_back || return $?
          echo "wifi-changed $(date '+%Y-%m-%d %H:%M:%S')" >> "$ASKF"   # the next run keeps the wizard on (as before), never this order again
          WIFI_NOW=$now
          return 11
        fi
        # c. the new home started and confirmed in front («Status: ok» and on screen), the stock home still on;
        SAFE_STAGE=home_start; jstep home_start
        # 4.4 «ابدأ بـ»: the home opens the screensaver's chooser once on a TV that has not answered it, and this check wants the home in front:
        # answered «خلّه مثل ما هو» first (nothing changes; the person's start is `saver.sh start KEY`, docs/SETUP-PROMPT.md)
        shown=$(bash optimize/saver.sh show 2> /dev/null | tr -d '\r') || true
        if grep -q '^start: not asked yet' <<< "$shown"; then bash optimize/saver.sh start same > /dev/null 2>&1 || true; fi
        res=$("$PY" -I optimize/tv.py "am start -W -a android.intent.action.MAIN -c android.intent.category.HOME -n sa.urtv.home/.MainActivity") || return 1
        front=no
        if grep -qF 'Status: ok' <<< "$res" && ! grep -qi '^Error' <<< "$res"; then
          for _ in 1 2 3; do
            sleep 3
            top=$("$PY" -I optimize/tv.py "dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity|mFocusedApp'") || return 1
            if grep -q sa.urtv.home <<< "$top"; then front=yes; break; fi
          done
        fi
        if [ "$front" != yes ]; then
          DIAG="am start: $(tr -d '\r' <<< "$res" | grep -iE 'Status|Error' | sed -n 1,2p | tr '\n' ' ')"
          stock_back || return $?
          return 12
        fi
        # d. only then the stock home off, and the HOME role and the home activity ours.
        SAFE_STAGE=stock_off; jstep stock_off
        cmds=("$(ours_if "pm disable-user --user 0 ${STOCK%%/*}")"
              "$(ours_if "cmd role add-role-holder --user 0 android.app.role.HOME sa.urtv.home")"
              "$(ours_if "cmd package set-home-activity --user 0 sa.urtv.home/.MainActivity")"
              "am force-stop com.android.tv.settings"
              "input keyevent KEYCODE_HOME")
      elif [ "$KEEP_STOCK" = 1 ]; then
        # ours holds Home; the stock home, the wizard and the helpers are left as they are (nothing is turned off)
        jstep switch
        cmds=("$(ours_if "cmd role add-role-holder --user 0 android.app.role.HOME sa.urtv.home")"
              "$(ours_if "cmd package set-home-activity --user 0 sa.urtv.home/.MainActivity")"
              "$(ours_if "cmd package set-home-activity --user 0 sa.urtv.home/.MainActivity")"
              "am force-stop com.android.tv.settings"
              "input keyevent KEYCODE_HOME")
      else
        jstep switch
        cmds=("$(ours_if "cmd role add-role-holder --user 0 android.app.role.HOME sa.urtv.home")"
              "$(ours_if "cmd package set-home-activity --user 0 sa.urtv.home/.MainActivity")")
        [ "$wraith" != listed ] || cmds+=("pm disable-user --user 0 $WRAITH")
        cmds+=("$(ours_if "pm disable-user --user 0 ${STOCK%%/*}")"
               "$(ours_if "cmd package set-home-activity --user 0 sa.urtv.home/.MainActivity")"
               "am force-stop com.android.tv.settings"
               "input keyevent KEYCODE_HOME")
      fi
      stepout=$(printf '%s\n' "${cmds[@]}" | "$PY" -I optimize/tv.py --batch) || return 1
      optimize/settle.sh mark 2> /dev/null || true   # packages were disabled: Android writes the state ~10 s later
      printf '%s\n' "$stepout"
      # Nokia Streaming Box 8000 answers «This command is illegal» to pm disable-user for its own launcher: no switch there.
      # Put the stock home back as it was and stop the switch (4); nothing else of the setup depends on it.
      if grep -A2 -F "pm disable-user --user 0 ${STOCK%%/*}" <<< "$stepout" | grep -i 'illegal' > /dev/null; then
        stock_back || return $?   # it did not go through: the retry path decides
        return 4
      fi
    fi
    # 4. Verify Home really opens the new launcher (a few tries: a slow TV), then disarm the switch.
    jstep verify
    for _ in 1 2 3; do
      sleep 6
      top=$("$PY" -I optimize/tv.py "dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity'") || return 1
      if grep -q sa.urtv.home <<< "$top"; then ours=yes; break; fi
      "$PY" -I optimize/tv.py "input keyevent KEYCODE_HOME" > /dev/null || return 1
      # it took Home back after the switch: now it has to go (only if that cannot cost the Wi-Fi)
      if [ "$KEEP_STOCK" != 1 ] && [ "$wraith" = no ] && wraith_answers_home; then wraith=listed; wraith_off || true; fi
    done
    if [ "$ours" != yes ]; then
      # An on-TV dialog may be waiting for the person (a Home chooser, a role request): wait for the answer before anything is undone.
      if dialog_open "$top"; then
        echo "An on-TV dialog is open ($(sed 's/^ *//' <<< "$top" | head -c 120)). Ask the person, in Arabic, to choose «تلفزيونك» then «دائماً» or «السماح» with the remote. Waiting up to 40 seconds for the answer."
        for _ in 1 2 3 4 5 6 7 8; do
          sleep 5
          top=$("$PY" -I optimize/tv.py "dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity'") || return 1
          if grep -q sa.urtv.home <<< "$top"; then ours=yes; break; fi
          dialog_open "$top" || break
        done
      fi
    fi
    if [ "$ours" != yes ]; then
      # One more try before the stock home goes back: the role and the home activity again, then Home (some firmware only takes
      # it at the second ask).
      echo "Home did not open the new launcher: asking once more."
      printf '%s\n' "$(ours_if "cmd role add-role-holder --user 0 android.app.role.HOME sa.urtv.home")" \
        "$(ours_if "cmd package set-home-activity --user 0 sa.urtv.home/.MainActivity")" "input keyevent KEYCODE_HOME" | "$PY" -I optimize/tv.py --batch > /dev/null || return 1
      for _ in 1 2; do
        sleep 6
        top=$("$PY" -I optimize/tv.py "dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity'") || return 1
        if grep -q sa.urtv.home <<< "$top"; then ours=yes; break; fi
        "$PY" -I optimize/tv.py "input keyevent KEYCODE_HOME" > /dev/null || return 1
      done
    fi
    if [ "$ours" != yes ]; then
      home_diag   # the reason goes into the message below
      # now, not in 5 minutes: with the stock home off and the wizard on, a restart could leave the wizard's recovery screen as Home (seen on a TCL G07)
      stock_back || return $?   # NOT confirmed back: the retry path decides; never say «put back» then
      # the setup wizard had to stay on (it owns the Wi-Fi password) and Home still goes to the stock home: this TV keeps its own home
      [ "$WIZARD_KEPT" = yes ] && return 6
      return 2
    fi
    # 5. The TV took its yes back meanwhile (its rescue ran while this switch did), or does not give it any more: its own home goes back. The safety switch on the TV stays
    #    armed until that went through.
    home_trusted || { sleep 3; home_trusted; } || { stock_back || return $?; return 15; }
    "$PY" -I optimize/tv.py "touch /data/local/tmp/home_ok.$NONCE" || return 1
    # the switch may have fired already if ADB was very slow: then the stock home is back
    # an empty answer is «the TV did not say», not «Home is not ours»: asked again; only a real answer that is not ours means the switch fired
    res=""; for n in 1 2 3; do
      res=$("$PY" -I optimize/tv.py "cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN" 2> /dev/null | tr -d '\r' | grep -E '^[A-Za-z0-9_.]+/' | tail -n 1) || res=""
      [ -z "$res" ] || break
      sleep 3
    done
    if [ -z "$res" ]; then   # still nothing: the journal stays «switching» (not «restored»), so a later run or restore-home.sh looks again
      echo "!! The TV did not say what Home is now; the safety switch is already off. Press Home on the remote; if it is not the new launcher, run optimize/restore-home.sh."
      return 10   # its own code: ADB is up (it answered the touch), so this is not «ADB dropped» and nothing is retried
    fi
    if their_home "$res"; then THEIR_PICK=$res; their_stays || return $?; fi   # ours was confirmed, and somebody picked another home since: it stays
    grep -q sa.urtv.home <<< "$res" || { stock_back || return $?; return 3; }   # the safety switch fired, or the chooser or the wizard took Home: the stock home, checked
    jstate done
  }


  # Home is already ours and no switch was cut off: there is nothing to switch and nothing to protect (no safety switch, no journal)
  already=no
  res=$("$PY" -I optimize/tv.py "cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN" 2> /dev/null) || res=""
  if grep -q sa.urtv.home <<< "$res" && [ "$(jget state)" != switching ]; then
    already=yes
    echo "Home is already the new launcher: nothing to switch, so no safety switch is started."
  fi
  # 4.4 (R-593): may our home be this TV's home? The app says so (HomeTrust): only after its trial with the TV's own remote, or where it was the home before 4.4.
  # No clear yes (also an app that does not answer): the computer switches nothing; an adb key press proves nothing about the remote.
  # The TV may take its yes back while the switch runs (its own rescue): every command that gives us Home asks the TV again right before it, on the TV (ours_if), and the
  # switch ends with the question once more (switch_home, 5).
  home_trusted() {
    local s; s=$("$PY" -I optimize/tv.py "content query --uri content://sa.urtv.home.setupstate/home-trust 2> /dev/null" 2> /dev/null | tr -d '\r') || s=""
    grep -qE 'state=(PASSED|EXISTING)$' <<< "$s"
  }

  # R-560: a TV of optimize/lists/home-keep.txt (a remote that stops answering, a black screen or a boot that never ends while another app is the
  # default Home) keeps its own home: the switch is never made. Where ours holds Home already and works, it stays: Home is never handed to a stock
  # home nobody has seen open (4.4). The same list and rule as the setup on the TV (HomeKeep.listed; HomeKeep.PROPS is this command, to the letter).
  home_keep=no
  keep_props=$("$PY" -I optimize/tv.py "getprop ro.product.device; echo '|'; getprop ro.build.version.sdk; echo '|'; getprop ro.build.id; echo '|'; getprop ro.product.manufacturer; echo '|'; getprop ro.product.brand; echo '|'; getprop ro.product.model; echo '|'; getprop ro.board.platform; echo '|'; getprop ro.CVT_EN_COMMON_HOME_INTENT" 2> /dev/null | tr -d '\r\n') || keep_props=""
  if [ -n "$keep_props" ] && [ -f optimize/lists/home-keep.txt ]; then
    IFS='|' read -r _ ksdk _ <<< "$keep_props" || true
    keep_pkgs=$("$PY" -I optimize/tv.py "pm list packages" 2> /dev/null | tr -d '\r' | sed -n 's/^package://p') || keep_pkgs=""
    if KP="$keep_props" awk '
        BEGIN { n = split(ENVIRON["KP"], v, "|"); for (i = 1; i <= 8; i++) { gsub(/^[ \t]+|[ \t]+$/, "", v[i]); l[i] = tolower(v[i]) } }
        function sp(s) { gsub(/_/, " ", s); return s }
        function rule(e,   m, part, i, k, w, eq, ok) {
          m = split(e, part, "+")
          for (i = 1; i <= m; i++) {
            eq = index(part[i], "="); if (eq < 2 || eq == length(part[i])) return 0
            k = substr(part[i], 1, eq - 1); w = tolower(sp(substr(part[i], eq + 1))); ok = 0
            if (k == "maker") ok = (w == l[4] || w == l[5])
            else if (k == "device") ok = (w == sp(l[1]))
            else if (k == "sdk") ok = (w == l[2] "")
            else if (k == "model") ok = (index(sp(l[6]), w) == 1)
            else if (k == "board") ok = (w == sp(l[7]))
            else if (k == "cvte") ok = (w == l[8] "")
            else if (k == "app") ok = (substr(part[i], eq + 1) in have)
            if (!ok) return 0
          }
          return 1
        }
        FNR == NR { if ($0 != "") have[$0] = 1; next }
        /^[ \t]*(#|$)/ { next }
        index($1, "=") > 0 { if (rule($1)) hit = 1; next }
        { if (split($1, f, "@") == 3 && f[1] != "" && f[3] != "" && f[1] == v[1] && (f[2] "") == (v[2] "") && index(v[3], f[3]) == 1) hit = 1 }
        END { exit hit ? 0 : 1 }' <(printf '%s\n\n' "$keep_pkgs") optimize/lists/home-keep.txt; then home_keep=yes; fi
  fi
  if [ "$home_keep" = yes ] && [ "$already" = yes ]; then
    echo "Home stays with the new launcher: it was this TV's home before this model came into the list, and it works. Nothing was moved, turned on or turned off."
  fi

  # The switch ended another way than the cases below name (3: the safety switch fired first; or ADB dropped twice): the line is
  # worded from what is TRUE now, never assumed: who answers Home, whether the stock home is enabled, and the journal. «The safety
  # switch put the stock home back» only when Home answers with the stock home, it is enabled, and the journal says restored
  # (on 4.1 the old fixed line was printed while launcherx stayed disabled).
  home_stop_line() {
    local code=$1 res dis st spkg=${STOCK%%/*} stk=unknown who
    res=$("$PY" -I optimize/tv.py "cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN" 2> /dev/null | tr -d '\r' | grep -E '^[A-Za-z0-9_.]+/' | tail -n 1) || res=""
    if dis=$("$PY" -I optimize/tv.py "pm list packages -d; echo D_END" 2> /dev/null | tr -d '\r') && grep -qx D_END <<< "$dis"; then
      if grep -qx "package:$spkg" <<< "$dis"; then stk=disabled; else stk=enabled; fi
    fi
    st=$(jget state); who=${res%%/*}
    if [ -n "$spkg" ] && [ "$who" = "$spkg" ] && [ "$stk" = enabled ] && [ "$st" = restored ]; then
      mkdir -p "${URTV_RUN_DIR:-optimize/run}"; : > "${URTV_RUN_DIR:-optimize/run}/safety-slow"
      echo "!! The safety switch put the stock home back (ADB was too slow): Home answers with $spkg, it is enabled, and the journal says restored. Nothing is broken: run the same command again (it gives the switch 15 minutes this time)."
    elif [ "$who" = sa.urtv.home ]; then
      echo "!! The home switch did not finish its check (code $code), but Home answers with the new launcher now (the stock home is $stk, the journal says ${st:-nothing}). Run the same command again: it checks the switch and stops the safety switch."
    elif [ "$stk" = disabled ]; then
      echo "!! The home switch stopped half way (code $code): the stock home $spkg is still turned OFF and Home answers with ${res:-nothing} (the journal says ${st:-nothing}). Run optimize/restore-home.sh now (the TV on and on Wi-Fi), then the same command again."
    elif [ -n "$spkg" ] && [ "$who" = "$spkg" ] && [ "$stk" = enabled ]; then
      echo "!! The home switch stopped (code $code). The stock home is back: Home answers with $spkg and it is enabled (the journal says ${st:-nothing}). Nothing is broken: run the same command again."
    else
      echo "!! The home switch stopped (code $code) and the TV did not say enough to tell where Home is (Home: ${res:-no answer}; the stock home: $stk; the journal: ${st:-nothing}). Wait 5 minutes (a safety switch running on the TV puts the stock home back), press Home on the remote; if it is not the new launcher or the stock home, run optimize/restore-home.sh, then the same command again."
    fi
  }
  rc=0; if [ "$home_keep" = yes ] && [ "$already" = no ]; then rc=14; elif [ "$already" = yes ]; then :; elif [ "$stock_unreadable" = yes ]; then rc=8; elif [ -z "$STOCK" ]; then rc=7; elif ! home_trusted; then rc=15; else switch_home || rc=$?; fi
  if [ "$rc" = 1 ]; then   # ADB dropped: wait for the TV, see what Home is now, and go on or start the switch again
    back=no; last_hint=""
    until=$(($(date +%s) + 600))   # ten real minutes, with the time each try needs to connect
    for n in $(seq 60); do   # every 10 s; the same address and port as before (tv.py keeps the remembered one)
      [ "$(date +%s)" -lt "$until" ] || break
      if URTV_UNTIL=$until "$PY" -I optimize/tv.py "getprop ro.serialno" > /dev/null 2>&1; then back=yes; break; fi
      # every minute: if another device on the Wi-Fi now has ADB open, say so. Only a hint: the TV is never switched by itself.
      if [ $((n % 6)) = 0 ]; then
        hint=$(URTV_UNTIL=$until "$PY" -I optimize/tv.py --address-hint 2> /dev/null || true)
        if [ -n "$hint" ] && [ "$hint" != "$last_hint" ]; then echo "$hint"; last_hint=$hint; fi
      fi
      sleep 10
    done
    if [ "$back" = no ]; then
      echo "!! The TV did not come back within 10 minutes. Check it is on and on Wi-Fi: the safety switch restores the stock home."
      case "$SAFE_STAGE" in wizard_off|wifi_check)
        echo "   It stopped answering just after the setup wizard was turned off. If the TV is off its Wi-Fi, ask the person, in Arabic, to open the TV's Settings ← الشبكة, pick the network and type the password; never touch the Wi-Fi yourself. optimize/find-tv.sh if the address changed." ;;
      esac
      echo "   Then run the same command again."
      exit 1
    fi
    case "$SAFE_STAGE" in wizard_off|wifi_check|home_start)
      # the safe order is never picked up half way: the wizard and the stock home go back as they were, and the next run starts it again
      if jrestore; then
        echo "!! ADB dropped during the safe order of the home switch (at «$SAFE_STAGE», before the stock home was turned off): the setup wizard and the stock home were put back as they were. Check with the person that the TV is still on Wi-Fi, then run the same command again."
      else
        echo "!! ADB dropped during the safe order of the home switch (at «$SAFE_STAGE») and the put-back did not go through: run optimize/restore-home.sh when the TV answers."
      fi
      exit 1 ;;
    esac
    res=$("$PY" -I optimize/tv.py "cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN" 2> /dev/null) || res=""
    rc=0
    if [ -n "$THEIR_PICK" ]; then
      their_stays || rc=$?
    elif grep -q sa.urtv.home <<< "$res"; then
      echo "ADB dropped during the switch; the TV is back and the new home is already set: checking it"
      switch_home verify || rc=$?
    else
      echo "ADB dropped during the switch; the TV is back, trying the switch again"
      switch_home || rc=$?   # arms the switch again first
    fi
  fi
  home_skipped=0
  case "$rc" in
    0) rm -f "$ASKF"
       [ "$SAFE_ORDER" != yes ] || echo "The setup wizard is off and the Wi-Fi stayed connected with its network saved (checked after the wizard went off, before the stock home did)." ;;
    11) echo "!! The Wi-Fi was not the same after the setup wizard was turned off (before: $(wifi_say "$WIFI_BEFORE"); after: $(wifi_say "$WIFI_NOW")), so the home switch was stopped: the wizard is on again and the stock home is as it was. Ask the person, in Arabic, whether the TV is still on Wi-Fi; if not, they join it again in the TV's Settings ← الشبكة (never touch the Wi-Fi yourself). The next run keeps the wizard on, as before. Report it: optimize/share.sh --preview --problem."
        exit 1 ;;
    12) home_skipped=1
        echo "Home switch skipped: the new home did not come up in front when it was started ($DIAG), so the stock home was never turned off; the setup wizard is on again and the stock home is as it was. UrTV works as an app and as the screensaver. This is not an error, and trying again will not change it."
        echo "للشخص: تلفزيونك ما صار الشاشة الرئيسية في هذا التلفزيون، لكنه يشتغل من أيقونة «تلفزيونك» في صف التطبيقات."
        mkdir -p "${URTV_RUN_DIR:-optimize/run}"
        echo "Home switch: skipped, the new home did not start in front (open UrTV from its «تلفزيونك» tile in the apps row)" > "${URTV_RUN_DIR:-optimize/run}/home-skipped.txt" ;;
    4) home_skipped=1
       echo "Home switch skipped: this TV refuses to turn its own home screen off («This command is illegal», seen on a Nokia Streaming Box 8000). It keeps its own home; the stock home is back as it was. The screensaver and the rest of the setup work without it."
       mkdir -p "${URTV_RUN_DIR:-optimize/run}"
       echo "Home switch: skipped, this TV refuses to turn its own home screen off" > "${URTV_RUN_DIR:-optimize/run}/home-skipped.txt" ;;
    16) echo "!! The home switch was stopped, and the TV answers but its own home did not come to the front. Turn the TV's screen on, press Home on the remote, then run optimize/restore-home.sh. A safety switch that is still armed on the TV stays so."
        exit 1 ;;
    14) home_skipped=1
        echo "Home switch skipped: this TV keeps its own home screen (optimize/lists/home-keep.txt: on such TVs the remote stops answering, or the TV does not start well, while another app is the default Home, R-560). UrTV works as an app from its «تلفزيونك» tile and as the screensaver. This is not an error, and trying again will not change it."
        echo "للشخص: هذا التلفزيون يخرب فيه شيء مهم (الريموت أو التشغيل) إذا صارت شاشة غير شاشته هي الرئيسية، فتركنا شاشته الرئيسية كما هي. تلفزيونك يشتغل من أيقونة «تلفزيونك» في صف التطبيقات."
        mkdir -p "${URTV_RUN_DIR:-optimize/run}"
        echo "Home switch: skipped, this TV keeps its own home screen (its remote needs it, R-560; open UrTV from its «تلفزيونك» tile in the apps row)" > "${URTV_RUN_DIR:-optimize/run}/home-skipped.txt" ;;
    15) home_skipped=1
        echo "Home switch skipped: the TV's own home stays, because its remote has not been tested with UrTV yet, and only the TV itself can do that (with the remote in the person's hand). UrTV works as an app from its «تلفزيونك» tile and as the screensaver. This is not an error, and trying again from the computer will not change it. If the person wants UrTV as the home: on the TV, «إعداد تلفزيوني» › «ابدأ», which offers the test where the model allows it; then this command goes on."
        echo "للشخص: شاشة التلفزيون الأصلية بقيت كما هي. تلفزيونك يشتغل من أيقونة «تلفزيونك» في صف التطبيقات، وما يصير الشاشة الرئيسية إلا بعد تجربة الريموت من التلفزيون نفسه: «إعداد تلفزيوني» ثم «ابدأ»."
        mkdir -p "${URTV_RUN_DIR:-optimize/run}"
        echo "Home switch: skipped, the remote has not been tested with UrTV on this TV yet (open UrTV from its «تلفزيونك» tile in the apps row)" > "${URTV_RUN_DIR:-optimize/run}/home-skipped.txt" ;;
    17) home_skipped=1
        echo "Home switch: another home was picked on the TV while the switch ended (${THEIR_PICK%%/*}), so it stays, and what the switch had turned off is on again. UrTV works as an app from its «تلفزيونك» tile and as the screensaver. This is not an error."
        echo "للشخص: اخترت شاشة رئيسية ثانية، فتركناها لك. تلفزيونك يشتغل من أيقونة «تلفزيونك» في صف التطبيقات."
        mkdir -p "${URTV_RUN_DIR:-optimize/run}"
        echo "Home switch: skipped, another home was picked on the TV (open UrTV from its «تلفزيونك» tile in the apps row)" > "${URTV_RUN_DIR:-optimize/run}/home-skipped.txt" ;;
    10) exit 1 ;;   # the line was printed where it happened
    9) echo "!! Could not tell which app is the TV's home now, so the home was NOT switched (undoing it could not put the right one back). Run the same command again."
       exit 1 ;;
    8) echo "!! Could not read this TV's package list (it came back empty, or without the android package), so the home switch was not made and nothing was changed. Run the same command again."
       exit 1 ;;
    7) home_skipped=1
       echo "!! Could not tell which app is this TV's own home screen (the Google TV and Android TV launchers are not installed, and no single other app answers Home), so the home switch was not made and nothing was changed: the stock home could not be put back if the switch failed. UrTV works as an app and as the screensaver."
       mkdir -p "${URTV_RUN_DIR:-optimize/run}"
       echo "Home switch: skipped, could not tell which app is this TV's own home screen" > "${URTV_RUN_DIR:-optimize/run}/home-skipped.txt" ;;
    2|6) home_skipped=1   # every way a TV keeps its own home ends here: ONE plain result that is not an error, so nobody runs the launcher again and again
       if [ "$CAST_KEPT" = yes ]; then why="Its setup wizard holds the cast credentials (a Chromecast) and stays on so casting and the Google Home remote work, and with it on Home still goes to the stock home. optimize/dock.sh cast off makes our home the Home and gives casting up; optimize/dock.sh cast on brings casting back"
       elif [ "$KEEP_STOCK" = 1 ]; then why="The stock home and the setup wizard stay on (with them off some TVs cannot start), and this firmware still sends Home to its own launcher after the role and the home activity were asked twice"
       elif [ "$WIZARD_KEPT" = yes ]; then why="Its setup wizard must stay on to keep the saved Wi-Fi password, and Home still goes to the stock home"
       else why="Home did not open the new launcher after the role and the home activity were asked twice (some firmware pins Home to its own launcher)"; fi
       echo "Home switch skipped: this TV keeps its own home screen. $why ($DIAG). UrTV works as an app and as the screensaver; the stock home is back as it was. This is not an error, and trying again will not change it."
       # R-565 (report 840, a Xiaomi Google TV): on a Google TV this end is expected since 4.3 and the add-on is how Home opens ours; the line said only
       # «the tile», so the run stopped there. Said here, where it happens (docs/SETUP-PROMPT.md step 6); never on a Chromecast (dock.sh cast is its answer)
       if [ "${STOCK%%/*}" = com.google.android.apps.tv.launcherx ] && [ "$CAST_KEPT" != yes ]; then
         echo "Google TV (the stock home is launcherx): this is expected, the Home key goes to Google TV's home whatever the role says. Home opens UrTV through the add-on: optimize/install.sh addon, optimize/dock.sh extras-setup, optimize/dock.sh home-watch on, then optimize/check-home.sh (docs/SETUP-PROMPT.md, step 6). Do not run the launcher switch again and never turn launcherx off."
       fi
       echo "للشخص: تلفزيونك ما صار الشاشة الرئيسية في هذا التلفزيون، لكنه يشتغل من أيقونة «تلفزيونك» في صف التطبيقات."
       mkdir -p "${URTV_RUN_DIR:-optimize/run}"
       echo "Home switch: skipped, this TV keeps its own home screen (open UrTV from its «تلفزيونك» tile in the apps row)" > "${URTV_RUN_DIR:-optimize/run}/home-skipped.txt" ;;
    *) home_stop_line "$rc"   # 3 (the safety switch fired first) and anything unexpected: said from what the TV shows now
       exit 1 ;;
  esac
  if [ "$home_skipped" = 0 ] && [ "$home_keep" = yes ]; then   # ours was the home before the list knew this model: said above, nothing is turned off
    rm -f "${URTV_RUN_DIR:-optimize/run}/home-skipped.txt"
  elif [ "$home_skipped" = 0 ] && [ "$KEEP_STOCK" = 1 ]; then
    rm -f "${URTV_RUN_DIR:-optimize/run}/home-skipped.txt"
    echo "Launcher is home; the stock home and the setup wizard stay on (nothing was turned off). Press Home from inside an app to double-check."
  elif [ "$home_skipped" = 0 ]; then
    # 5. Only now: the stock home's helpers are dead weight (restore.sh brings them back).
    grep -vE '^[[:space:]]*(#|$)' optimize/lists/home-replaced.txt | awk '{print "pm disable-user --user 0 " $1}' \
      | "$PY" -I optimize/tv.py --batch > /dev/null || true
    optimize/settle.sh mark 2> /dev/null || true
    rm -f "${URTV_RUN_DIR:-optimize/run}/home-skipped.txt"
    echo "Launcher is home. Press Home from inside an app to double-check."
  fi
  # 4.4: the report written before this run keeps what the LAST home switch said: its «Home switch: skipped» line is rewritten on each
  # run, from home-skipped.txt (gone after a switch that worked), so a later run that made the switch does not leave «skipped» there
  rep="${URTV_RUN_DIR:-optimize/run}/report.md"
  if [ -f "$rep" ]; then
    skip_line=$(cat "${URTV_RUN_DIR:-optimize/run}/home-skipped.txt" 2> /dev/null || true)
    awk -v l="$skip_line" '
      /^Home switch: skipped/ { if (!done && l != "") print l; done = 1; next }
      { print }
      /^Home: / && !done && l != "" { print l; done = 1 }
      END { if (!done && l != "") print l }' "$rep" > "$rep.tmp" && mv "$rep.tmp" "$rep"
  fi
  echo "Undo everything: optimize/reset.sh"
fi

# 4.3.8: the apps of one release stay on one build. The rescue app (only a TV that has it; not every release carries it) is updated with the
# others (update_rescue), and a TV whose apps still differ is told so in Arabic (the Doctor found 15 of 60 TVs with home, screensaver and rescue on different builds).
if [ "$what" = saver ] || [ "$what" = launcher ] || [ "$what" = all ]; then
  [ "$what" != saver ] || update_rescue   # (with the home it was done right after the home)
  codes=""
  for pkg in sa.urtv.home sa.urtv.screensaver sa.urtv.rescue; do
    c=$("$PY" -I optimize/tv.py "dumpsys package $pkg 2> /dev/null | grep versionCode= | sed -n 1p" 2> /dev/null | sed -n 's/.*versionCode=\([0-9][0-9]*\).*/\1/p' | sed -n 1p) || c=""
    [ -z "$c" ] || codes="$codes $pkg=$c"
  done
  if [ "$(printf '%s\n' $codes | sed 's/.*=//' | sort -u | wc -l)" -gt 1 ]; then
    echo "تنبيه: تطبيقات تلفزيونك على نسخ مختلفة:$codes. شغّل optimize/install.sh all مرة ثانية؛ إذا بقي الاختلاف قل للشخص أن يحدّث من «تحديث تلفزيوني» في التلفزيون."
  fi
fi

# The report's «Versions:» line was written by run.sh before this install: say what is on the TV now, so run.sh's report
# and share.sh agree. (Only when the report exists; no report, nothing to correct.)
if [ "$what" != extras ] && [ -f "${URTV_RUN_DIR:-optimize/run}/report.md" ]; then
  rep="${URTV_RUN_DIR:-optimize/run}/report.md"
  # the name (4.0) and, from versionCode, the build: «4.0 (build 151)» (the report must say which build a TV runs)
  appver() {
    local o n b
    o=$("$PY" -I optimize/tv.py "dumpsys package $1 2> /dev/null | grep -e versionName -e versionCode= | sed -n 1,2p" 2> /dev/null | tr -d '\r') || o=""
    n=$(sed -n 's/.*versionName=//p' <<< "$o" | sed -n 1p | tr -d ' ')
    b=$(sed -n 's/.*versionCode=\([0-9][0-9]*\).*/\1/p' <<< "$o" | sed -n 1p)
    [ -z "$n" ] || n="$n${b:+ (build $b)}"
    printf '%s' "$n"
  }
  vs=$(appver sa.urtv.screensaver) || vs=""
  vh=$(appver sa.urtv.home) || vh=""
  if [ -n "$vs$vh" ]; then
    line="Versions: screensaver ${vs:-none}, home ${vh:-none}"
    if grep -q '^Versions:' "$rep"; then
      awk -v l="$line" '/^Versions:/ { print l; next } { print }' "$rep" > "$rep.tmp" && mv "$rep.tmp" "$rep"
    else
      printf '%s\n' "$line" >> "$rep"
    fi
  fi
fi

# #85: an app an older setup turned off, that keep.txt names since, stays off until something turns it on again: an update from the computer does (a full setup always did)
if [ "$what" = launcher ] || [ "$what" = all ]; then
  optimize/keep.sh || echo "!! install: the apps are updated, but the check of the protected features did not finish: run optimize/keep.sh again."
fi
