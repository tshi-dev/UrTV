"""R-560: a TV of optimize/lists/home-keep.txt keeps its own home (the TCL «Percee TV» OTT box on Android 8.0, report rows 765 and 846: its remote
stops answering while another app is the default Home and comes back with TCL's home). install.sh launcher's block is taken out and run against a
made-up TV (a fake tv.py); the setup on the TV has the same rule (tests/setup_engine_test.py, PK/PB/PO/PR). No TV needed.

    python3 tests/home_keep_test.py
"""
import re, subprocess, sys, tempfile
from pathlib import Path
ROOT = Path(__file__).resolve().parent.parent
bad = []
def check(name, ok, detail=""):
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    if not ok:
        bad.append(name)

src = (ROOT / "optimize/install.sh").read_text(encoding="utf-8")
m0 = re.search(r'\n  home_keep=no\n.*?\n  fi\n(?=\n  # The switch ended another way)', src, re.S)
m1 = re.search(r'\n  rc=0; if \[ "\$home_keep" = yes \]; then rc=14;[^\n]*\n', src)
check("install.sh launcher has the home-keep block before the switch, and the switch line asks it first", m0 is not None and m1 is not None and m0.end() < m1.start(), (m0, m1))
class M:   # the block, then the switch line, run together
    def group(self, _): return m0.group(0) + m1.group(0)
m = M() if m0 and m1 else None
check("its result 14 is a plain skip with the Arabic line and home-skipped.txt",
      re.search(r'\n    14\) home_skipped=1\n.*?للشخص: .*?home-skipped\.txt" ;;', src, re.S) is not None)

entries = [l.split()[0] for l in (ROOT / "optimize/lists/home-keep.txt").read_text(encoding="utf-8").splitlines() if l.strip() and not l.lstrip().startswith("#")]
check("home-keep.txt lists the Percee (device@sdk@build-id start)", "tcl_eu@26@OTT1" in entries, entries)
check("every entry has three non-empty parts and a numeric SDK", all(len(e.split("@")) == 3 and all(e.split("@")) and e.split("@")[1].isdigit() for e in entries), entries)

def run(device, sdk, build, already, stock="com.tcl.home/.Home", journal=False):
    d = Path(tempfile.mkdtemp())
    log = d / "log"
    fake = d / "fakepy"
    fake.write_text("#!/usr/bin/env bash\n"
                    f'if [ "$3" = --batch ]; then cat >> "{log}"; exit 0; fi\n'
                    f'case "$3" in getprop*) printf "%s\\r\\n|\\r\\n%s\\r\\n|\\r\\n%s\\r\\n" "{device}" "{sdk}" "{build}" ;; esac\n')
    fake.chmod(0o755)
    if journal:
        (d / "home-switch.json").write_text('{\n  "state": "done",\n}\n')
    script = (f'set -euo pipefail\ncd "{ROOT}"\nPY="{fake}"\nURTV_RUN_DIR="{d}"\nSTOCK="{stock}"\nalready={already}\nstock_unreadable=no\n'
              f'jfile() {{ echo "{d}/home-switch.json"; }}\njstate() {{ echo "JSTATE $1" >> "{log}"; }}\n'
              f'switch_home() {{ echo SWITCH >> "{log}"; return 0; }}\n' + (m.group(0) if m else "false") + '\necho "RC=$rc KEEP=$home_keep"\n')
    r = subprocess.run(["bash", "-c", script], capture_output=True, text=True)
    return r.stdout + r.stderr, (log.read_text() if log.exists() else "")

out, log = run("tcl_eu", "26", "OTT1.180130.001", "no")
check("the Percee, not switched yet: no switch, result 14, nothing sent", "RC=14 KEEP=yes" in out and log == "", (out, log))
out, log = run("tcl_eu", "26", "OTT1.180130.001", "yes", journal=True)
check("the Percee with ours as Home: the stock home gets Home back (set-home-activity, Home key, no role below Android 10), the journal says restored, result 14",
      "RC=14 KEEP=yes" in out and "cmd package set-home-activity --user 0 com.tcl.home/.Home" in log and "input keyevent KEYCODE_HOME" in log
      and "add-role-holder" not in log and "JSTATE restored" in log and "pm " not in log, (out, log))
out, log = run("tcl_eu", "28", "OTT1.180130.001", "no")
check("the same device name on another Android: switched as before", "RC=0 KEEP=no" in out and "SWITCH" in log, (out, log))
out, log = run("tcl_eu", "26", "PPR1.180610.011", "no")
check("another firmware family: switched as before", "RC=0 KEEP=no" in out and "SWITCH" in log, (out, log))
out, log = run("other", "26", "OTT1.180130.001", "no")
check("another device: switched as before", "RC=0 KEEP=no" in out and "SWITCH" in log, (out, log))
out, log = run("", "", "", "no")
check("a TV that says nothing: switched as before (never taken for a listed one)", "RC=0 KEEP=no" in out and "SWITCH" in log, (out, log))
sys.exit(1 if bad else 0)
