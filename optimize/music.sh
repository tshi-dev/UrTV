#!/usr/bin/env bash
# Control «تلاوة» (the Quran recitations and the radio, inside the home screen) from a computer over ADB.
#   optimize/music.sh status
#   optimize/music.sh reciters | stations
#   optimize/music.sh surah sudais 1       play a surah (1-114) by a reciter id
#   optimize/music.sh radio 0              a live station (0 = Saudi Quran Radio)
#   optimize/music.sh pause | resume | toggle | next | prev | stop
#   optimize/music.sh seek 10              forward 10 s (negative: back)
#   optimize/music.sh sleep 30             stop after 30 min (0 cancels)
#   optimize/music.sh adhan                the adhan: on/off, the voice, when the next one is
#   optimize/music.sh adhan now [voice|fajr]  play it right now (fajr: the voice chosen for Fajr)
#   optimize/music.sh adhan on | off
#   optimize/music.sh adhan voice 3        which recording plays at Dhuhr, Asr, Maghrib and Isha (1-21, but the four Fajr ones are for Fajr only)
#   optimize/music.sh adhan fajr-voice 10  «مؤذن الفجر»: the recording for Fajr (own = your own recording); default 10, «فجر الحرم المكي»
#   optimize/music.sh adhan short on|off   «أذان مختصر»: the adhan stops after its first minute with a 3-second fade (off by default)
#   optimize/music.sh adhan takbir on|off   «تكبير فقط» (off by default): only the opening takbir plays (about 14 seconds), with a 2-second fade; turns short off
#   optimize/music.sh adhan stopkey on|off   «إيقاف الأذان بأي زر» (ON by default): while the adhan plays, the first key press on the home screen or the
#                                          screensaver stops it and is consumed (it does not also open the focused app or move the focus); the
#                                          volume keys and Power are left alone, Home, Back, OK, the arrows, numbers and media keys all stop it.
#                                          Off: only OK on the adhan bar stops it. Inside other apps no key is caught. Only that adhan ends
#   optimize/music.sh adhan saver-only on|off   «الأذان على شاشة التوقف فقط» (off by default): the adhan plays only while the screensaver shows or our home is in front;
#                                          another app or an input in front gets none (the alarm is still judged once, and never made up)
#   optimize/music.sh adhan notice on|off  «تنبيه عند الأذان» (off by default): a 5-second notice «حان وقت صلاة العصر» at the prayer's time, shown even when the adhan
#                                          is off or skipped (saver-only); the status says what the last alarm did: adhan_alarm_last=
#   optimize/music.sh adhan saver-at on|off   «شاشة التوقف وقت الأذان» (off by default): at the prayer's time the screensaver starts, but only when our home is in
#                                          front (idle), never over another app or an input; the status's adhan_alarm_last= says saver=1 when it did
#   optimize/music.sh adhan stop           stop the adhan that is playing (nothing else)
#   optimize/music.sh adhan volume 60      the adhan's own volume, 0-100 (percent of the TV's maximum), or tv (the TV's volume as it is)
#   optimize/music.sh adhan add FILE       the person's own recording as the adhan («أذان من ملفي»): made small here (mono AAC, about
#                                          48 kbps, at most 5 minutes; needs ffmpeg on this computer), put on the TV, and made the voice.
#                                          One file only: a new one replaces it. It stays on the TV; nothing bundled, nothing sent anywhere
#   optimize/music.sh adhan voice own      use it again (voice 1-21 switches back); optimize/music.sh adhan own-clear removes it
#   optimize/music.sh adhan add --fajr FILE   a second recording of their own, for Fajr only («أذاني للفجر», 4.3); the other prayers keep theirs.
#                                          adhan fajr-voice own-fajr uses it again; adhan own-clear --fajr removes it
set -euo pipefail
cd "$(dirname "$0")/.."

if [ -z "${PY:-}" ]; then
  if [ -x optimize/venv/bin/python ]; then
    PY=optimize/venv/bin/python
  elif [ -x optimize/venv/Scripts/python.exe ]; then
    PY=optimize/venv/Scripts/python.exe
  else
    PY=python3
  fi
