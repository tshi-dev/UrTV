"""R-560: optimize/diag-remote.sh (the TCL Percee remote) against a made-up TV. It must only read, except the Home: UrTV, then the TV's own home,
then back to whoever had Home at the start; nothing turned on or off, nothing installed or removed; one folder; the digest into a problem report
that is only previewed (never sent by the script). No TV needed.

    python3 tests/diag_remote_test.py
"""
import os, re, subprocess, sys, tempfile
from pathlib import Path
ROOT = Path(__file__).resolve().parent.parent
bad = []
def check(name, ok, detail=""):
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {str(detail)[:1500]}"))
    if not ok:
        bad.append(name)

d = Path(tempfile.mkdtemp())
log, state = d / "log", d / "home"
state.write_text("com.tcl.home/.Home\n")
fake = d / "fakepy"
fake.write_text(f"""#!/usr/bin/env bash
if [ "$2" = optimize/share.py ]; then shift 2; printf 'SHARE %s\\n' "$*" >> "{log}"; echo "NOT sent."; exit 0; fi
if [ "$3" = --batch ]; then while read -r l; do echo "$l" >> "{log}"; case "$l" in "cmd package set-home-activity"*) echo "${{l##* }}" > "{state}" ;; esac; done; exit 0; fi
if [ "$3" = --pull ]; then echo "PULL $4" >> "{log}"; exit 1; fi
c="$3"; echo "$c" >> "{log}"
case "$c" in
  "getprop ro.build.version.sdk") echo 26 ;;
  "getprop ro.product.device") echo tcl_eu ;;
  "getprop ro.build.id") echo OTT1.180130.001 ;;
  "getprop service.bootanim.exit") echo 0 ;;
  getprop*) echo X ;;
  "cmd package resolve-activity"*) cat "{state}" ;;
  "cmd package query-activities"*) printf 'Activity #0:\\n    com.tcl.home/.Home\\nActivity #1:\\n    sa.urtv.home/.MainActivity\\n' ;;
  "pidof sa.urtv.home") echo 1234 ;;
  "cat /data/local/tmp/urtv-ge.txt"*) printf 'add device 1: /dev/input/event0\\n  name:     "RC"\\n[ 1.0] /dev/input/event0: EV_KEY KEY_DOWN DOWN\\n' ;;
  "dumpsys input") printf '  RecentQueue: length=2\\n    KeyEvent(deviceId=3, source=0x00000301, action=DOWN, keyCode=20, policyFlags=0x6b000000), age=1ms\\n    KeyEvent(deviceId=3, action=UP, keyCode=20, policyFlags=0x6b000000), age=1ms\\n' ;;
  "dumpsys window") printf '  mCurrentFocus=Window{{1 u0 com.tcl.home/.Home}}\\n' ;;
  "pm list packages -d") printf 'package:com.google.android.tvlauncher\\npackage:com.other.game\\n' ;;
  "settings get secure enabled_accessibility_services") echo sa.urtv.extras/.X ;;
  "content query --uri content://sa.urtv.home.setupstate/home-trust") echo "Row: 0 state=${{TRUST:-PASSED}}" ;;
  "ps -A") echo "u0_a1 1 1 com.tcl.keyservice" ;;
esac
""")
fake.chmod(0o755)
env = dict(os.environ, PY=str(fake), URTV_RUN_DIR=str(d / "run"), URTV_DIAG_WAIT="0")
r = subprocess.run(["bash", "optimize/diag-remote.sh", "--owner", "الريموت يوقف"], cwd=ROOT, env=env, capture_output=True, text=True, timeout=300)
out = r.stdout + r.stderr
check("it runs to the end", r.returncode == 0 and "optimize/share.sh --send" in out, out)
sent = log.read_text().splitlines() if log.exists() else []
changes = [c for c in sent if re.match(r"(pm (disable|enable|uninstall|install|clear|hide|unhide|grant|revoke)|settings put|settings delete|cmd role remove|rm -rf|reboot|svc |wm |setprop)", c)]
check("nothing is turned on or off, installed, removed or set (only the Home)", not changes, changes)
homes = [c.split()[-1] for c in sent if c.startswith("cmd package set-home-activity")]
check("Home: UrTV, then the TV's own home, then back to the one at the start", homes == ["sa.urtv.home/.MainActivity", "com.tcl.home/.Home", "com.tcl.home/.Home"], homes)
check("UrTV is opened from its tile while the TV's own home is the Home (phase T)", "am start -n sa.urtv.home/.HomeTile" in sent, sent)
check("the remote's keys are read (getevent) and the home's threads asked for (kill -3)", any(c.startswith("getevent -lt") for c in sent) and "kill -3 1234" in sent, sent)
shares = [c for c in sent if c.startswith("SHARE")]
check("the digest goes to ONE problem report, previewed only, with the person's words", len(shares) == 1 and shares[0].startswith("SHARE --preview --problem --owner الريموت يوقف diag-remote (R-560): ")
      and "--send" not in shares[0], shares)
