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

# the last look of the switch: a home the person picked meanwhile stays; the stock home or the chooser means the safety switch fired
stays = re.search(r"\n  THEIR_PICK=.*?\n  their_stays\(\) \{\n.*?\n  \}\n", src, re.S).group(0)
their = re.search(r"\n  their_home\(\) \{\n.*?\n  \}\n", src, re.S).group(0)
tail = re.search(r'\n    if their_home "\$res"; then.*?\n    jstate done\n', src, re.S).group(0)
def last(res, py="cat > \"$D/ran\""):
    d = Path(tempfile.mkdtemp()); fake = d / "py"; fake.write_text("#!/usr/bin/env bash\n" + py + "\n"); fake.chmod(0o755)
    script = (f'set -uo pipefail\nPY="{fake}"\nSTOCK=com.stock.tv/.Home\nWRAITH=com.google.android.tungsten.setupwraith\njstate() {{ echo "J=$1"; }}\nstock_back() {{ echo STOCK_BACK; }}\n'
              + stays + their + "\nf() {\nlocal res=$1\n" + tail + "\n}\nf \"$1\"; echo \"RC=$?\"; echo \"PICK=$THEIR_PICK\"\n")
    r = subprocess.run(["bash", "-c", script, "x", res], capture_output=True, text=True, env={"PATH": "/usr/bin:/bin", "D": str(d)})
    ran = d / "ran"
    return r.stdout + r.stderr, ran.read_text() if ran.exists() else ""
for h in ("com.spocky.projengmenu/.ui.home.MainActivity", "ca.dstudio.atvlauncher/.screens.launcher.LauncherActivity"):
    out, ran = last(h)
    check(f"{h.split('/')[0]} picked while the switch ended: it stays, what was turned off is on again", "STOCK_BACK" not in out and "RC=17" in out and "J=done" in out and ran == "pm enable com.stock.tv\npm enable com.google.android.tungsten.setupwraith\n", (out, ran))
out, _ = last("com.spocky.projengmenu/.ui.home.MainActivity", "cat > /dev/null; exit 1")
check("the TV did not answer then: not called done, and the pick is remembered", "RC=1\n" in out and "J=" not in out and "PICK=com.spocky" in out, out)
drop = src[src.index('echo "ADB dropped during the switch; the TV is back, trying') - 900:src.index('echo "ADB dropped during the switch; the TV is back, trying')]
check("ADB dropped just then: the retry only turns things on again, it never switches over the pick", 'if [ -n "$THEIR_PICK" ]; then\n      their_stays || rc=$?\n    elif' in drop, drop)
for h in ("com.stock.tv/.Home", "android/com.android.internal.app.ResolverActivity", "com.google.android.tungsten.setupwraith/.Recovery", "com.android.tv.settings/.system.FallbackHome", "com.android.settings/.FallbackHome"):
    out, ran = last(h)
    check(f"{h}: the stock home goes back, checked", "STOCK_BACK" in out and "RC=3" in out and not ran, out)
out, ran = last("sa.urtv.home/.MainActivity")
check("ours: done", "RC=0" in out and "J=done" in out and "STOCK_BACK" not in out and not ran, out)
check("the person is told when their pick stays", re.search(r"\n    17\) home_skipped=1\n", src) and "للشخص: اخترت شاشة رئيسية ثانية" in src)
sys.exit(1 if bad else 0)
