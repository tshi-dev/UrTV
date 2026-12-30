"""#81: a quick return from the TV's sound screen is not always its crash (SoundRule.java, used by ControlCenter and DeviceDefaults), on a plain JVM. No TV needed.

    python3 tests/sound_rule_test.py
"""
import shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

if not shutil.which("javac"):
    print("SKIP sound rule: no javac on this machine")
    sys.exit(0)
with tempfile.TemporaryDirectory() as tmp:
    src = [ROOT / "android/launcher/src/main/java/sa/urtv/home/SoundRule.java", ROOT / "tests/SoundRuleRun.java"]
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *map(str, src)], capture_output=True, text=True, encoding="utf-8")
    check("SoundRule compiles on a plain JVM", r.returncode == 0, r.stderr)
    if r.returncode == 0:
        out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.SoundRuleRun"], capture_output=True, text=True, encoding="utf-8").stdout
        for l in out.splitlines():
            if l.startswith(("ok ", "BAD ")): check("sound rule: " + l.split(" ", 1)[1], l.startswith("ok "), l)
        check("every case ran", "ALL PASS" in out, out[-300:])
sys.exit(1 if failed else 0)
