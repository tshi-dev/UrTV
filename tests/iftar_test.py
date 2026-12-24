#!/usr/bin/env python3
"""4.5 «رمضان في البيت»: the iftar's screen. IftarPlan.java and template.html's own copy of the rule on the same cases (tests/iftar_cases.tsv: 29 and 30 days, the first and
the last evening, summer and winter, a wrong clock, a TV turned on two minutes after Maghrib), a whole evening second by second, the cannon's rule, and the cannon before
an adhan with players that fail: the adhan always comes, once, on time. Needs javac and node, else SKIP.   Run: python3 tests/iftar_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
CASES = ROOT / "tests/iftar_cases.tsv"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)[:900]))
    failed += not ok
def read(p): return Path(p).read_text(encoding="utf-8")
def passed(r):
    global failed
    lines = [l for l in r.stdout.splitlines() if l.startswith(("PASS ", "FAIL "))]
    for l in lines: print(l)
    failed += sum(l.startswith("FAIL ") for l in lines)
    return len(lines)

cases = [l for l in read(CASES).split("\n") if l and not l.startswith("#")]
if shutil.which("javac"):
    with tempfile.TemporaryDirectory() as tmp:
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(H / "IftarPlan.java"), str(H / "tilawah/IftarCannon.java"), str(ROOT / "tests/IftarPlanRun.java"), str(ROOT / "tests/IftarCannonRun.java")], capture_output=True, text=True)
        check("the rule and the cannon compile without Android", r.returncode == 0, r.stderr)
        if r.returncode == 0:
            for cls, args, least in (("sa.urtv.home.IftarPlanRun", [str(CASES)], len(cases) + 15), ("sa.urtv.home.tilawah.IftarCannonRun", [], 11)):
                o = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", tmp, cls, *args], capture_output=True, text=True, encoding="utf-8")
                check(f"every case ran ({cls.split('.')[-1]})", passed(o) >= least and o.returncode == 0, o.stderr)
else:
    print("SKIP IftarPlan.java and IftarCannon.java: no javac here")
sys.exit(1 if failed else 0)
