cd /c/UrTV-next-tmp; export PY=/c/UrTV/optimize/venv/Scripts/python.exe PYTHONUTF8=1 LC_ALL=C.UTF-8
T="$PY optimize/tv.py"; P=/c/UrTV/optimize/run/perf; LOG=$P/progress.txt
A11Y_ORIG='sa.urtv.extras/sa.urtv.home.ExtrasA11yService'
sv() { bash optimize/saver.sh "$@" >/dev/null 2>&1; }
curtop() { $T "top -b -n2 -d1 -m 12" 2>&1 | awk '/^Tasks:/{blk=""} {blk=blk $0 "\n"} END{printf "%s",blk}'; }
gfx() { $T "dumpsys gfxinfo sa.urtv.home reset >/dev/null; $(for i in $(seq 1 10); do echo -n 'input keyevent KEYCODE_DPAD_RIGHT; sleep 0.2; input keyevent KEYCODE_DPAD_LEFT; sleep 0.2; '; done) true; dumpsys gfxinfo sa.urtv.home | grep -E 'Total frames rendered|Janky frames:|90th percentile|99th percentile'" 2>&1; }
case_run() { # name, steady(0/1)
  N=$1; D=$P/$N; mkdir -p $D; echo "$(date +%T) case $N reboot" >> $LOG
  $T "settings put system screen_off_timeout 3600000" >/dev/null 2>&1
  $T "reboot" >/dev/null 2>&1; sleep 50
  UP=""; for i in $(seq 1 30); do UP=$($T "cat /proc/uptime" 2>/dev/null | awk '{print $1}'); case "$UP" in [0-9]*) break;; esac; UP=""; sleep 8; done
  echo "adb_up_uptime_s=$UP" > $D/boot.txt
  $T "input keyevent KEYCODE_WAKEUP; input keyevent KEYCODE_HOME; getprop sys.boot_completed; logcat -b events -d | grep -E 'boot_progress_(system_run|ams_ready|enable_screen)|am_activity_launch_time.*sa.urtv.home' | cut -c1-170" >> $D/boot.txt 2>&1
  $T "logcat -d | grep -E 'Displayed sa.urtv' | cut -c1-170" >> $D/boot.txt 2>&1
  S0=$(date +%s)
  for k in $(seq 0 18); do
    el=$(( $(date +%s) - S0 ))
    { echo "== t+${el}s"; curtop; $T "dumpsys meminfo -s | grep -E 'Total RAM|Free RAM|Used RAM|Lost RAM|ZRAM'" 2>&1; } > $D/s$(printf %02d $k).txt
    if [ $k = 3 ] || [ $k = 6 ] || [ $k = 12 ]; then gfx > $D/gfx-at-t$k.txt; fi
    sleep 4
  done
  $T "dumpsys alarm | grep -c sa.urtv; dumpsys jobscheduler | grep -c sa.urtv" > $D/wakeups.txt 2>&1
  if [ "$2" = 1 ]; then
    now=$(( $(date +%s) - S0 )); [ $now -lt 600 ] && sleep $((600-now))
    gfx > $D/gfx-steady-10min.txt; curtop > $D/top-steady.txt
  fi
  echo "$(date +%T) case $N done" >> $LOG
}
: > $LOG
case_run base1 0
case_run base2 0
case_run base3 1
# a) accessibility off
$T "settings put secure enabled_accessibility_services \"\"" >/dev/null 2>&1
case_run a11y_off 0
$T "settings put secure enabled_accessibility_services $A11Y_ORIG" >/dev/null 2>&1
# b) cards none + plain look
sv home-card none; sv look clean
case_run cards_none_plain_look 0
sv home-card stocks; sv look graphite
$T "settings put system screen_off_timeout 45000; input keyevent KEYCODE_HOME" >/dev/null 2>&1
echo "ALLDONE $(date +%T)" >> $LOG
