"""R-560: a TV of optimize/lists/home-keep.txt keeps its own home. R-1034: the TCL «Percee TV» OTT box on Android 8.0 (report rows 765 and 846) is not on it any more:
our own Android 8.0 freeze is repaired, and the remote's trial gives TCL's home back by itself if its remote still stops. install.sh launcher's block is taken out and run against a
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
m1 = re.search(r'\n  rc=0; if \[ "\$home_keep" = yes \] && \[ "\$already" = no \]; then rc=14;[^\n]*\n', src)
check("install.sh launcher has the home-keep block before the switch, and the switch line asks it first", m0 is not None and m1 is not None and m0.end() < m1.start(), (m0, m1))
class M:   # the block, then the switch line, run together
    def group(self, _): return m0.group(0) + m1.group(0)
m = M() if m0 and m1 else None
check("its result 14 is a plain skip with the Arabic line and home-skipped.txt",
      re.search(r'\n    14\) home_skipped=1\n.*?للشخص: .*?home-skipped\.txt" ;;', src, re.S) is not None)

entries = [l.split()[0] for l in (ROOT / "optimize/lists/home-keep.txt").read_text(encoding="utf-8").splitlines() if l.strip() and not l.lstrip().startswith("#")]
check("R-1034: the Percee is tried like every other TV, home-keep.txt does not hold it", not any("tcl_eu" in e for e in entries) and "device=R3_GTV" in entries, entries)
KEYS = {"maker", "model", "device", "sdk", "board", "app", "cvte"}
check("every entry is device@sdk@build (a numeric SDK) or known key=value rules", all((len(e.split("@")) == 3 and all(e.split("@")) and e.split("@")[1].isdigit()) if "=" not in e
      else all(len(r.split("=")) == 2 and r.split("=")[0] in KEYS and r.split("=")[1] for r in e.split("+")) for e in entries), entries)
java = (ROOT / "android/launcher/src/main/java/sa/urtv/home/setup/HomeKeep.java").read_text(encoding="utf-8")
props = "".join(re.findall(r'"((?:[^"\\\\]|\\\\.)*)"', java[java.index("PROPS = "):java.index(";\n", java.index("PROPS = "))]))
check("the setup on the TV asks the same properties with the same command", props and props in src, props)

def run(device, sdk, build, already, stock="com.tcl.home/.Home", journal=False, more=(), pkgs=()):
    d = Path(tempfile.mkdtemp())
    log = d / "log"
    fake = d / "fakepy"
    fake.write_text("#!/usr/bin/env bash\n"
                    f'if [ "$3" = --batch ]; then cat >> "{log}"; exit 0; fi\n'
                    f'case "$3" in getprop*) printf "%s\\r\\n|\\r\\n%s\\r\\n|\\r\\n%s\\r\\n" "{device}" "{sdk}" "{build}"; '
                    + "".join(f'printf "|\\r\\n%s\\r\\n" "{x}"; ' for x in more) + ';; "pm list packages"*) printf "package:%s\\r\\n" ' + " ".join(pkgs or ["android"]) + " ;; esac\n")
    fake.chmod(0o755)
    if journal:
        (d / "home-switch.json").write_text('{\n  "state": "done",\n}\n')
    script = (f'set -euo pipefail\ncd "{ROOT}"\nPY="{fake}"\nURTV_RUN_DIR="{d}"\nSTOCK="{stock}"\nalready={already}\nstock_unreadable=no\n'
              f'jfile() {{ echo "{d}/home-switch.json"; }}\njstate() {{ echo "JSTATE $1" >> "{log}"; }}\n'
              f'home_trusted() {{ return 0; }}\n'   # 4.4 (R-593): asked after the list; tests/install_trust_test.py
              f'switch_home() {{ echo SWITCH >> "{log}"; return 0; }}\n' + (m.group(0) if m else "false") + '\necho "RC=$rc KEEP=$home_keep"\n')
    r = subprocess.run(["bash", "-c", script], capture_output=True, text=True)
    return r.stdout + r.stderr, (log.read_text() if log.exists() else "")

out, log = run("R3_GTV", "30", "RTT0", "no", more=("x", "y", "z", "", ""))
check("a TV of the list, not switched yet: no switch, result 14, nothing sent", "RC=14 KEEP=yes" in out and log == "", (out, log))
out, log = run("R3_GTV", "30", "RTT0", "yes", journal=True, more=("x", "y", "z", "", ""))
check("4.4: a TV of the list with ours as Home and working: nothing is moved, the journal untouched, one plain line, no «skipped, it keeps its own home» (R-653; Home never goes to a stock home nobody has seen open)",
      "RC=0 KEEP=yes" in out and "Home stays with the new launcher" in out and log == "", (out, log))
tail = re.search(r'\n  if \[ "\$home_skipped" = 0 \] && \[ "\$home_keep" = yes \].*?\n  fi\n', src, re.S)
d = Path(tempfile.mkdtemp()); (d / "home-skipped.txt").write_text("old"); (d / "py").write_text(f'#!/usr/bin/env bash\ncat >> "{d}/log"\n'); (d / "py").chmod(0o755)
r = subprocess.run(["bash", "-c", f'set -euo pipefail\ncd "{ROOT}"\nPY="{d}/py"\nURTV_RUN_DIR="{d}"\nhome_skipped=0\nhome_keep=yes\nKEEP_STOCK=0\n' + (tail.group(0) if tail else "false")], capture_output=True, text=True)
check("…and after it nothing of the stock home is turned off there, and no old «skipped» line stays in the report", r.returncode == 0 and not (d / "log").exists() and not (d / "home-skipped.txt").exists(), r.stdout + r.stderr)
out, log = run("tcl_eu", "26", "OTT1.180130.001", "no")
check("R-1034: the Percee: switched as every other TV, once the app says its remote proved itself (home_trusted; tests/install_trust_test.py)", "RC=0 KEEP=no" in out and "SWITCH" in log, (out, log))
out, log = run("other", "26", "OTT1.180130.001", "no")
check("another device: switched as before", "RC=0 KEEP=no" in out and "SWITCH" in log, (out, log))
out, log = run("", "", "", "no")
check("a TV that says nothing: switched as before (never taken for a listed one)", "RC=0 KEEP=no" in out and "SWITCH" in log, (out, log))
for what, more, pkgs, keep in (("a CVTE board that starts its home before the unlock", ("a", "b", "c", "d", "1"), (), "yes"), ("a Huawei (the brand, any case)", ("x", "HUAWEI", "m", "", ""), (), "yes"),
                               ("a model of the list", ("x", "Xiaomi", "MiTV-MOSR4", "", ""), (), "yes"), ("a set with a home of the list", ("x", "y", "z", "", ""), ("com.xgimi.home",), "yes"),
                               ("Vision on Android 13", ("Vision", "Vision", "", "", ""), (), "yes"), ("any other TV", ("TCL", "TCL", "Smart TV Pro", "merak", "0"), ("com.tcl.home",), "no")):
    out, log = run("d", "33", "TP1A", "no", more=more, pkgs=pkgs)
    check(f"T3: {what}: " + ("no switch" if keep == "yes" else "switched"), f"KEEP={keep}" in out and ("SWITCH" in log) == (keep == "no"), (out, log))
sys.exit(1 if bad else 0)