folders = [f for f in (d / "run").glob("diag-remote-*") if f.is_dir()]
check("one folder, with each phase and the digest", len(folders) == 1 and all((folders[0] / p / "input.txt").exists() for p in ("U", "S", "T")) and (folders[0] / "digest.txt").exists(), folders)
dig = (folders[0] / "digest.txt").read_text() if folders else ""
check("the digest counts the remote's presses the kernel saw", "remote key presses the kernel saw" in dig and "KEY_DOWN×1" in dig, dig)
check("R-595: the trial's state, the TV's homes that are off, the boot animation, the key listeners, the focused window and the keys' policy flags",
      "home trial: state=PASSED; homes that are off: com.google.android.tvlauncher \n" in dig and "boot animation ended: 0," in dig and "accessibility services on: sa.urtv.extras/.X" in dig
      and "[U] focused window: mCurrentFocus=Window{1 u0 com.tcl.home/.Home}" in dig and "[U] the last keys' policy flags: 2 policyFlags=0x6b000000," in dig and "may not be the home on this TV yet" not in dig, dig)
src = (ROOT / "optimize/diag-remote.sh").read_text(encoding="utf-8")
check("the screensaver app's version and signer, and its provider asked (timed): the clean-reinstall lead",
      "dumpsys package sa.urtv.screensaver" in sent and any(c.startswith("content query --uri content://sa.urtv.screensaver.config") for c in sent)
      and "screensaver provider:" in dig, dig)
check("no address, serial or Wi-Fi name is asked for", not re.search(r"getprop (ro\.serialno|ro\.boot\.serialno)|ip addr|ifconfig|dumpsys wifi", src))
# R-560 (review, blocking): a run stopped half way never leaves ours as the Home (on this box ours as Home loses the remote)
import signal, time
def stopped(start_home, sig):
    e = Path(tempfile.mkdtemp())
    lg, st = e / "log", e / "home"
    st.write_text(start_home + "\n" if start_home else "")
    f2 = e / "fakepy"
    f2.write_text(fake.read_text().replace(str(log), str(lg)).replace(str(state), str(st)))
    f2.chmod(0o755)
    env2 = dict(os.environ, PY=str(f2), URTV_RUN_DIR=str(e / "run"), URTV_DIAG_WAIT="60")
    pr = subprocess.Popen(["bash", "optimize/diag-remote.sh"], cwd=ROOT, env=env2, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
    t0 = time.time()
    while time.time() - t0 < 60 and not (lg.exists() and lg.read_text().count("getevent -lt") >= 1):   # inside phase U: ours is the Home, the long wait next
        time.sleep(0.2)
    time.sleep(1)
    pr.send_signal(sig)
    try:
        out2, _ = pr.communicate(timeout=30)
    except subprocess.TimeoutExpired:
        pr.kill(); out2 = "TIMEOUT"
    took = time.time() - t0
    sent2 = lg.read_text().splitlines() if lg.exists() else []
    homes2 = [c.split()[-1] for c in sent2 if c.startswith("cmd package set-home-activity")]
    kept = (e / "run" / "diag-remote-home.txt").read_text().strip() if (e / "run" / "diag-remote-home.txt").exists() else ""
    return pr.returncode, homes2, took, kept, out2

rc2, homes2, took, kept, o2 = stopped("com.tcl.home/.Home", signal.SIGTERM)
check("stopped in phase U (TERM): Home goes back to the one at the start at once, not after the wait; exit 130", rc2 == 130 and homes2 == ["sa.urtv.home/.MainActivity", "com.tcl.home/.Home"] and took < 30, (rc2, homes2, took, o2[-600:]))
check("the Home to go back to is written down before anything changes (restore-home.sh reads it)", kept == "com.tcl.home/.Home", kept)
rc2, homes2, took, kept, o2 = stopped("", signal.SIGINT)
check("stopped (Ctrl+C) with no Home known at the start: the TV's own home, never ours", rc2 == 130 and homes2[-1:] == ["com.tcl.home/.Home"] and kept == "com.tcl.home/.Home", (rc2, homes2, kept, o2[-600:]))
rc2, homes2, took, kept, o2 = stopped("sa.urtv.home/.MainActivity", signal.SIGHUP)
check("stopped (window closed) while ours was the Home at the start: the TV's own home, never ours", rc2 == 130 and homes2[-1:] == ["com.tcl.home/.Home"] and kept == "com.tcl.home/.Home", (rc2, homes2, kept, o2[-600:]))
rs = (ROOT / "optimize/restore-home.sh").read_text(encoding="utf-8")
check("restore-home.sh without a journal gives Home back to what diag-remote.sh wrote down (never ours)", "diag-remote-home.txt" in rs and '[[ "$dh" != sa.urtv.* ]]' in rs)
sys.exit(1 if bad else 0)