fi
tv() { "$PY" -I optimize/tv.py "$@"; }
# 4.4 beta 4: one prayer's sound and screen together: `adhan state fajr|dhuhr|asr|maghrib|isha both|sound|screen|none` (called from the `state)` of the adhan's words)
prayer_state() {   # $1 = state, $2 = the prayer, $3 = the state
  [ $# -eq 3 ] || usage
  local p s out
  case "$2" in fajr) p=0;; dhuhr) p=2;; asr) p=3;; maghrib) p=4;; isha) p=5;; *) usage;; esac
  case "$3" in both) s=0;; sound) s=1;; screen) s=2;; none) s=3;; *) usage;; esac
  out=$(tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.PRAYER_STATE --ei prayer $p --ei state $s")
  case "$out" in *saved*) echo "$2: $3.";; *) echo "Refused: the home app is older than 4.4 beta 4, or $3 is not both, sound, screen or none." >&2; exit 1;; esac
}

FFMPEG="${FFMPEG:-ffmpeg}"
FFPROBE="${FFPROBE:-ffprobe}"
OWN_STAGE=/data/local/tmp/urtv-own
OWN_MAX_SECONDS=300
OWN_MAX_BYTES=$((3 << 20))
OWN_WORK=
own_send() {   # $1 = the extras after -a ...ADHAN_OWN or VOICE; prints the receiver's answer; exit 1 on "error:"
  local out
  out=$(tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a $1" | sed -n '/data="/,$p' | sed '1s/.*data="//; $s/"$//')
  echo "$out"
  [[ "$out" != error:* ]]
}
own_add() {   # $1 = the person's file: made small, uploaded, kept by the app, made the voice; OWN_FAJR=1: the second recording, for Fajr (4.3 C16)
  local f=$1 work secs bytes sent note=
  [ -f "$f" ] || { echo "error: $f is not a file" >&2; exit 1; }
  if ! command -v "$FFMPEG" > /dev/null 2>&1; then
    echo "error: ffmpeg is needed on this computer to make the recording small enough for the TV (mono AAC, about 48 kbps, at most 5 minutes)." >&2
    echo "Install it (macOS: brew install ffmpeg; Windows: winget install ffmpeg; Linux: sudo apt install ffmpeg), then run the same command again." >&2
    exit 1
  fi
  work=$(mktemp -d)
  OWN_WORK=$work
  trap '[ -z "$OWN_WORK" ] || rm -rf "$OWN_WORK"' EXIT
  local af=()
  if command -v "$FFPROBE" > /dev/null 2>&1; then   # a recording longer than 5 minutes is cut there, with a short fade so it does not stop dead
    secs=$("$FFPROBE" -v error -show_entries format=duration -of csv=p=0 "$f" 2> /dev/null | sed -n 1p | cut -d. -f1 || true)
    if [[ "$secs" =~ ^[0-9]+$ ]] && [ "$secs" -gt "$OWN_MAX_SECONDS" ]; then
      af=(-af "afade=t=out:st=$((OWN_MAX_SECONDS - 4)):d=4")
      note="note: the recording is $((secs / 60)):$(printf %02d $((secs % 60))) long; the adhan is at most 5 minutes, so only the first 5:00 is kept."
    fi
  fi
  if ! "$FFMPEG" -nostdin -v error -y -i "$f" -map 0:a:0 -vn -sn -dn -map_metadata -1 -t "$OWN_MAX_SECONDS" -ac 1 ${af[@]+"${af[@]}"} \
      -c:a aac -b:a 48k -movflags +faststart "$work/own.m4a" 2> "$work/err.txt"; then
    echo "error: ffmpeg could not make an adhan of $f: $(tail -n 1 "$work/err.txt" 2> /dev/null)" >&2
    echo "(it must be an audio file, or a video with sound)" >&2
    exit 1
  fi
  [ -s "$work/own.m4a" ] || { echo "error: ffmpeg made nothing from $f (is there sound in it?)" >&2; exit 1; }
  bytes=$(wc -c < "$work/own.m4a" | tr -d ' ')
  [ "$bytes" -le "$OWN_MAX_BYTES" ] || { echo "error: the small copy is still $((bytes / 1024)) KB; the TV keeps at most $((OWN_MAX_BYTES >> 20)) MB" >&2; exit 1; }
  [ -z "$note" ] || echo "$note"
  echo "prepared $f: $((bytes / 1024)) KB"
  tv "mkdir -p $OWN_STAGE" > /dev/null
  tv --push-b64 "$work/own.m4a" "$OWN_STAGE/in.m4a" | tail -1
  # the shell streams it into the app (its folder is private); where this TV lacks `content write`, the app reads it itself
  tv "content write --uri content://sa.urtv.home.adhan/own-in < $OWN_STAGE/in.m4a" > /dev/null 2>&1 || true
  local fj=""; [ "${OWN_FAJR:-}" != 1 ] || fj=" --ez fajr true"
  sent=$(own_send "sa.urtv.home.ADHAN_OWN --es op add --ei size $bytes$fj" || true)
  case "$sent" in error:*)
    sent=$(own_send "sa.urtv.home.ADHAN_OWN --es op add --ei size $bytes$fj --es path $OWN_STAGE/in.m4a" || true) ;;
  esac
  tv "rm -f $OWN_STAGE/in.m4a" > /dev/null || true
  tv "rmdir $OWN_STAGE" > /dev/null 2>&1 || true
  case "$sent" in saved*) ;; *) echo "${sent:-error: no answer from the TV (is the home screen app installed and up to date?)}" >&2; exit 1 ;; esac
  echo "added $f: it is the adhan now (it stays on this TV only)"
  echo "$sent" | tail -n +2
}

