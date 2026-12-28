#!/usr/bin/env python3
"""4.4 «اعرضها على التلفزيون»: the rule (ShowRule: who may, which photo, on and back, the ten minutes, what a photo is) and what holds the photos while they are shown (PhotoShow: no file of theirs to
find on the TV, nothing left at the end), run as they are on a plain JVM (tests/ShowRuleRun.java).   Run: python3 tests/show_rule_test.py"""
import shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PHONE = ROOT / "android/launcher/src/main/java/sa/urtv/home/phone"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


for n in ("ShowRule", "PhotoShow"):
    check(f"no Android in {n}", "android." not in (PHONE / f"{n}.java").read_text(encoding="utf-8"))
if not shutil.which("javac"):
    print("SKIP the show's rule: no javac here")
    sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(PHONE / "ShowRule.java"), str(PHONE / "PhotoShow.java"), str(ROOT / "tests/ShowRuleRun.java")], capture_output=True, text=True)
    check("it compiles on its own", r.returncode == 0, r.stderr[-600:])
    if r.returncode == 0:
        run = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.phone.ShowRuleRun"], capture_output=True, encoding="utf-8")
        lines = [x for x in run.stdout.splitlines() if "\t" in x]
        for x in lines:
            name, res = x.split("\t", 1)
            check(name, res == "ok", res)
        check("every case ran", len(lines) == 42 and run.returncode == 0, f"{len(lines)} {run.stderr[-400:]}")
sys.exit(1 if failed else 0)
