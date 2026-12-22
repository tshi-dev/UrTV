#!/bin/bash
# On a fake TV: the TV's own remote service, asked from the TV itself (RemoteProof.java). Everything it sees goes to remote-out/.
O=remote-out; mkdir -p $O; T=/data/local/tmp/rp; exec > >(tee $O/log.txt) 2>&1
adb shell getprop ro.build.version.release; adb shell pm list packages -f | grep -iE 'remote|katniss|gms' ; P=com.google.android.tv.remote.service
adb shell dumpsys package $P | grep -E 'versionName|enabled=|stopped=' | head -5
ports() { adb shell cat /proc/net/tcp /proc/net/tcp6 | grep -iE ':1942|:1943' ; }   # 6466 6467
echo "ports before:"; ports; adb shell ip -4 addr | grep inet
[ -n "$(ports)" ] || { adb shell am start-foreground-service -n $P/.RemoteService; adb shell am broadcast -a android.intent.action.BOOT_COMPLETED -p $P; sleep 15; echo "ports after a nudge:"; ports; adb shell dumpsys package $P | grep -iE 'service|receiver' -A3 | head -40; }
snap() { adb exec-out screencap -p > $O/$1.png; adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml > $O/$1.xml; }
ip=$(adb shell ip -4 -o addr | grep -v ' lo ' | sed -E 's/.*inet ([0-9.]+).*/\1/' | head -1 | tr -d '\r')
adb forward tcp:6466 tcp:6466; adb forward tcp:6467 tcp:6467
echo "== 6466 before any pairing"; timeout 10 openssl s_client -connect 127.0.0.1:6466 </dev/null 2>&1 | grep -vE '^[A-Za-z0-9+/=]{60,}' | head -25
echo "== the known good client, from outside through adb"; (timeout 120 python3 tester/remote/known.py > $O/known.txt 2>&1 &) ; for i in $(seq 40); do [ -e known-ready ] && break; sleep 1; done; sleep 3; snap known
python3 - $O/known.xml > known-code <<'P'
import re,sys
t=[s.replace(' ','') for s in re.findall(r' text="([^"]*)"',open(sys.argv[1],errors='replace').read())]; j=''.join(s for s in t if re.fullmatch('[0-9A-Fa-f]',s))
print(next((s for s in t if re.fullmatch('[0-9A-Fa-f]{6}',s)), j if len(j)==6 else ''))
P
touch known-go; for i in $(seq 60); do grep -q END $O/known.txt && break; sleep 1; done; cut -c1-300 $O/known.txt | tail -40
echo "== 6466 after a pairing"; timeout 10 openssl s_client -connect 127.0.0.1:6466 </dev/null 2>&1 | grep -vE '^[A-Za-z0-9+/=]{60,}' | head -25
n=0
for host in 127.0.0.1 $ip; do n=$((n+1))
  echo "===== $host"; adb shell "rm -rf $T; mkdir -p $T"; adb push remote-build/classes.dex $T/p.dex; adb push remote-build/me.p12 $T/me.p12
  adb shell "CLASSPATH=$T/p.dex app_process /system/bin RemoteProof $host $T" > $O/proof-$n.txt 2>&1 & pid=$!
  for i in $(seq 30); do adb shell ls $T/ready >/dev/null 2>&1 && break; kill -0 $pid 2>/dev/null || break; sleep 1; done; sleep 3; snap code-$n
  code=$(python3 - $O/code-$n.xml <<'P'
import re,sys
x=open(sys.argv[1],errors='replace').read(); t=re.findall(r' text="([^"]*)"',x)
w=[s.replace(' ','') for s in t]; j=''.join(s for s in w if re.fullmatch('[0-9A-Fa-f]',s))
print(next((s for s in w if re.fullmatch('[0-9A-Fa-f]{6}',s)), j if len(j)==6 else ''))
P
); echo "code read: ${code:-none}"
  [ -n "$code" ] && adb shell "echo $code > $T/code" || adb shell uiautomator dump /dev/tty | head -c 3000
  for i in $(seq 60); do grep -qE 'REMOTE READY|no start|FAILED' $O/proof-$n.txt && break; sleep 1; done
  if grep -q 'REMOTE READY' $O/proof-$n.txt; then
    foc() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml | grep -oE '<node[^>]*focused="true"[^>]*>' | grep -oE 'bounds="[^"]*"' | tail -1; }
    win() { adb shell dumpsys window | grep -m1 mCurrentFocus; }
    adb shell am start -W -n com.android.tv.settings/.MainSettings; sleep 4; echo "focus before: $(foc)"
    for k in 20 20; do adb shell "echo $k >> $T/keys"; sleep 2; echo "after down: $(foc)"; done
    vol() { adb shell cmd media_session volume --stream 3 --get 2>/dev/null | grep -i 'volume is'; }; vol; adb shell "echo 24 >> $T/keys"; sleep 2; echo "after volume up: $(vol)"
    win; adb shell "echo 23 >> $T/keys"; sleep 3; echo "after OK: $(win)"; snap ok-$n; adb shell "echo 4 >> $T/keys"; sleep 2; echo "after Back: $(win)"
    adb shell "echo 3 >> $T/keys"; sleep 4; echo "after Home: $(win)"; snap home-$n
  fi
  adb shell "echo end >> $T/keys"; sleep 2; kill $pid 2>/dev/null; cat $O/proof-$n.txt
done
adb shell dumpsys package $P | grep -iE 'INJECT_EVENTS|versionName'; adb shell getprop ro.build.type; adb shell getprop ro.build.tags; adb logcat -d | grep -iE 'remote.service|atvremote|polo|AtvRemote' | tail -400 > $O/logcat.txt; exit 0