usage() {
  cat <<'EOF'
Usage: optimize/music.sh <command> [arguments]

  status                  current player state (playing, source, position, error)
  reciters                reciter ids for `surah`
  stations                station indices for `radio`
  surah <id> <1-114>      play a surah, e.g. surah sudais 1
  radio <index>           play a live station, e.g. radio 0
  pause | resume | toggle | next | prev | stop
  seek <seconds>          jump forward/back (e.g. seek -10)
  sleep <minutes>         sleep timer; 0 cancels
  adhan [now [voice|fajr]]   the adhan: its state, play it now, on/off, or the voice
  adhan on | off
  adhan voice <1-21 | own>   (not the Fajr recordings 10, 13, 17, 20)
  adhan fajr-voice <1-21 | own>
  adhan short on | off
  adhan saver-only on | off   the adhan plays only over the screensaver or our home (default off)
  adhan saver-at on | off   the screensaver starts at the prayer's time when our home is in front (default off)
  adhan notice on | off   a 5-second notice with the prayer's name at its time (default off)
  adhan takbir on | off   only the opening takbir plays, then a fade (default off; turns short off)
  adhan prayer <fajr|dhuhr|asr|maghrib|isha> <general|silent|own|own_fajr|1-21>   «أذان كل صلاة»: that prayer's sound (default general)
  adhan friday on | off   «أذان الجمعة»: a Dhuhr set silent is heard on Fridays (default off)
  adhan quiet off | <HH:MM> <HH:MM> [heard|fajr|silent]   «ساعات الهدوء»: no dua or reminder then; the adhan in it (default heard)
  adhan stopkey on | off  any key stops the adhan while it plays (default on; off: only OK on the adhan bar)
  adhan stop              stop the adhan that is playing
  adhan volume <0-100|tv> «مستوى صوت الأذان»: percent of the TV's maximum, or tv (the TV's volume as it is)
  adhan screen <fajr|dhuhr|asr|maghrib|isha> on|off   that prayer shows on the screen (the bar before and after its adhan, «تنبيه عند الأذان»): on by default; its sound is `adhan prayer <name> silent`
  adhan state <fajr|dhuhr|asr|maghrib|isha> both|sound|screen|none   a prayer's sound and screen together: «صوت وشاشة» / «صوت فقط» / «شاشة فقط» / «لا شيء»
  adhan prayer-volume <fajr|dhuhr|asr|maghrib|isha> <general|tv|0-100>   that prayer's own level (default general)
  adhan maghrib on | off        before Maghrib: a line in the last ten minutes, and at its minute what plays is paused (default off)
  adhan maghrib <count|hush|back> on | off   its three parts: the line, the quiet, and that what we paused goes on after it
  adhan iqama <off|chime|aN>    «صوت الإقامة» at the iqama (default off; aN: a sound of «صوتياتي», its number in audio_ids= of music.sh adhan)
  adhan iqama-volume <10-100>   its volume (default 30)
  adhan iqama-notice on | off   «تنبيه الإقامة»: a notice at the iqama, over other apps as the kick-off one (default off)
  adhan add <file>        your own recording as the adhan (needs ffmpeg here); adhan own-clear removes it
