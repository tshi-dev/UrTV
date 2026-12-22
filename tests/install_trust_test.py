#!/usr/bin/env python3
"""R-593 (4.4): the computer's home switch (optimize/install.sh launcher) goes on only when the app says the TV's own remote passed its trial (PASSED) or UrTV was the home
before 4.4 (EXISTING). Every other word, and no answer, leaves the TV's own home. The real lines of install.sh run against a made-up TV. Run: python3 tests/install_trust_test.py"""
import re, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
bad = 0
def check(name, ok, detail=""):
    global bad
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}")); bad += not ok

src = (ROOT / "optimize/install.sh").read_text(encoding="utf-8")
fn = re.search(r"\n  home_trusted\(\) \{\n.*?\n  \}\n", src, re.S).group(0)
line = re.search(r'\n  rc=0; if \[ "\$home_keep" = yes \][^\n]*\n', src).group(0)
case = re.search(r"\n    15\) (.*?) ;;\n", src, re.S).group(1)

def run(answer, already="no", keep="no"):
    d = Path(tempfile.mkdtemp()); fake = d / "py"
    fake.write_text('#!/usr/bin/env bash\ncase "$3" in *setupstate/home-trust*) printf "%b" "$ANSWER" ;; esac\n'); fake.chmod(0o755)
    script = (f'set -euo pipefail\nPY="{fake}"\nURTV_RUN_DIR="{d}"\nSTOCK=a/.B\nalready={already}\nhome_keep={keep}\nstock_unreadable=no\nswitch_home() {{ echo SWITCH; }}\n'
              + fn + line + f'\necho "RC=$rc"\nif [ $rc = 15 ]; then {case}\nfi\n')
    r = subprocess.run(["bash", "-c", script], capture_output=True, text=True, env={"PATH": "/usr/bin:/bin", "ANSWER": answer, "LC_ALL": "C.UTF-8"})
    f = d / "home-skipped.txt"
    return r.stdout + r.stderr, f.read_text() if f.exists() else ""

for w in ("PASSED", "EXISTING"):
    out, f = run(f"Row: 0 state={w}\\r\\n")
    check(f"{w}: the switch goes on", "SWITCH" in out and "RC=0" in out, out)
for w in ("NONE", "FAILED", "TRIAL", "SAFE"):
    out, f = run(f"Row: 0 state={w}\\r\\n")
    check(f"{w}: nothing is switched, a plain skip with the person's line", "SWITCH" not in out and "RC=15" in out and "للشخص: " in out and f.startswith("Home switch: skipped, "), out)
for what, a in (("no answer", ""), ("an app that does not know the question", "No result found.\\n"), ("another row", "Row: 0 off=0\\n"), ("a longer word", "Row: 0 state=PASSED_NOT\\n")):
    out, f = run(a)
    check(f"{what}: nothing is switched", "SWITCH" not in out and "RC=15" in out, out)
check("a TV of the keep list is not even asked", "RC=14" in run("Row: 0 state=PASSED", keep="yes")[0])
check("ours already Home: nothing to switch", "RC=0" in run("", already="yes")[0] and "SWITCH" not in run("", already="yes")[0])
check("every way into the switch is behind the question", src.count("switch_home || rc=$?") == 2 and src.index("home_trusted; then rc=15") < src.index("switch_home || rc=$?   # arms the switch again first"))
prov = (ROOT / "android/launcher/src/main/java/sa/urtv/home/setup/SetupStateProvider.java").read_text(encoding="utf-8")
check("the app answers with the state's one word, read only", '"home-trust".equals(uri.getLastPathSegment())' in prov and "HomeState.read(getContext()).state.name()" in prov)
sys.exit(1 if bad else 0)