EOF
  exit 2
}

command="${1:-}"
[ -n "$command" ] || usage
shift || true

case "$command" in
  status)
    [ $# -eq 0 ] || usage
    out=$(tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.GET_PLAYER")
    data=$(printf '%s\n' "$out" | sed -n 's/.*data="\(.*\)"/\1/p' | tail -n 1)
    if [ -z "$data" ]; then
      echo "No status from sa.urtv.home. Is the app installed and the TV reachable?" >&2
      exit 1
    fi
    printf '%s\n' "$data"
    ;;

  reciters|stations)
    [ $# -eq 0 ] || usage
    # the list the INSTALLED app plays from (its own assets: `radio N` counts in it), else this folder's copy (a checkout older than the TV's app can
    # have fewer stations: the tester's had 11 of the app's 13)
    apk=$(tv "pm path sa.urtv.home" 2> /dev/null | sed -n 1p | sed 's/^package://' | tr -d '\r') || apk=""
    onTv=""
    if [ -n "$apk" ]; then onTv=$(tv "unzip -p $apk assets/quran/$command.json" 2> /dev/null | tr -d '\r' || true); fi
    ONTV="$onTv" "$PY" - "$command" <<'PY'
import json, os, pathlib, sys
sys.stdout.reconfigure(encoding="utf-8")
which = sys.argv[1]
path = pathlib.Path("android/launcher/src/main/assets/quran") / (which + ".json")
try:
    data = json.loads(os.environ.get("ONTV", "")).get(which) or None
except ValueError:
    data = None
if data is None:
    data = json.loads(path.read_text(encoding="utf-8"))[which]
for i, item in enumerate(data):
    if which == "reciters":
        print(f'{i}\t{item["id"]}\t{item["name"]}')
    else:
        print(f'{i}\t{item["name"]}')
PY
    ;;

  surah)
    [ $# -eq 2 ] || usage
    reciter=$1
    surah=$2
    case "$reciter" in ''|*[!a-z]*) echo "Reciter id must be lowercase letters; run: optimize/music.sh reciters" >&2; exit 2;; esac
    case "$surah" in ''|*[!0-9]*) usage;; esac
    { [ "$surah" -ge 1 ] && [ "$surah" -le 114 ]; } || { echo "Surah must be 1-114." >&2; exit 2; }
    tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.PLAY_SURAH --es reciter $reciter --ei surah $surah" > /dev/null
    echo "Playing surah $surah by $reciter."
    ;;

  radio)
    [ $# -eq 1 ] || usage
    station=$1
    case "$station" in ''|*[!0-9]*) usage;; esac
    tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.PLAY_RADIO --ei station $station" > /dev/null
    echo "Playing station $station."
    ;;

  pause|resume|toggle|next|prev|stop)
    [ $# -eq 0 ] || usage
    action=$(printf '%s' "$command" | tr '[:lower:]' '[:upper:]')
    tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.$action" > /dev/null
    echo "$action sent."
    ;;

  seek)
    [ $# -eq 1 ] || usage
    seconds=$1
    case "$seconds" in ''|*[!0-9-]*) usage;; esac
    digits=${seconds#-}
    case "$digits" in ''|*[!0-9]*) usage;; esac
    ms=$((seconds * 1000))
    tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.SEEK_BY --ei delta $ms" > /dev/null
    echo "Seek ${seconds}s."
    ;;

  sleep)
    [ $# -eq 1 ] || usage
    minutes=$1
    case "$minutes" in ''|*[!0-9]*) usage;; esac
    tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.SLEEP --ei minutes $minutes" > /dev/null
    if [ "$minutes" -eq 0 ]; then echo "Sleep timer cancelled."; else echo "Stopping in $minutes min."; fi
    ;;

  adhan)
    what="${1:-state}"
    case "$what" in
      state)
        if [ $# -gt 1 ]; then prayer_state "$@"; exit 0; fi   # 4.4 beta 4: `adhan state <prayer> <state>` is the per-prayer state, `adhan state` alone the status (the second `state)` below was never reached)
        out=$(tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.GET_PLAYER")
        data=$(printf '%s\n' "$out" | sed -n 's/.*data="\(.*\)"/\1/p' | tail -n 1)
        [ -n "$data" ] || { echo "No status from sa.urtv.home. Is the app installed and the TV reachable?" >&2; exit 1; }
        printf '%s\n' "$data" | tr '|' '\n' | grep -E '^(adhan=|voice=|fajr_voice=|prayer_sound=|prayer_screen=|quiet=|friday_dhuhr=|adhan_short=|adhan_takbir=|adhan_stopkey=|adhan_saver_only=|adhan_saver_at=|adhan_notice=|adhan_alarm_last=|adhan_live=|adhan_volume=|adhan_volume_tv=|prayer_volume=|maghrib=|iqama=|audio_ids=|adhan_exact=|adhan_next|adhan_last|source=|playing=)'
        own=$(printf '%s\n' "$data" | tr '|' '\n' | sed -n 's/^own_bytes=//p')
        if [ "${own:-0}" -gt 0 ] 2> /dev/null; then
          echo "own=$((own / 1024)) KB (your own recording; adhan voice own uses it, adhan own-clear removes it)"
        else
          echo "own=none (adhan add FILE puts your own recording on the TV)"
        fi
        ;;
      add)
        if [ $# -eq 3 ] && [ "$2" = --fajr ]; then OWN_FAJR=1 own_add "$3"; exit 0; fi   # 4.3 C16: a second recording, for Fajr only
        [ $# -eq 2 ] || usage
        own_add "$2"
        ;;
      own-clear)
        if [ $# -eq 2 ] && [ "$2" = --fajr ]; then
          own_send "sa.urtv.home.ADHAN_OWN --es op clear-fajr" || exit 1
          echo "Your Fajr recording is removed."
          exit 0
        fi
        [ $# -eq 1 ] || usage
        own_send "sa.urtv.home.ADHAN_OWN --es op clear" || exit 1
        echo "Your own recordings are removed."
        ;;
      now)
        [ $# -le 2 ] || usage
        if [ $# -eq 2 ] && [ "$2" = fajr ]; then
          tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.ADHAN --ez fajr true" > /dev/null
        elif [ $# -eq 2 ]; then
          voice=$2
          case "$voice" in ''|*[!0-9]*) usage;; esac
          tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.ADHAN --ei voice $voice" > /dev/null
        else
          tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.ADHAN" > /dev/null
        fi
        echo "Adhan playing."
        ;;
      on|off)
        [ $# -eq 1 ] || usage
        action=$(printf '%s' "$what" | tr '[:lower:]' '[:upper:]')
        tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.ADHAN_$action" > /dev/null
        echo "Automatic adhan $what."
        ;;
      voice)
        [ $# -eq 2 ] || usage
        voice=$2
        [ "$voice" != own ] || voice=0
        case "$voice" in ''|*[!0-9]*) usage;; esac
        { [ "$voice" -le 21 ] && { [ "$voice" -ge 1 ] || [ "$2" = own ]; }; } || { echo "The voice is 1-21, or own." >&2; exit 2; }
        case "$voice" in 10|13|17|20) echo "Voice $voice is a Fajr recording: it plays at Fajr only. Use: optimize/music.sh adhan fajr-voice $voice" >&2; exit 2;; esac
        own_send "sa.urtv.home.VOICE --ei voice $voice" > /dev/null || { echo "There is no recording of your own on the TV yet (optimize/music.sh adhan add FILE)." >&2; exit 1; }
        if [ "$voice" -eq 0 ]; then echo "Adhan voice: your own recording."; else echo "Adhan voice $voice."; fi
        ;;
      fajr-voice)
        [ $# -eq 2 ] || usage
        voice=$2
        if [ "$voice" = own-fajr ]; then   # 4.3 C16: the second recording
          own_send "sa.urtv.home.FAJR_VOICE --ei voice 100" > /dev/null || { echo "There is no Fajr recording of your own on the TV yet (optimize/music.sh adhan add --fajr FILE)." >&2; exit 1; }
          echo "Fajr voice: your own Fajr recording."
          exit 0
        fi
        [ "$voice" != own ] || voice=0
        case "$voice" in ''|*[!0-9]*) usage;; esac
        { [ "$voice" -le 21 ] && { [ "$voice" -ge 1 ] || [ "$2" = own ]; }; } || { echo "The voice is 1-21, or own." >&2; exit 2; }
        own_send "sa.urtv.home.FAJR_VOICE --ei voice $voice" > /dev/null || { echo "There is no recording of your own on the TV yet (optimize/music.sh adhan add FILE)." >&2; exit 1; }
        if [ "$voice" -eq 0 ]; then echo "Fajr voice: your own recording."; else echo "Fajr voice $voice."; fi
        ;;
      short)
        [ $# -eq 2 ] || usage
        case "$2" in on) flag=true;; off) flag=false;; *) usage;; esac
        tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.ADHAN_SHORT --ez on $flag" > /dev/null
        if [ "$flag" = true ]; then echo "Short adhan on: it stops after its first minute."; else echo "Short adhan off: the whole adhan plays."; fi
        ;;
      friday)
        [ $# -eq 2 ] || usage
        case "$2" in on) flag=true;; off) flag=false;; *) usage;; esac
        tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.FRIDAY_DHUHR --ez on $flag" > /dev/null
        if [ "$flag" = true ]; then echo "Friday adhan on: a silent Dhuhr is heard on Fridays."; else echo "Friday adhan off."; fi
        ;;
      quiet)
        if [ "${2:-}" = off ] && [ $# -eq 2 ]; then
          tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.QUIET --ez on false" > /dev/null; echo "Quiet hours off."
        else
          { [ $# -eq 3 ] || [ $# -eq 4 ]; } || usage
          for t in "$2" "$3"; do case "$t" in [01][0-9]:[0-5][0-9]|2[0-3]:[0-5][0-9]) ;; *) usage;; esac; done
          hm() { h=${1%%:*}; m=${1##*:}; h=${h#0}; m=${m#0}; echo $(( ${h:-0} * 60 + ${m:-0} )); }
          from=$(hm "$2"); to=$(hm "$3")
          case "${4:-heard}" in heard) a=0;; fajr) a=1;; silent) a=2;; *) usage;; esac
          tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.QUIET --ez on true --ei from $from --ei to $to --ei adhan $a" > /dev/null
          echo "Quiet hours $2 to $3: no dua or reminder; the adhan: ${4:-heard}."
        fi
        ;;
      prayer)
        [ $# -eq 3 ] || usage
        case "$2" in fajr) p=0;; dhuhr) p=2;; asr) p=3;; maghrib) p=4;; isha) p=5;; *) usage;; esac
        case "$3" in general) c="";; silent|own|own_fajr) c="$3";; *[!0-9]*|'') usage;; *) c="v$3";; esac
        out=$(tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.PRAYER_SOUND --ei prayer $p --es choice '$c'")
        case "$out" in *saved*) echo "$2: ${3}.";; *) echo "Refused: $3 is not a sound for $2 (a Fajr recording is for Fajr only)." >&2; exit 1;; esac
        ;;
      takbir)
        [ $# -eq 2 ] || usage
        case "$2" in on) flag=true;; off) flag=false;; *) usage;; esac
        tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.ADHAN_TAKBIR --ez on $flag" > /dev/null
        if [ "$flag" = true ]; then echo "Takbir only on: just the opening takbir plays, then a fade (short adhan is off)."; else echo "Takbir only off."; fi
        ;;
      stopkey)
        [ $# -eq 2 ] || usage
        case "$2" in on) flag=true;; off) flag=false;; *) usage;; esac
        tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.ADHAN_STOPKEY --ez on $flag" > /dev/null
        if [ "$flag" = true ]; then echo "Any key stops the adhan while it plays, on the home screen and the screensaver (the volume keys and Power are left alone)."; else echo "Only OK on the adhan bar stops the adhan."; fi
        ;;
      saver-only)
        [ $# -eq 2 ] || usage
        case "$2" in on) flag=true;; off) flag=false;; *) usage;; esac
        tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.ADHAN_SAVERONLY --ez on $flag" > /dev/null
        if [ "$flag" = true ]; then echo "Saver-only on: the adhan plays only over the screensaver or our home screen."; else echo "Saver-only off: the adhan plays whatever is in front."; fi
        ;;
      saver-at)
        [ $# -eq 2 ] || usage
        case "$2" in on) flag=true;; off) flag=false;; *) usage;; esac
        tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.ADHAN_SAVERAT --ez on $flag" > /dev/null
        if [ "$flag" = true ]; then echo "Screensaver at the adhan on: it starts at each prayer's time, only when our home screen is in front."; else echo "Screensaver at the adhan off."; fi
        ;;
      notice)
        [ $# -eq 2 ] || usage
        case "$2" in on) flag=true;; off) flag=false;; *) usage;; esac
        tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.ADHAN_NOTICE --ez on $flag" > /dev/null
        if [ "$flag" = true ]; then echo "Notice on: a 5-second «حان وقت صلاة …» at each prayer's time, even when the adhan is off or skipped."; else echo "Notice off."; fi
        ;;
      stop)
        [ $# -eq 1 ] || usage
        tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.STOP_ADHAN" > /dev/null
        echo "Adhan stopped (if one was playing)."
        ;;
      volume)
        [ $# -eq 2 ] || usage
        percent=$2
        if [ "$percent" = tv ]; then
          tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.ADHAN_VOLUME --ez tv true" > /dev/null
          echo "Adhan volume: the TV's volume as it is."
        else
          case "$percent" in ''|*[!0-9]*) usage;; esac
          { [ "$percent" -ge 0 ] && [ "$percent" -le 100 ]; } || { echo "The adhan volume is 0-100, or tv." >&2; exit 2; }
          tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.ADHAN_VOLUME --ei percent $percent" > /dev/null
          echo "Adhan volume $percent%."
        fi
        ;;
      maghrib)   # 4.5: what it does, off until somebody turns it on
        case "$#:$2:${3:-}" in
          2:on:) extra="--ez on true";; 2:off:) extra="--ez on false";;
          3:count:on|3:hush:on) extra="--ez $2 true";; 3:count:off) extra="--ez count false";; 3:hush:off) extra="--ez hush false --ez back false";;
          3:back:on) extra="--ez back true";; 3:back:off) extra="--ez back false";;
          *) usage;;
        esac
        out=$(tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.MAGHRIB $extra")
        case "$out" in *saved*) printf '%s\n' "$out" | grep '^maghrib=';; *) printf '%s\n' "$out" | grep -o 'error: [^"]*' >&2 || echo "Refused: the home app is older than 4.5." >&2; exit 1;; esac
        ;;
      iqama|iqama-volume|iqama-notice)
        [ $# -eq 2 ] || usage
        case "$1:$2" in
          iqama:off) extra="--es sound ''";;
          iqama:chime) extra="--es sound chime";;
          iqama:a[0-9]*) case "${2#a}" in *[!0-9]*) usage;; esac; extra="--es sound $2";;
          iqama-volume:*) case "$2" in ''|*[!0-9]*) usage;; esac; extra="--ei volume $2";;
          iqama-notice:on) extra="--ez notice true";;
          iqama-notice:off) extra="--ez notice false";;
          *) usage;;
        esac
        out=$(tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.IQAMA $extra")
        case "$out" in *saved*) printf '%s\n' "$out" | grep '^iqama=';; *) echo "Refused: the home app is older than 4.4, or $2 is not a choice for $1 (aN must be in audio_ids=; the volume is 10-100)." >&2; exit 1;; esac
        ;;
      screen)
        [ $# -eq 3 ] || usage
        case "$2" in fajr) p=0;; dhuhr) p=2;; asr) p=3;; maghrib) p=4;; isha) p=5;; *) usage;; esac
        case "$3" in on) on=true;; off) on=false;; *) usage;; esac
        out=$(tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.PRAYER_SCREEN --ei prayer $p --ez on $on")
        case "$out" in *saved*) echo "$2: screen $3.";; *) echo "Refused: the home app is older than 4.4 beta 4, or $3 is not on or off." >&2; exit 1;; esac
        ;;
      prayer-volume)
        [ $# -eq 3 ] || usage
        case "$2" in fajr) p=0;; dhuhr) p=2;; asr) p=3;; maghrib) p=4;; isha) p=5;; *) usage;; esac
        case "$3" in general) c="";; tv) c=tv;; *[!0-9]*|'') usage;; *) [ "$3" -le 100 ] || usage; c="$3";; esac
        out=$(tv "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.PRAYER_VOLUME --ei prayer $p --es choice '$c'")
        case "$out" in *saved*) echo "$2: ${3}.";; *) echo "Refused: the home app is older than 4.4, or $3 is not general, tv or 0-100." >&2; exit 1;; esac
        ;;
      *)
        usage
        ;;
    esac
    ;;

  help|-h|--help)
    usage
    ;;
  *)
    usage
    ;;
esac
